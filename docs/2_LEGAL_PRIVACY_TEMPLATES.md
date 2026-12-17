# Legal / Privacy templates (DRAFTS for a lawyer to review. Not legal advice.)
Before go-live a lawyer who knows your state and financing model must review everything here.

## A. Customer agreement clauses (draft)
1. Phone is sold on instalments. Shop remains owner / has charge until the last EMI is paid (as per your sale terms).
2. The phone has a management app installed with the customer's consent. It cannot be removed and factory reset is blocked until the last EMI is paid.
3. **Lock:** if an EMI is overdue by more than __ grace days, after written/SMS notice on __ date, the shop may lock the phone. Emergency calls, calls to the shop and payment always work.
4. **Alarm:** the shop may sound an alarm for up to 2 minutes to help find the phone.
5. **Location:** the shop may request the phone's location only when the phone is lost, stolen, or the customer cannot be reached after __ notices. Each request is recorded with date, time and the person who made it.
6. **Unlock:** within __ hours of verified payment.
7. **Dispute:** the customer may dispute a lock or a payment entry by calling __ / writing to __. Shop replies within __ days. While a dispute is open, no adverse action is taken.
8. **End of agreement:** after the last EMI, all restrictions are removed and the app is released.
9. **Data:** name, mobile, IMEI, payment history, device status and location requests are kept for the loan period plus __ years, then deleted.
10. Interest/fees: stated in writing: rate __%, processing fee __, as per applicable law.

## B. Privacy notice (draft)
What we collect: name, mobile, IMEI, EMI and payment records, device battery/last seen, location only on a recorded request. Why: to manage the instalment sale and recover the device if lost. Who sees it: the shop's authorised staff and the platform administrator for support. Your rights: ask for a copy, correction, or deletion after the loan ends. Contact: __.

## C. Consent withdrawal
Customer may withdraw consent for location / alarm at any time in writing. Lock / protection rights under the instalment agreement continue until the dues are paid, as the agreement states. Shop records the request and acts within __ days.

## D. Retention
Payments / ledger: __ years (tax and accounting law). Audit logs: __ years. Location records: delete after __ days. Deleted customers: ledger is kept, personal fields removed after __ months.

## E. Incident response (short)
1. Suspected shop-account compromise: Super Admin suspends the shop, sends password reset, reviews Audit log.
2. Wrong lock: shop unlocks immediately, writes the reason in the ledger note, informs customer.
3. Data leak: disable affected accounts, rotate Firebase keys, tell affected customers and authorities as the law requires.
4. Lost Super Admin login: Firebase console owner creates a new platformAdmins document.

## F. Backup / restore
Firestore: enable scheduled backups (Blaze plan) or export manually each month. Test a restore once before go-live.
