# SpendMate — Daily Expense Tracker

**Track Every Expense. Control Every Day. Save More.**

Native Android app (Kotlin, Jetpack Compose, Material 3, Room, DataStore,
WorkManager, App Widgets, Google Mobile Ads + UMP consent). Offline-first;
all financial data stays on the device by default. Default currency AED.

## Build

Prerequisites: JDK 17, Android SDK with `platforms;android-36` and
`build-tools;36.0.0`. Set `ANDROID_HOME` (or `ANDROID_SDK_ROOT`).

```bash
./gradlew assembleDebug          # debug APK
./gradlew testDebugUnitTest      # unit tests (incl. the 10 master-prompt scenarios)
./gradlew recordPaparazziDebug   # screenshots of the real UI (build/paparazzi)
./gradlew bundleRelease          # release AAB (signing configured by the owner)
```

## Features

- Instant expense entry: type `2`, `2 tea`, `15 taxi` — amount + optional note,
  automatic local keyword category detection, undo, edit, delete.
- Dashboard: daily budget ring (green <70%, orange 70–90%, red >90%, dark red
  over budget), today / week / month / income cards, recent transactions.
- Budgets: daily/weekly/monthly/category, carry-forward setting, overspend
  warnings — recording an expense is never blocked.
- Savings goals as **transfers**, never expenses (no double-counting).
- Income: salary / freelance / business / bonus / other; recurring income is
  only ever applied with the user's confirmation.
- Reports & insights computed from real records only — no sample data.
- Home-screen widgets (small / medium / large) + optional floating bubble
  (off by default, overlay permission only on enable).
- Notifications: morning reminder, 50% / 80% / 100% alerts, evening summary.
- PIN / biometric lock, JSON backup & restore, CSV + PDF export, delete-all.
- AdMob banner / native / interstitial, consent-gated via Google UMP.
  Interstitials only at natural breaks, never during expense entry.

## Project layout

- `app/src/main/java/com/spendmate/app/` — `data/` (Room + DataStore),
  `domain/` (finance math, parser, insights), `ui/` (Compose screens),
  `ads/` (AdMob + UMP), `widget/`, `notifications/`, `backup/`, `security/`.
- `app/src/test/` — unit tests + Paparazzi screenshot tests.
- `docs/` — privacy policy, Data Safety report, AdMob setup, Play guide, handover.

## Status

Source complete; first build pending Android SDK install. See `DEV-REPORT.md`.
Play Store submission only with the owner's explicit authorization.
