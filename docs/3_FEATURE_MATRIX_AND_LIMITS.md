# Feature matrix (honest status)
Legend: TESTED = automated test passed here. WRITTEN = code exists, not yet run against real Firebase / real phone. CI = test is written and runs on GitHub, result not seen yet. NOT DONE = not built.

| Area | Feature | Status |
|---|---|---|
| EMI maths | Schedule, rounding, due-date moves, partial/advance, reversal | TESTED (node tests, 6 pass) |
| Rules | Tenant isolation, quota, expiry, immutable payments, device limits, one-time enrollment | WRITTEN + CI test (10 cases) |
| Shop panel | Login, add customer, calculator, search/filter, lock/unlock/ring/locate, payments, ledger, reverse, QR, re-enroll, CSV, audit log | WRITTEN |
| Super Admin | Create shop + owner, plans, quota, expiry, renew with reference, suspend/reactivate, audit | WRITTEN |
| Android app | Consent, enrollment, kiosk lock, PIN, alarm, location, boot, 15-min sync, offline 72h rule, protections | WRITTEN (not compiled yet) |
| Provisioning | QR with APK URL + checksum | WRITTEN, needs a real phone test |
| CI | APK build + tests on GitHub | WRITTEN, first run pending |
| Server-side ledger calculation | Needs Cloud Functions (Blaze plan) | NOT DONE (client calculates, rules restrict fields) |
| Shop self-service subscription request | Owner submits payment, Super Admin approves | NOT DONE (Super Admin records renewal directly) |
| Staff accounts (manager/collector) creation UI | | NOT DONE (create in Firebase console: Auth user + users/{uid}) |
| Customer disputes pause lock | | NOT DONE (process only: shop must unlock) |
| Receipts PDF, reports beyond CSV | | NOT DONE |
| Play Store release / signed release APK | | NOT DONE (debug APK) |
| Customer web login / complaints portal | | NOT DONE |

# Known limits (important)
- Device Owner needs a factory-reset phone and QR setup. Without reset: limited mode (customer can remove the app).
- A phone that is off, offline, or force-restricted by the maker cannot obey commands until it is back online.
- Android 12-15 limit background services and location. The 15-minute sync is the fallback, so lock/alarm may be delayed.
- Anything computed in the browser (balances) is trusted from shop staff. Rules block other users, but a malicious owner could edit their own shop's numbers. Server-side calculation needs Blaze.
- Shop's SaaS expiry/suspension never locks any customer phone.
- If a shop disappears: Super Admin can delete that customer's document in Firebase console, which releases the phone when it next connects.
