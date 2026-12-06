# SpendMate — Play Store publishing guide

**Do not submit anything without the owner's explicit authorization.**

## Technical checklist
- [x] Unique application ID: `com.spendmate.app`
- [x] Target SDK 36 (Android 16) — required for new apps since 31 Aug 2026
- [x] Min SDK 26 (Android 8.0)
- [x] versionCode 1, versionName 1.0.0
- [ ] Signed AAB (`./gradlew bundleRelease`) — needs the owner's signing key;
      see "Signing" below. Play App Signing is enabled in Play Console by default.
- [ ] Release build tested on a real device (debug APK first).

## Signing (owner step — keystore must be created once and kept safe)
```bash
keytool -genkeypair -v -keystore spendmate-release.keystore \
  -alias spendmate -keyalg RSA -keysize 2048 -validity 10000
```
Then create `keystore.properties` (never commit it):
```properties
storeFile=../spendmate-release.keystore
storePassword=<STORE_PASSWORD>
keyAlias=spendmate
keyPassword=<KEY_PASSWORD>
```
Add the signing config to `app/build.gradle.kts` release block and run
`./gradlew bundleRelease`. Back up the keystore + passwords offline — a lost
keystore means a new app listing.

## Store listing
- App name: SpendMate
- Short description (80 chars): "Track every expense in seconds. Control every day. Save more."
- Full description: see `docs/STORE-LISTING.md` (draft, owner to approve).
- Category: Finance. Tags: expense tracker, budget, savings.
- Contact email / support website / privacy policy URL: owner to supply
  (placeholders in `docs/PRIVACY-POLICY.md`).
- App icon 512×512: `store-graphics/icon-512.png`. Feature graphic 1024×500:
  `store-graphics/feature-graphic-1024x500.png`.
- Screenshots: `screenshots/` — generated from the real UI via Paparazzi
  (`./gradlew recordPaparazziDebug`).
- Content rating: complete the questionnaire (Finance, no user-generated content).
- Target audience: adults, 13+. Not for children.
- Ads declaration: contains ads (AdMob). Data Safety: see `docs/DATA-SAFETY.md`.
- App access: no login required — declare "no special access needed".
- Permissions declarations: notifications (optional), overlay (optional, only
  when the user enables the bubble) — no SMS/call-log/location permissions.

## Testing track (new personal Play Console accounts)
New personal accounts must run **Closed Testing with at least 12 testers for
14 continuous days** before production is available. Verify the exact
requirement in the owner's Play Console, then:
1. Upload AAB to Internal Testing → verify install + core flows.
2. Closed Testing → 12 testers, 14 days, collect feedback.
3. Production submission → Google review (days; do not promise a date).

## After approval
- Monitor Play Console: crashes (ANRs), reviews, Data Safety.
- Never click own ads. New ad units can take ~1 hour to serve.
