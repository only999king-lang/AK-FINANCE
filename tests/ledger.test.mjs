// Tests the REAL functions inside admin-panel/index.html (extracted, not copied), so tests cannot drift from the app.
import { readFileSync } from 'node:fs';
import test from 'node:test';
import assert from 'node:assert/strict';

const html = readFileSync(new URL('../admin-panel/index.html', import.meta.url), 'utf8');
const line = n => html.match(new RegExp('const ' + n + '=[^\\n]*'))[0];
function grab(name) {
  const i = html.indexOf('function ' + name + '(');
  if (i < 0) throw new Error('missing function ' + name);
  let d = 0;
  for (let k = html.indexOf('{', i); k < html.length; k++) {
    if (html[k] === '{') d++;
    else if (html[k] === '}' && --d === 0) return html.slice(i, k + 1);
  }
}
const code = [line('pad'), line('fmtIso'), grab('addMonths'), grab('derive'), grab('calc')].join('\n') + '\nreturn {addMonths,derive,calc};';
const make = vals => new Function('$', code)(id => ({ value: vals[id] ?? '' }));
const { addMonths, derive } = make({});

test('addMonths clamps to month end and handles leap years', () => {
  assert.equal(addMonths('2027-01-31', 1), '2027-02-28');
  assert.equal(addMonths('2027-11-30', 3), '2028-02-29');
  assert.equal(addMonths('2027-12-15', 1), '2028-01-15');
});

test('installments always add up exactly to total (random inputs)', () => {
  let seed = 12345; const rnd = () => (seed = (seed * 1103515245 + 12345) % 2147483648) / 2147483648;
  for (let i = 0; i < 500; i++) {
    const price = 1000 + Math.floor(rnd() * 90000), down = Math.floor(rnd() * price * 0.5), mo = 1 + Math.floor(rnd() * 24), r = Math.floor(rnd() * 30);
    const c = make({ cP: String(price), cD: String(down), cMo: String(mo), cR: String(r), cF: '2027-01-31' }).calc();
    assert.ok(c, 'calc returned null');
    assert.equal(c.s.reduce((a, x) => a + x.amount, 0), c.tot);
    assert.equal(c.s.length, mo);
    assert.ok(c.s.every(x => Number.isInteger(x.amount) && x.amount > 0));
  }
});

test('invalid input is rejected', () => {
  assert.equal(make({ cP: '1000', cD: '1000', cMo: '3', cF: '2027-01-01' }).calc(), null);   // down >= price
  assert.equal(make({ cP: '1000', cMo: '30', cF: '2027-01-01' }).calc(), null);               // too many months
  assert.equal(make({ cP: '1000', cMo: '3', cF: '' }).calc(), null);                          // no date
});

test('payments clear the oldest installment first; next due date moves', () => {
  const s = [150000, 150000, 150000].map((a, i) => ({ date: '2020-0' + (i + 1) + '-15', amount: a }));
  assert.deepEqual(derive(s, 0, 3), { paidTotal: 0, dueAmount: 450000, nextDueDate: '2020-01-15', overdueAmount: 450000 });
  assert.equal(derive(s, 150000, 3).nextDueDate, '2020-02-15');
  assert.equal(derive(s, 100000, 3).nextDueDate, '2020-01-15');          // partial: date does not move
  assert.equal(derive(s, 100000, 3).dueAmount, 350000);
  assert.equal(derive(s, 300000, 3).overdueAmount, 150000);
  const done = derive(s, 450000, 3);
  assert.equal(done.nextDueDate, 'DONE'); assert.equal(done.dueAmount, 0); assert.equal(done.overdueAmount, 0);
});

test('overpayment never makes due negative; grace days respected', () => {
  const far = [{ date: '2999-01-01', amount: 1000 }];
  assert.equal(derive(far, 5000, 0).dueAmount, 0);
  assert.equal(derive(far, 0, 3).overdueAmount, 0);                       // not yet due, so not overdue
});

test('reversal restores the debt (paid goes down, due goes up)', () => {
  const s = [{ date: '2020-01-15', amount: 1000 }, { date: '2020-02-15', amount: 1000 }];
  assert.equal(derive(s, 2000, 3).nextDueDate, 'DONE');
  const back = derive(s, 1000, 3);
  assert.equal(back.nextDueDate, '2020-02-15'); assert.equal(back.dueAmount, 1000);
});
