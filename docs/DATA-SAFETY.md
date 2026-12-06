# SpendMate — Google Play Data Safety preparation

Prepared 2026-12-06. Fill this into Play Console → App content → Data safety
exactly as written; do not claim "no data collected" — the AdMob SDK collects
advertising-related data (see below).

## Data collected (by third-party SDKs, not by SpendMate itself)

| Data type | Collected by | Purpose | Shared? |
|---|---|---|---|
| Device or other IDs (Advertising ID) | Google Mobile Ads SDK | Advertising, fraud prevention, analytics | Yes — with Google (ad serving) |
| App info & performance (crash logs, diagnostics via Play) | Google Play services | App functionality, analytics | Yes — with Google |
| Approximate location (only if granted; app does not request it) | Google Mobile Ads SDK | Advertising | Yes — with Google |

## Data NOT collected
- Personal info (name, email, phone, address): **not collected**.
- Financial info (transactions, income, savings): stored **locally only**, never
  collected, never shared, never transmitted to any server or ad service.
- Photos, videos, audio, files, contacts, messages: **not collected**.
- Precise location, health, contacts: **not collected**.

## Security practices (declare in Play Console)
- Data encrypted in transit: **yes** (all SDK traffic is HTTPS; local data never
  leaves the device).
- Data encrypted at rest: local Room database relies on device encryption;
  PIN lock hashes the PIN (salted SHA-256) and never stores it in plain text.
- Users can request data deletion: **yes** — in-app "Delete all my data" and
  uninstall removes local data. There is no server account to delete.
- Independent security review: no.

## Declarations
- Ads declaration: **Yes, the app contains ads** (AdMob banner, native, interstitial).
- Target audience: adults (general audience, 13+). **Not** designed for children.
- App access: no login, no restricted content — no credentials needed for review.
- Financial features declaration: personal expense tracking and budgeting only.
  **Not** a banking, lending, investment or payment-processing service.
