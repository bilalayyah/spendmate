#!/usr/bin/env python3
"""Prefetch every Gradle dependency for SpendMate with curl (Java networking
is blocked on this VM) into a local file:// Maven repo, so the build can run
with --offline.

Resumable + time-bounded: the runtime kills long background jobs, so this
script saves state after every module and stops cleanly after --max-seconds.
Re-run the same command to resume; it skips everything already fetched.

  python3 prefetch-deps.py walk [--max-seconds 280]   # phase 1: POM walk
  python3 prefetch-deps.py download                  # phase 2: artifacts
"""
import json, os, re, subprocess, sys, time
import xml.etree.ElementTree as ET
from concurrent.futures import ThreadPoolExecutor, as_completed
from threading import Lock

HOME = os.path.expanduser("~")
LOCAL = os.path.join(HOME, "maven-local")
TOOLS = os.path.dirname(os.path.abspath(__file__))
STATE = os.path.join(TOOLS, "prefetch-state.json")
NEEDED = os.path.join(TOOLS, "needed.txt")
REPOS = [
    "https://repo.maven.apache.org/maven2",
    "https://dl.google.com/dl/android/maven2",
    "https://plugins.gradle.org/m2",
]
NS = {"m": "http://maven.apache.org/POM/4.0.0"}
LOG_LOCK = Lock()
LOG = open(os.path.join(TOOLS, "prefetch.log"), "a", buffering=1)

def log(msg):
    with LOG_LOCK:
        print(msg, flush=True)
        LOG.write(msg + "\n")

def curl_fetch(url, dest, attempts=4):
    if os.path.exists(dest) and os.path.getsize(dest) > 0:
        return True
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    for attempt in range(attempts):
        r = subprocess.run(
            ["curl", "-fsSL", "--connect-timeout", "15", "--max-time", "120",
             "-o", dest + ".tmp", url],
            capture_output=True, text=True, timeout=150,
        )
        if r.returncode == 0:
            os.replace(dest + ".tmp", dest)
            return True
        if r.returncode == 22:  # HTTP error (404): terminal for this repo
            break
        time.sleep(2 * (attempt + 1))
    try:
        os.remove(dest + ".tmp")
    except OSError:
        pass
    return False

def path_of(g, n, v, filename):
    return os.path.join(LOCAL, *g.split("."), n, v, filename)

def fetch_artifact(g, n, v, ext):
    fname = f"{n}-{v}.{ext}"
    dest = path_of(g, n, v, fname)
    if os.path.exists(dest) and os.path.getsize(dest) > 0:
        return True, dest
    for repo in REPOS:
        url = f"{repo}/{'/'.join(g.split('.'))}/{n}/{v}/{fname}"
        if curl_fetch(url, dest):
            return True, dest
    return False, dest

def fetch_pom(g, n, v):
    ok, dest = fetch_artifact(g, n, v, "pom")
    return dest if ok else None

def parse_pom(pom_path):
    try:
        root = ET.parse(pom_path).getroot()
    except Exception as e:
        log(f"  BAD POM {pom_path}: {e}")
        return None
    def txt(el, tag):
        c = el.find(f"m:{tag}", NS)
        return c.text.strip() if c is not None and c.text else None
    parent = None
    pel = root.find("m:parent", NS)
    if pel is not None:
        parent = (txt(pel, "groupId"), txt(pel, "artifactId"), txt(pel, "version"))
    props = {}
    for p in root.findall("m:properties/m:*", NS):
        if p.text:
            props[p.tag.split("}")[-1]] = p.text.strip()
    mgmt, imports = {}, []
    for d in root.findall("m:dependencyManagement/m:dependencies/m:dependency", NS):
        g, n, v = txt(d, "groupId"), txt(d, "artifactId"), txt(d, "version")
        if txt(d, "scope") == "import" and txt(d, "type") == "pom":
            imports.append((g, n, v))
        elif g and n and v:
            mgmt[f"{g}:{n}"] = v
    deps = []
    for d in root.findall("m:dependencies/m:dependency", NS):
        g, n, v = txt(d, "groupId"), txt(d, "artifactId"), txt(d, "version")
        if not g or not n:
            continue
        deps.append((g, n, v, txt(d, "scope") or "compile",
                     txt(d, "optional") == "true", txt(d, "type") or "jar"))
    packaging = txt(root, "packaging") or "jar"
    reloc = None
    rel = root.find("m:distributionManagement/m:relocation", NS)
    if rel is not None:
        reloc = (txt(rel, "groupId"), txt(rel, "artifactId"), txt(rel, "version"))
    return {"parent": parent, "properties": props, "mgmt": mgmt,
            "imports": imports, "deps": deps, "packaging": packaging,
            "relocation": reloc}

