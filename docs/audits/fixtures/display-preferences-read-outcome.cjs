/* SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors */
/* SPDX-License-Identifier: CC0-1.0 */
'use strict';

// Standalone, read-only demonstration with a synchronous in-memory adapter.
// null is the explicit absence sentinel. Other raw content still needs validation.
const defaults = Object.freeze({ theme: 'system', textSize: 'standard', motion: 'system' });

function previewRead(read) {
  let raw;
  try { raw = read(); }
  catch { return { state: 'unavailable', preview: { ...defaults } }; }
  if (raw === null) return { state: 'missing', preview: { ...defaults } };
  if (typeof raw !== 'string') return { state: 'unsupported', preview: { ...defaults } };
  return { state: 'stored-unvalidated', raw };
}

module.exports = { previewRead };

if (require.main === module) {
  const assert = require('node:assert/strict');
  const { test } = require('node:test');

  test('missing and unavailable both allow a neutral preview but remain different states', () => {
    const missing = previewRead(() => null);
    const unavailable = previewRead(() => { throw Error('synthetic unavailable'); });
    assert.equal(missing.state, 'missing');
    assert.equal(unavailable.state, 'unavailable');
    assert.deepEqual(missing.preview, defaults);
    assert.deepEqual(unavailable.preview, defaults);
    assert.notEqual(missing.preview, unavailable.preview);
  });

  test('blank, malformed and future values remain the original stored text', () => {
    for (const raw of ['', ' \r\n', '{', '{"version":99,"theme":"future"}\n']) {
      assert.deepEqual(previewRead(() => raw), { state: 'stored-unvalidated', raw });
    }
  });

  test('unrecognized adapter results are not silently treated as missing records', () => {
    for (const raw of [undefined, false, 0, {}]) {
      assert.deepEqual(previewRead(() => raw), { state: 'unsupported', preview: defaults });
    }
  });

  test('retry is a new explicit read; an earlier failure cannot replace a later stored value', () => {
    let calls = 0;
    const raw = ' { "theme": "dark", "motion": "reduced" }\n';
    const read = () => {
      if (++calls === 1) throw Error('synthetic unavailable');
      return raw;
    };
    const first = previewRead(read);
    assert.equal(first.state, 'unavailable');
    assert.equal(calls, 1);
    first.preview.theme = 'light';
    assert.deepEqual(previewRead(read), { state: 'stored-unvalidated', raw });
    assert.equal(calls, 2);
    assert.equal(previewRead(() => null).preview.theme, 'system');
  });
}
