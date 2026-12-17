/* SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors */
/* SPDX-License-Identifier: CC0-1.0 */
'use strict';

// Standalone experiment in memory: no app, browser storage or filesystem access.
// Keep the original text even after success. No implicit migration on read.
const OPTIONS = Object.freeze({
  theme: ['system', 'light', 'dark'],
  textSize: ['standard', 'large'],
  motion: ['system', 'reduced'],
});

function propose(raw) {
  if (typeof raw !== 'string') return { status: 'unreadable' };
  let input;
  try { input = JSON.parse(raw); } catch { return { status: 'unreadable' }; }
  if (!input || typeof input !== 'object' || Array.isArray(input) ||
      !Number.isInteger(input.version)) return { status: 'unreadable' };
  if (input.version !== 1) return { status: 'not-legacy' };
  if (Object.keys(input).some(key => key !== 'version' && !Object.hasOwn(OPTIONS, key))) {
    return { status: 'unsupported-field' };
  }
  const preferences = {};
  for (const [key, choices] of Object.entries(OPTIONS)) {
    const value = Object.hasOwn(input, key) ? input[key] : choices[0];
    if (!choices.includes(value)) return { status: 'unsupported-value' };
    preferences[key] = value;
  }
  return { status: 'ready', payload: JSON.stringify({ version: 2, preferences }) };
}

function migrationDemo(initialLegacy, initialCurrent = null) {
  let legacy = initialLegacy, current = initialCurrent, revision = 0, pending = null;
  let nextWriteFails = false;
  return {
    snapshot: () => ({ legacy, current }),
    preview() {
      pending = null;
      if (current !== null) return { status: 'destination-occupied' };
      const result = propose(legacy);
      if (result.status === 'ready') pending = { payload: result.payload, revision };
      return { ...result };
    },
    cancel() { pending = null; },
    confirm() {
      if (!pending) return 'no-preview';
      const plan = pending;
      pending = null;
      if (plan.revision !== revision || current !== null) return 'stale-preview';
      if (nextWriteFails) {
        nextWriteFails = false;
        return 'write-failed';
      }
      current = plan.payload;
      revision++;
      return 'copied';
    },
    replaceFixture(nextLegacy, nextCurrent) {
      legacy = nextLegacy; current = nextCurrent; revision++;
    },
    simulateWriteFailure() { nextWriteFails = true; },
  };
}

module.exports = { migrationDemo };

if (require.main === module) {
  const assert = require('node:assert/strict');
  const { test } = require('node:test');
  const old = '{ "version":1, "theme":"dark", "textSize":"large" }\n';

  test('preview does not save; confirmation copies known values and leaves exact old text', () => {
    const m = migrationDemo(old);
    const plan = m.preview();
    assert.equal(plan.status, 'ready');
    assert.deepEqual(m.snapshot(), { legacy: old, current: null });
    assert.equal(m.confirm(), 'copied');
    assert.deepEqual(JSON.parse(m.snapshot().current), {
      version: 2, preferences: { theme: 'dark', textSize: 'large', motion: 'system' },
    });
    assert.equal(m.snapshot().legacy, old);
    assert.equal(m.confirm(), 'no-preview');
  });

  test('cancellation and failed writes preserve both records and require a fresh preview', () => {
    const m = migrationDemo(old);
    m.preview();
    m.cancel();
    assert.equal(m.confirm(), 'no-preview');
    m.preview();
    m.simulateWriteFailure();
    assert.equal(m.confirm(), 'write-failed');
    assert.deepEqual(m.snapshot(), { legacy: old, current: null });
    assert.equal(m.confirm(), 'no-preview');
    assert.equal(m.preview().status, 'ready');
    assert.equal(m.confirm(), 'copied');
  });

  test('a change to either record invalidates a preview without overwriting the new record', () => {
    for (const [legacy, current] of [
      ['{"version":1,"theme":"light"}', null], [old, '  {"version":3}\n'],
    ]) {
      const m = migrationDemo(old);
      m.preview();
      m.replaceFixture(legacy, current);
      assert.equal(m.confirm(), 'stale-preview');
      assert.deepEqual(m.snapshot(), { legacy, current });
    }
  });

  test('missing, corrupt, future or unrecognized values are not copied', () => {
    for (const [legacy, expected] of [
      [null, 'unreadable'], ['{', 'unreadable'], ['{"version":3}', 'not-legacy'],
      ['{"version":2}', 'not-legacy'], ['{"version":1,"theme":"violet"}', 'unsupported-value'],
      ['{"version":1,"extra":false}', 'unsupported-field'],
    ]) {
      const m = migrationDemo(legacy);
      assert.equal(m.preview().status, expected);
      assert.equal(m.confirm(), 'no-preview');
      assert.deepEqual(m.snapshot(), { legacy, current: null });
    }
  });

  test('an existing destination is not overwritten even if its text is empty', () => {
    for (const current of ['', '{"version":2,"preferences":{}}']) {
      const m = migrationDemo(old, current);
      assert.equal(m.preview().status, 'destination-occupied');
      assert.equal(m.confirm(), 'no-preview');
      assert.equal(m.snapshot().current, current);
    }
  });

  test('restoring the original bytes does not revive a stale preview', () => {
    for (const [legacy, current] of [['{"version":1,"theme":"light"}', null], [old, '']]) {
      const m = migrationDemo(old);
      m.preview();
      m.replaceFixture(legacy, current);
      m.replaceFixture(old, null);
      assert.equal(m.confirm(), 'stale-preview');
      assert.deepEqual(m.snapshot(), { legacy: old, current: null });
    }
  });

  test('mutating the returned preview is not a change to the pending copy', () => {
    const m = migrationDemo(old);
    const plan = m.preview();
    plan.payload = '{"version":2,"preferences":{"theme":"light"}}';
    assert.equal(m.confirm(), 'copied');
    assert.equal(JSON.parse(m.snapshot().current).preferences.theme, 'dark');
    assert.equal(m.snapshot().legacy, old);
  });
}