_var = re.compile(r"\$\{([^}]+)\}")
def interp(s, props):
    if s is None:
        return None
    for _ in range(10):
        m = _var.search(s)
        if not m or m.group(1) not in props:
            break
        s = s[:m.start()] + props[m.group(1)] + s[m.end():]
    return s

def vkey(v):
    parts = []
    for p in re.split(r"[.\-+_]", v):
        parts.append((0, int(p), "") if p.isdigit() else (1, 0, p))
    return parts

class Resolver:
    def __init__(self, max_seconds):
        self.start = time.time()
        self.max_seconds = max_seconds
        self.done = set()
        self.mgmt = {}
        self.needed = set()
        self.failures = []
        self.lock = Lock()
        self.since_save = 0
        self.timed_out = False
        if os.path.exists(STATE):
            try:
                st = json.load(open(STATE))
                self.done = set(st.get("done", []))
                self.mgmt = dict(st.get("mgmt", {}))
                self.needed = set(tuple(x) for x in st.get("needed", []))
                self.failures = list(st.get("failures", []))
                log(f"resumed: {len(self.done)} modules, {len(self.needed)} artifacts queued")
            except Exception as e:
                log(f"state load failed ({e}); starting fresh")

    def save(self):
        with self.lock:
            st = {"done": sorted(self.done), "mgmt": self.mgmt,
                  "needed": sorted(self.needed), "failures": self.failures}
            tmp = STATE + ".tmp"
            with open(tmp, "w") as f:
                json.dump(st, f)
            os.replace(tmp, STATE)

    def time_left(self):
        return self.max_seconds - (time.time() - self.start)

    def process(self, g, n, v, depth=0):
        if self.timed_out or self.time_left() <= 0:
            self.timed_out = True
            return
        if v is None:
            with self.lock:
                v = self.mgmt.get(f"{g}:{n}")
            if v is None:
                log(f"  NO VERSION for {g}:{n} (depth {depth})")
                with self.lock:
                    self.failures.append(f"{g}:{n}")
                return
        v = interp(v, {}) or v
        key = f"{g}:{n}:{v}"
        with self.lock:
            if key in self.done:
                return
        pom = fetch_pom(g, n, v)
        if pom is None:
            log(f"  MISSING POM {key}")
            with self.lock:
                self.failures.append(key)
            return
        info = parse_pom(pom)
        if info is None:
            return
        if info["relocation"]:
            rg, rn, rv = info["relocation"]
            log(f"  RELOCATED {key} -> {rg}:{rn}:{rv}")
            with self.lock:
                self.done.add(key)
            self.process(rg or g, rn or n, rv or v, depth)
            return
        props, mgmt = {}, {}
        chain, cur, seen = [], info, set()
        while cur and cur["parent"]:
            pg, pn, pv = cur["parent"]
            pv = interp(pv, props) or pv
            pkey = f"{pg}:{pn}:{pv}"
            if pkey in seen:
                break
            seen.add(pkey)
            ppom = fetch_pom(pg, pn, pv)
            if not ppom:
                break
            pinfo = parse_pom(ppom)
            if not pinfo:
                break
            chain.append(pinfo)
            cur = pinfo
        for pinfo in reversed(chain):
            props.update(pinfo["properties"])
            mgmt.update(pinfo["mgmt"])
        props.update(info["properties"])
        mgmt.update(info["mgmt"])
        props.setdefault("project.version", v)
        props.setdefault("project.groupId", g)
        props.setdefault("project.artifactId", n)
        with self.lock:
            for k, val in mgmt.items():
                self.mgmt.setdefault(k, interp(val, props) or val)
        for ig, i_n, iv in info["imports"]:
            self.process(ig, i_n, interp(iv, props) or iv, depth + 1)
        for dg, dn, dv, scope, optional, dtype in info["deps"]:
            if self.timed_out:
                break
            if optional or scope in ("test", "provided", "system"):
                continue
            if dtype not in ("jar", "aar", "bundle", "pom"):
                continue
            dv = interp(dv, props) if dv else None
            if dv is None:
                with self.lock:
                    dv = self.mgmt.get(f"{dg}:{dn}")
                if dv is None:
                    log(f"  NO VERSION for dep {dg}:{dn} of {key}")
                    with self.lock:
                        self.failures.append(f"{dg}:{dn} (via {key})")
                    continue
            if dv.startswith("[") or dv.startswith("("):
                dv = self.resolve_range(dg, dn, dv)
                if dv is None:
                    continue
            self.process(dg, dn, dv, depth + 1)
        with self.lock:
            self.done.add(key)
            if info["packaging"] in ("aar", "jar", "bundle"):
                ext = "aar" if info["packaging"] == "aar" else "jar"
                self.needed.add((g, n, v, ext))
            self.since_save += 1
            if self.since_save >= 20:
                self.since_save = 0
                self.save()
                log(f"  ... {len(self.done)} modules done, {self.time_left():.0f}s left")

    def resolve_range(self, g, n, spec):
        spec = spec.strip()
        m = re.match(r"^\[([^\],]+)\]$", spec)  # exact version, e.g. [1.2.1]
        if m:
            return m.group(1)
        lo = spec.strip("[]()").split(",")[0].strip()
        for repo in REPOS:
            url = f"{repo}/{'/'.join(g.split('.'))}/{n}/maven-metadata.xml"
            dest = os.path.join("/tmp", f"meta-{g}-{n}.xml")
            if curl_fetch(url, dest, attempts=2):
                try:
                    root = ET.parse(dest).getroot()
                    versions = [e.text for e in root.findall(".//m:version", NS) if e.text]
                    cands = [x for x in versions if vkey(x) >= vkey(lo)]
                    if cands:
                        return sorted(cands, key=vkey)[-1]
                except Exception:
                    pass
        log(f"  RANGE UNRESOLVED {g}:{n} {spec}")
        return None

