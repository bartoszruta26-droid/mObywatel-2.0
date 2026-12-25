/* SPDX-License-Identifier: CC0-1.0 */
/* SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors */
'use strict';

// Standalone model with fabricated values in a Map, not browser storage.
// The compare/read sequence is not an atomic storage transaction.
const key = 'demo.appearance';
const defaults = Object.freeze({theme: 'system', textPercent: 100});

function confirmReset(store, expected, applied) {
  const preserve = status => ({status, applied: {...applied}});
  const confirmed = () => ({status: 'reset-confirmed', applied: {...defaults}});
  let before;
  try { before = store.read(key); }
  catch { return preserve('read-unavailable'); }
  if (before === null) return confirmed(); // Already absent; nothing to remove.
  if (typeof before !== 'string' || typeof expected !== 'string') {
    return preserve('read-unavailable');
  }
  if (before !== expected) return preserve('changed-since-preview');
  try { store.remove(key); }
  catch { /* The adapter can fail after removing the record. Check the result. */ }
  let after;
  try { after = store.read(key); }
  catch { return preserve('reset-unconfirmed'); }
  return after === null ? confirmed() : preserve('reset-unconfirmed');
}

module.exports = { confirmReset };

if (require.main === module) {
  const assert = require('node:assert/strict');
  const test = require('node:test');
  const current = {theme: 'dark', textPercent: 150};
  function fixture({removeMode, failReadAt, raw = 'old-appearance'} = {}) {
    const values = new Map([[key, raw], ['demo.order', 'unchanged']]);
    const operations = [];
    let reads = 0;
    const store = {
      read(name) {
        operations.push(['read',name]);
        if (++reads === failReadAt) throw new Error('fictional read failure');
        return values.has(name) ? values.get(name) : null;
      },
      remove(name) {
        operations.push(['remove',name]);
        if (removeMode !== 'ignored') values.delete(name);
        if (removeMode === 'throw-after') throw new Error('fictional receipt failure');
      },
    };
    return {store, operations, values};
  }

  test('normal reset and a lost acknowledgment both require observing the missing record', () => {
    for (const removeMode of ['normal','throw-after']) {
      const f=fixture({removeMode});
      assert.deepEqual(confirmReset(f.store,'old-appearance',current),
        {status:'reset-confirmed',applied:{theme:'system',textPercent:100}});
      assert.deepEqual(f.operations,[['read',key],['remove',key],['read',key]]);
      assert.equal(f.values.get('demo.order'),'unchanged');
    }
  });

  test('an ignored removal leaves the shown appearance unchanged', () => {
    const f=fixture({removeMode:'ignored'});
    assert.deepEqual(confirmReset(f.store,'old-appearance',current),
      {status:'reset-unconfirmed',applied:current});
    assert.equal(f.values.get(key),'old-appearance');
  });

  test('an explicit check after failed readback does not remove a second time', () => {
    const f=fixture({failReadAt:2});
    assert.deepEqual(confirmReset(f.store,'old-appearance',current),
      {status:'reset-unconfirmed',applied:current});
    assert.equal(confirmReset(f.store,'old-appearance',current).status,'reset-confirmed');
    assert.equal(f.operations.filter(([action])=>action==='remove').length,1);
  });

  test('a newer stored appearance or an unavailable initial read does not trigger a reset', () => {
    for (const [options, status] of [
      [{raw:'newer-appearance'},'changed-since-preview'],
      [{failReadAt:1},'read-unavailable'],
    ]) {
      const f=fixture(options);
      assert.deepEqual(confirmReset(f.store,'old-appearance',current),{status,applied:current});
      assert.deepEqual(f.operations,[['read',key]]);
    }
  });
}
