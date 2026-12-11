# Test on real phones (do all before real customers)
Use a spare Android phone (Android 9 or newer, ideally also 13/14). Data will be erased.

| # | Test | Expected | Result |
|---|---|---|---|
| 1 | Factory reset, 6-tap, scan setup QR | App installs, opens consent screen | |
| 2 | Activate without ticking the box | Button stays disabled | |
| 3 | Activate | Shop panel shows Online, battery | |
| 4 | Settings: uninstall app / factory reset | Both blocked | |
| 5 | Panel Lock | Lock screen in < 1 min (open app) | |
| 6 | Lock screen: Call shop, 112, UPI | All open dialer / UPI | |
| 7 | Back / Home / Recents on lock | Blocked | |
| 8 | Wrong PIN x3 | 5 min wait | |
| 9 | Correct PIN | Unlocks 24h; shop sees pin_used in lockAck | |
| 10 | Record payment clearing overdue (as manager) | Auto unlock | |
| 11 | Record payment as collector on locked phone | Payment saved, stays locked (manager unlocks) | |
| 12 | Ring | Loud alarm, stops by itself in 2 min, customer sees note | |
| 13 | Get location | Notification on phone, Map link in panel | |
| 14 | Airplane mode 5 min, then Lock | Locks when back online | |
| 15 | Airplane mode only (not overdue) for 4 days | Does NOT lock | |
| 16 | Overdue + 72h offline (test: temporarily set constant to 1 minute) | Locks | |
| 17 | Set phone date backwards | Does not lock because of date; recovers on sync | |
| 18 | Reboot while locked | Lock returns | |
| 19 | Pay all EMIs | Protections removed, uninstall allowed | |
| 20 | Delete customer in panel | Phone released (not managed any more) | |
| 21 | Xiaomi / Oppo / Vivo battery saver on | Note if service gets killed | |
| 22 | Hindi language phone | App shows Hindi | |

# Go-live checklist
- [ ] Lawyer reviewed agreement, privacy notice, interest/fee rules, lock/location policy.
- [ ] Firebase on Blaze with a budget alert (or accept Spark limits).
- [ ] Rules published; `Tests` workflow green on GitHub.
- [ ] Build green; real release-signed APK (not debug) with your own keystore.
- [ ] All 22 phone tests done on at least 2 phone brands.
- [ ] First Super Admin + backup Super Admin created.
- [ ] Monthly Firestore export scheduled; restore tested once.
- [ ] Customers told in writing about lock, alarm, location, support number.
- [ ] Support and dispute phone number staffed.
- [ ] Start with 3-5 friendly customers for one month before wider use.