BOMS = [("androidx.compose", "compose-bom", "2024.10.01")]
SEEDS = [
    ("com.android.application", "com.android.application.gradle.plugin", "8.7.3"),
    ("org.jetbrains.kotlin.android", "org.jetbrains.kotlin.android.gradle.plugin", "2.0.21"),
    ("com.google.devtools.ksp", "com.google.devtools.ksp.gradle.plugin", "2.0.21-1.0.25"),
    ("app.cash.paparazzi", "app.cash.paparazzi.gradle.plugin", "1.3.5"),
    ("androidx.core", "core-ktx", "1.15.0"),
    ("androidx.activity", "activity-compose", "1.9.3"),
    ("androidx.lifecycle", "lifecycle-runtime-compose", "2.8.7"),
    ("androidx.lifecycle", "lifecycle-viewmodel-compose", "2.8.7"),
    ("androidx.navigation", "navigation-compose", "2.8.0"),
    ("androidx.compose.ui", "ui", None),
    ("androidx.compose.ui", "ui-graphics", None),
    ("androidx.compose.ui", "ui-tooling-preview", None),
    ("androidx.compose.material3", "material3", "1.3.0"),
    ("androidx.compose.material", "material-icons-extended", "1.7.0"),
    ("androidx.room", "room-runtime", "2.7.0"),
    ("androidx.room", "room-ktx", "2.7.0"),
    ("androidx.room", "room-compiler", "2.7.0"),
    ("androidx.datastore", "datastore-preferences", "1.1.1"),
    ("androidx.work", "work-runtime-ktx", "2.10.0"),
    ("com.google.android.gms", "play-services-ads", "23.6.0"),
    ("com.google.android.ump", "user-messaging-platform", "3.0.0"),
    ("androidx.biometric", "biometric", "1.1.0"),
    ("androidx.security", "security-crypto", "1.1.0-alpha06"),
    ("junit", "junit", "4.13.2"),
    ("org.robolectric", "robolectric", "4.13"),
    ("org.jetbrains.kotlinx", "kotlinx-coroutines-test", "1.8.1"),
    ("androidx.room", "room-testing", "2.7.0"),
    ("androidx.compose.ui", "ui-test-junit4", None),
    ("androidx.compose.ui", "ui-tooling", None),
    ("androidx.compose.ui", "ui-test-manifest", None),
    ("androidx.test.ext", "junit", "1.2.1"),
    ("androidx.test.espresso", "espresso-core", "3.6.1"),
    ("androidx.work", "work-testing", "2.10.0"),
    ("app.cash.paparazzi", "paparazzi", "1.3.5"),
]

