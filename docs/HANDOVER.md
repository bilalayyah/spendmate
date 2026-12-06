# SpendMate — Owner handover

## What was delivered
- Full Kotlin / Jetpack Compose source in `~/workspace/spendmate/` (GitHub repo
  `bilalayyah/spendmate` pending creation — see blockers in `DEV-REPORT.md`).
- Debug APK: pending first successful build (Android SDK install in progress).
- Signed release APK/AAB: **not yet** — needs the owner's keystore (exact steps
  in `docs/PLAY-PUBLISHING-GUIDE.md`, "Signing"). An unsigned release bundle can
  be produced now; do not ship it.
- App icon + feature graphic: `store-graphics/`.
- Screenshots: `screenshots/` (Paparazzi renders of the real UI).
- Privacy policy, Data Safety report, AdMob setup guide, Play publishing guide,
  store listing draft: `docs/`.

## AdMob (owner-supplied, live in code)
- App ID ending `~6775345531`; Banner `/3380906331`; Interstitial `/8499490749`;
  Native `/5079120485`. Debug builds use Google test IDs automatically.
- The other app's pair from 11:10 on 2026-12-06 is NOT in this project.

## Owner actions still needed
1. Create the empty public GitHub repo `bilalayyah/spendmate` (or give Bbl a PAT
   with repo-creation scope) so the source can be pushed.
2. Confirm whether a Google Play developer account already exists ($25 one-time).
3. Supply contact email + support website + privacy-policy hosting URL (or
   approve hosting the policy on an existing site).
4. Create the release keystore (steps in the publishing guide) and keep it safe.
5. Explicitly authorize any Play Store submission — nothing is submitted without it.
6. Closed testing: 12 testers for 14 days (verify in Play Console).

## What NOT to do
- Never click your own ads.
- Never use the other app's AdMob IDs in SpendMate.
- Never publish the privacy policy with `[placeholders]` still in it.
