# User Manual (Hindi / Hinglish)

## Super Admin (aap)
1. `super-admin.html` kholo, login karo.
2. Pehli baar: **Default plans banao**. Price/quota aap badal sakte ho.
3. **Naya shop banao**: shop, owner, email, phone, plan, expiry. Owner ko email milta hai (password khud set karega).
4. Shop ka payment aane par: **Renew** dabao, amount + UPI/bank reference likho (aap pehle bank mein check karo).
5. Shop band karna ho: **Suspend** (reason zaroori). Isse sirf shop ka naya enrollment rukta hai. Customers ke phone par asar nahi.
6. Neeche **Audit log** mein har action ka record.

## Shopkeeper
1. `index.html` kholo, login karo. Pehle **Shop profile** bharo: naam, support phone, UPI ID, APK URL + checksum.
2. **Naya customer + EMI calculator**: naam, mobile, model, IMEI, price, down payment, mahine, interest (manual, 0 bhi chalega), pehli date. Schedule neeche dikhta hai. Customer ki sahmati ka box tick karo, phir **Customer jodo**.
3. **Recovery PIN** sirf ek baar dikhta hai, note karo. Customer ko tabhi do jab agreement ke hisaab se zaroori ho. Kho jaye to "Naya Recovery PIN".
4. **Enroll QR**: ye phone ke setup ka QR hai (phone factory reset hona chahiye).
5. EMI aane par **Record EMI** dabao. Payment edit/delete nahi hoti. Galti ho to **Ledger > Reverse**.
6. **Lock / Unlock / Ring / Get location**: sirf Owner/Manager. Collector sirf payment likh sakta hai.
7. Phone badla ya reset hua: **Phone dobara enroll**.
8. Customer ka loan band: **Delete**. Phone apne aap poori tarah free ho jata hai (internet par).

## Customer (phone par)
- App mein pending amount, agli EMI date aur UPI se payment ka button dikhta hai.
- Lock hone par bhi **Call shop**, **Emergency 112** aur UPI pay chalte hain.
- Recovery PIN dukaan se lo.
- Galat jaankari ya shikayat: dukaan se sampark karo (agreement mein likha number).