def cmd_walk(max_seconds):
    os.makedirs(LOCAL, exist_ok=True)
    r = Resolver(max_seconds)
    log("== PHASE 1: walk POMs ==")
    for g, n, v in BOMS:
        r.process(g, n, v)
    for g, n, v in SEEDS:
        if r.timed_out:
            break
        r.process(g, n, v)
    r.save()
    with open(NEEDED, "w") as f:
        for g, n, v, ext in sorted(r.needed):
            f.write(f"{g}:{n}:{v}:{ext}\n")
    log(f"== WALK {'TIMED OUT — resume with same command' if r.timed_out else 'COMPLETE'}: "
        f"{len(r.done)} modules, {len(r.needed)} artifacts queued, {len(set(r.failures))} failures ==")
    return 3 if r.timed_out else 0

def cmd_download():
    if not os.path.exists(NEEDED):
        print("needed.txt missing — run walk first")
        return 1
    items = []
    for line in open(NEEDED):
        g, n, v, ext = line.strip().split(":")
        items.append((g, n, v, ext))
    log(f"== PHASE 2: download {len(items)} artifacts (8 workers) ==")
    failures = []
    def job(item):
        g, n, v, ext = item
        ok, _ = fetch_artifact(g, n, v, ext)
        return None if ok else f"{g}:{n}:{v}.{ext}"
    done = 0
    with ThreadPoolExecutor(max_workers=8) as ex:
        futs = {ex.submit(job, it): it for it in items}
        for fut in as_completed(futs):
            done += 1
            res = fut.result()
            if res:
                failures.append(res)
            if done % 50 == 0:
                log(f"  ... {done}/{len(items)} artifacts")
    log(f"== DOWNLOAD DONE: {len(items) - len(failures)}/{len(items)} ok ==")
    for f in sorted(set(failures)):
        log(f"  FAILED (download): {f}")
    return 0 if not failures else 1

if __name__ == "__main__":
    cmd = sys.argv[1] if len(sys.argv) > 1 else "walk"
    if cmd == "walk":
        ms = 280
        for a in sys.argv[2:]:
            if a.startswith("--max-seconds"):
                ms = int(a.split("=")[1])
        sys.exit(cmd_walk(ms))
    elif cmd == "download":
        sys.exit(cmd_download())
    else:
        print("usage: prefetch-deps.py walk|download [--max-seconds N]")
        sys.exit(2)
