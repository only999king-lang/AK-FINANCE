// Firestore rules tests. Run in CI with the Firebase emulator (npm run test:rules). Cross-tenant attack cases included.
import { readFileSync } from 'node:fs';
import test, { before, after, beforeEach } from 'node:test';
import { initializeTestEnvironment, assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { doc, setDoc, getDoc, getDocs, updateDoc, deleteDoc, collection, writeBatch, increment, Timestamp, serverTimestamp } from 'firebase/firestore';

let env;
const future = () => Timestamp.fromMillis(Date.now() + 30 * 864e5);
const past = () => Timestamp.fromMillis(Date.now() - 864e5);
const as = uid => env.authenticatedContext(uid).firestore();
const cust = (extra = {}) => ({ shopId: 'shopA', name: 'N', deviceUid: null, enrollTokenId: 'tx', isLocked: false, playAlarm: false, requestLocation: false,
  paidTotal: 0, dueAmount: 100, nextDueDate: '2027-01-01', overdueAmount: 0, battery: 50, lastSeen: 1, ...extra });

before(async () => {
  env = await initializeTestEnvironment({ projectId: 'demo-retailpay', firestore: { rules: readFileSync(new URL('../firebase/firestore.rules', import.meta.url), 'utf8') } });
});
after(async () => { await env.cleanup(); });

beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async ctx => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'platformAdmins/sa1'), { ok: 1 });
    await setDoc(doc(db, 'users/ownerA'), { shopId: 'shopA', role: 'owner', active: true });
    await setDoc(doc(db, 'users/collA'), { shopId: 'shopA', role: 'collector', active: true });
    await setDoc(doc(db, 'users/ownerB'), { shopId: 'shopB', role: 'owner', active: true });
    await setDoc(doc(db, 'shops/shopA'), { shopName: 'A', status: 'active', deviceQuota: 1, activeDevicesCount: 0, subscriptionExpiry: future(), upiId: '' });
    await setDoc(doc(db, 'shops/shopB'), { shopName: 'B', status: 'active', deviceQuota: 5, activeDevicesCount: 0, subscriptionExpiry: past(), upiId: '' });
    await setDoc(doc(db, 'shops/shopA/customers/c1'), cust({ deviceUid: 'dev1', enrollTokenId: 'tok1' }));
    await setDoc(doc(db, 'shops/shopA/customers/c2'), cust({ enrollTokenId: 'tok2' }));
    await setDoc(doc(db, 'shops/shopA/enroll/tok2'), { customerId: 'c2', claimedBy: null, expiresAt: future() });
    await setDoc(doc(db, 'shops/shopB/customers/b1'), cust({ shopId: 'shopB' }));
  });
});

test('cross-tenant: shop B owner cannot read or list shop A customers', async () => {
  await assertFails(getDoc(doc(as('ownerB'), 'shops/shopA/customers/c1')));
  await assertFails(getDocs(collection(as('ownerB'), 'shops/shopA/customers')));
  await assertFails(updateDoc(doc(as('ownerB'), 'shops/shopA/customers/c1'), { isLocked: true }));
  await assertSucceeds(getDoc(doc(as('ownerA'), 'shops/shopA/customers/c1')));
});

test('super admin can read any shop; plain user cannot', async () => {
  await assertSucceeds(getDoc(doc(as('sa1'), 'shops/shopA/customers/c1')));
  await assertFails(getDoc(doc(as('nobody'), 'shops/shopA')));
});

test('collector cannot lock; collector can update payment-derived fields only', async () => {
  const d = as('collA');
  await assertFails(updateDoc(doc(d, 'shops/shopA/customers/c1'), { isLocked: true }));
  await assertSucceeds(updateDoc(doc(d, 'shops/shopA/customers/c1'), { paidTotal: 50, dueAmount: 50 }));
  await assertSucceeds(updateDoc(doc(as('ownerA'), 'shops/shopA/customers/c1'), { isLocked: true }));
});

