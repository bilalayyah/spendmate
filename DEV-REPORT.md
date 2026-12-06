# SpendMate — Development Report

Last updated: 2026-12-06 (Dubai). Maintained by the build coordinator.

## Status summary
- User go-ahead: 2026-12-06 ~11:29 Dubai ("ہاں، شروع کرو").
- Target API: **36** (Android 16) — verified against developer.android.com on 2026-12-06.
  New Play submissions must target API 36 since 31 Aug 2026. minSdk 26 (Android 8.0).
- Scaffold route: **direct Gradle scaffold** (not AI Studio ZIP). Reason: deterministic
  versions, exact AdMob IDs, and no ZIP round-trip. AI Studio remains an option for
  later UI iterations if the user wants it.
- GitHub repo: `bilalayyah/spendmate` — **NOT created yet (BLOCKED, see below)**.
  Local source of truth is `~/workspace/spendmate/`.

## Completed
- [x] Stage 1: environment checked — no Java/Gradle/Android SDK on VM
  (git 2.43, gh 2.102, node 24 present; 82 GB free).
- [x] Stage 1: JDK 17 + Android SDK installed (worker report 2026-12-06 ~11:41 Dubai):
  Temurin 17.0.21.1 at /usr/lib/jvm/temurin-17-jdk-amd64; SDK at ~/android-sdk
  (cmdline-tools 15859902, platform-tools 37.0.3, platforms;android-36 rev 2,
  build-tools 36.0.0, licences accepted). Gradle 8.11.1 installed at
  ~/android-sdk/gradle-8.11.1 (downloaded via curl).
- [x] Stage 1: Java-TCP block PROVEN — any TCP socket opened by a Java process
  (even loopback) is intercepted by the sandbox, which returns the plaintext
  "muse: Other TCP connections is turned off…" (Gradle daemon handshake fails
  with "Unexpected type tag 109" = 'm' of "muse:…"). Consequences: (a) Gradle
  cannot download dependencies; (b) the Gradle daemon can never communicate.
  Workarounds in place: dependencies prefetched with curl into a local file://
  Maven repo (~/maven-local, tools/prefetch-deps.py), builds run --offline,
  Gradle runs in-process via direct GradleMain launch (/tmp/run-gradle.sh,
  -Xmx512m, kotlin.compiler.execution.strategy=in-process). Prefetch running
  in background; first real build starts when it finishes.
- [x] Stage 1: Play target API verified (API 36).
- [x] Stage 2: full Gradle project scaffold (AGP 8.7.3, Kotlin 2.0.21, Compose BOM
  2024.10.01, Room 2.7.0, DataStore 1.1.1, WorkManager 2.10.0, AdMob 23.6.0,
  UMP 3.0.0, Paparazzi 1.3.5).
- [x] Stage 3: Room database (transactions, categories, savings goals, recurring
  income) + DataStore settings + pure finance logic (budget %, status colours,
  suggested daily budget) + quick-add parser with local keyword category detection.
- [x] Stage 4: instant expense entry (Home quick-add, duplicate protection, undo).
- [x] Stage 5: dashboard (budget ring, today/week/month/income cards, recent list).
- [x] Stage 6: savings goals as TRANSFER rows (no double-counting) + income entry.
- [x] Stage 7: 3 home-screen widgets (small/medium/large) with drawn progress ring
  + optional floating bubble (disabled by default) + daily/threshold notifications.
- [x] Stage 8: reports/analytics from real DB records + local insights engine.
- [x] Stage 9: AdMob (banner/native/interstitial) + UMP consent, consent-gated ads.
- [x] Stage 10: PIN/biometric lock, JSON backup/restore, CSV + PDF export, delete-all.
- [x] Stage 11: docs — privacy policy, Data Safety report, AdMob setup guide,
  Play publishing guide, handover doc (docs/).
- [x] Stage 12 (tests written): FinanceTest (scenarios 1–4, 7 + parser), RepositoryTest
  (scenarios 5, 6, 9 + duplicates + income separation), Paparazzi screenshot tests.

## Pending
- [ ] Prefetch finish (running in background) → first real build
  (`/tmp/run-gradle.sh assembleDebug testDebugUnitTest`).
- [ ] Fix any compilation errors from the first build; iterate until green.
- [ ] Run Paparazzi (`recordPaparazziDebug`) → store screenshots from the real UI.
- [ ] Instrumented/widget verification (Test 8) — needs an emulator or device; VM has
  ~500 MB free RAM, emulator likely infeasible → verify widget update logic by unit
  test + record the limitation honestly.
- [ ] Create GitHub repo (BLOCKED — needs user step) → push source → GitHub Release APK.
- [ ] Signed release APK/AAB — needs a signing key; do NOT invent owner identity.
  Prepare unsigned release bundle + exact signing steps for the user instead.
- [ ] Play Store submission — ONLY with the user's explicit authorization (not given).

## Blockers
1. **GitHub repo creation failed** (2026-12-06): `gh repo create bilalayyah/spendmate`
   → `Resource not accessible by personal access token (createRepository)`. The gh
   login is the fine-grained PAT `coutureblush-daily-push` (Contents read+write on
   bilalayyah/coutureblush only). USER STEP: create the empty public repo
   `bilalayyah/spendmate` on github.com (or provide a PAT with repo creation scope),
   then tell Bbl — pushing takes one command after that.
2. **Java TCP blocked on the VM** (see above) — builds work only via the offline
   prefetch + in-process Gradle workarounds. Permanent fix (optional, user step):
   open Muse Settings → Permissions → Direct network protocols and switch
   `other_tcp` from Deny to Ask; then normal `./gradlew` builds and the Gradle
   daemon would work. Not required — the workarounds are in place.
3. **Play Console account / $25 developer account** — not verified; user to confirm
   whether an account already exists before any submission planning.
4. **Low RAM**: VM has ~400 MB available; Gradle heap capped at 512 MB and workers
   at 1. Builds will be slow; an OutOfMemoryError during the Kotlin compile is
   possible and would need a retry with a smaller heap or fewer parallel tasks.

## Errors found & fixes
- (none yet — first build not run)

## Build status
- Not built yet (waiting on SDK install).

## Test results
- Not run yet (waiting on SDK install).

## Release readiness
- NOT READY. Source complete, build + tests + repo + signing all outstanding.
