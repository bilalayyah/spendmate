# SpendMate — AdMob setup guide

## IDs in use (supplied by the owner, 2026-12-06)

- App ID: `ca-app-pub-7342625654735559~6775345531` — in `AndroidManifest.xml`
  (`com.google.android.gms.ads.APPLICATION_ID`).
- Banner: `ca-app-pub-7342625654735559/3380906331`
- Interstitial: `ca-app-pub-7342625654735559/8499490749`
- Native: `ca-app-pub-7342625654735559/5079120485`

All three unit IDs live in `ads/AdConfig.kt`. Debug builds automatically use
Google's official test ad units, so development never generates real impressions.

> The AdMob pair from 11:10 that day belongs to a DIFFERENT app — never use it
> in SpendMate.

## Placement rules (enforced in `ads/AdManager.kt`)

- Banner: bottom of Transactions and Reports only. Never near the Add button,
  never over the remaining-budget display, keyboard, or any button.
- Native: labelled "Ad" at all times.
- Interstitial: only at a natural break (leaving the Reports screen), at most
  once per 10 minutes, never during expense entry or at every navigation.
- All ads are consent-gated through Google UMP (`ads/ConsentManager.kt`):
  ads load only when consent status is OBTAINED or NOT_REQUIRED. Privacy
  Options are reachable from Settings.

## Before first release

1. In AdMob, confirm the app is linked to the Play Store listing once published.
2. New ad units can take up to an hour to start serving.
3. Never click your own ads or generate artificial impressions.
4. If ads do not appear in release, check UMP consent state first, then the
   AdMob "ad units" status page.