test('device can send telemetry but can never change lock, alarm or schedule', async () => {
  const d = as('dev1');
  await assertSucceeds(updateDoc(doc(d, 'shops/shopA/customers/c1'), { battery: 40, lastSeen: 2 }));
  await assertFails(updateDoc(doc(d, 'shops/shopA/customers/c1'), { isLocked: true }));
  await assertFails(updateDoc(doc(d, 'shops/shopA/customers/c1'), { playAlarm: true }));
  await assertFails(updateDoc(doc(d, 'shops/shopA/customers/c1'), { dueAmount: 0 }));
  await assertFails(getDoc(doc(as('devOther'), 'shops/shopA/customers/c1')));
  await assertSucceeds(getDoc(doc(d, 'shops/shopA/customers/c1')));
});

test('device quota is enforced by rules (free plan = 1 device)', async () => {
  const db = as('ownerA');
  const add = id => { const b = writeBatch(db); b.set(doc(db, 'shops/shopA/customers/' + id), cust());
    b.update(doc(db, 'shops/shopA'), { activeDevicesCount: increment(1) }); return b.commit(); };
  await assertSucceeds(add('n1'));
  await assertFails(add('n2'));
});

test('expired subscription blocks new customers, existing data still readable', async () => {
  const db = as('ownerB');
  const b = writeBatch(db); b.set(doc(db, 'shops/shopB/customers/n1'), cust({ shopId: 'shopB' }));
  b.update(doc(db, 'shops/shopB'), { activeDevicesCount: increment(1) });
  await assertFails(b.commit());
  await assertSucceeds(getDoc(doc(db, 'shops/shopB/customers/b1')));
});

test('owner cannot raise own quota or touch plan fields', async () => {
  const db = as('ownerA');
  await assertFails(updateDoc(doc(db, 'shops/shopA'), { deviceQuota: 999 }));
  await assertFails(updateDoc(doc(db, 'shops/shopA'), { status: 'active', planId: 'enterprise' }));
  await assertSucceeds(updateDoc(doc(db, 'shops/shopA'), { upiId: 'shop@upi' }));
});

test('payments are immutable and must be positive integers', async () => {
  const db = as('collA'), p = id => doc(db, 'shops/shopA/customers/c1/payments/' + id);
  await assertSucceeds(setDoc(p('p1'), { kind: 'payment', amount: 500, by: 'collA' }));
  await assertFails(updateDoc(p('p1'), { amount: 1 }));
  await assertFails(deleteDoc(p('p1')));
  await assertFails(setDoc(p('p2'), { kind: 'payment', amount: -5, by: 'collA' }));
  await assertFails(setDoc(p('p3'), { kind: 'payment', amount: 1.5, by: 'collA' }));
  await assertFails(setDoc(p('p4'), { kind: 'payment', amount: 5, by: 'someoneElse' }));
});

test('enrollment token: one phone only, cannot be listed', async () => {
  const claim = uid => { const db = as(uid), b = writeBatch(db);
    b.update(doc(db, 'shops/shopA/enroll/tok2'), { claimedBy: uid, claimedAt: serverTimestamp() });
    b.update(doc(db, 'shops/shopA/customers/c2'), { deviceUid: uid, enrolledAt: serverTimestamp(), agreementAcceptedAt: serverTimestamp() });
    return b.commit(); };
  await assertFails(getDocs(collection(as('devNew'), 'shops/shopA/enroll')));
  await assertSucceeds(claim('devNew'));
  await assertFails(claim('devEvil'));
});

test('subscription payments: only super admin can record', async () => {
  await assertFails(setDoc(doc(as('ownerA'), 'shops/shopA/subscriptionPayments/s1'), { amount: 100, months: 1 }));
  await assertSucceeds(setDoc(doc(as('sa1'), 'shops/shopA/subscriptionPayments/s1'), { amount: 100, months: 1 }));
  await assertFails(updateDoc(doc(as('sa1'), 'shops/shopA/subscriptionPayments/s1'), { amount: 1 }));
});
