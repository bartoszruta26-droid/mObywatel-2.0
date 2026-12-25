/* SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors */
/* SPDX-License-Identifier: EUPL-1.2 */
'use strict';

// Neutral appearance fixture only. Its adapter is synchronous and in memory.
// Readback confirms the observed value, not persistence across restarts or
// atomic compare-and-set between views.
function confirmPreference(adapter, previous, desired) {
  let observed;
  try { observed = adapter.read(); }
  catch { return 'unavailable'; }
  if (observed === desired) return 'already-current';
  if (observed !== previous) return 'conflict';
  // Exactly one attempt in response to an explicit save. The adapter can
  // throw after making the change, so the return value is not confirmation.
  try { adapter.write(desired); } catch { /* Reconcile with readback below. */ }
  try { return adapter.read() === desired ? 'confirmed' : 'unconfirmed'; }
  catch { return 'unconfirmed'; }
}

module.exports = {confirmPreference};

if (require.main === module) {
  const {test} = require('node:test');
  const assert = require('node:assert/strict');

  const previous = '{"theme":"light","textSize":"standard","motion":"system"}';
  const desired = '{"theme":"dark","textSize":"standard","motion":"system"}';
  const different = '{"theme":"light","textSize":"large","motion":"reduced"}';
  function fixture({mode='normal', first=previous}={}) {
    let value = first;
    let reads = 0, writes = 0;
    return {
      read() {
        reads++;
        if (mode === 'read-blocked' || (mode === 'readback-once' && reads === 2)) {
          throw Error('unavailable storage');
        }
        return value;
      },
      write(next) {
        writes++;
        if (mode === 'silent') return;
        value = mode === 'other-value' ? different : next;
        if (mode === 'throw-after') throw Error('unconfirmed write');
      },
      attempts: () => writes,
      saved: () => value,
    };
  }

  test('an acknowledged write is only confirmed by observing the requested value', () => {
    const store = fixture();
    assert.equal(confirmPreference(store, previous, desired), 'confirmed');
    assert.equal(store.attempts(), 1);
    assert.deepEqual(JSON.parse(store.saved()), {theme:'dark', textSize:'standard', motion:'system'});
  });
  test('a silently dropped write or a different observed value stays unconfirmed', () => {
    for (const [mode, raw] of [['silent', previous], ['other-value', different]]) {
      const store = fixture({mode});
      assert.equal(confirmPreference(store, previous, desired), 'unconfirmed');
      assert.equal(store.attempts(), 1);
      assert.equal(store.saved(), raw);
    }
  });
  test('a throw after writing can still be reconciled by successful readback', () => {
    const store = fixture({mode:'throw-after'});
    assert.equal(confirmPreference(store, previous, desired), 'confirmed');
    assert.equal(store.attempts(), 1);
  });
  test('a failed readback followed by an explicit retry does not repeat a saved write', () => {
    const store = fixture({mode:'readback-once'});
    assert.equal(confirmPreference(store, previous, desired), 'unconfirmed');
    assert.equal(confirmPreference(store, previous, desired), 'already-current');
    assert.equal(store.attempts(), 1);
  });
  test('an unknown starting state or an unavailable read never triggers a write', () => {
    for (const [options, expected] of [[{first:different}, 'conflict'], [{mode:'read-blocked'}, 'unavailable']]) {
      const store = fixture(options);
      assert.equal(confirmPreference(store, previous, desired), expected);
      assert.equal(store.attempts(), 0);
    }
  });
}
