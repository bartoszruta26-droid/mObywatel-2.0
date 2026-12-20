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

// Called only after JSON.parse succeeds. Count decoded keys at the root;
// nested objects, strings and escaped characters cannot supply root keys.
function hasDuplicateRootKey(raw) {
  const keys = new Set();
  let depth = 0;
  for (let i = 0; i < raw.length; i++) {
    const ch = raw[i];
    if (ch === '{' || ch === '[') { depth++; continue; }
    if (ch === '}' || ch === ']') { depth--; continue; }
    if (ch !== '"') continue;
    const start = i++;
    while (raw[i] !== '"') {
      if (raw[i] === '\\') i++;
      i++;
    }
    if (depth !== 1) continue;
    let next = i + 1;
    while (/[ \t\r\n]/.test(raw[next] || '')) next++;
    if (raw[next] !== ':') continue;
    const key = JSON.parse(raw.slice(start, i + 1));
    if (keys.has(key)) return true;
    keys.add(key);
  }
  return false;
}

function propose(raw) {
  if (typeof raw !== 'string') return { status: 'unreadable' };
  let input;
  try { input = JSON.parse(raw); } catch { return { status: 'unreadable' }; }
  if (!input || typeof input !== 'object' || Array.isArray(input) ||
      !Number.isInteger(input.version)) return { status: 'unreadable' };
  if (hasDuplicateRootKey(raw)) return { status: 'duplicate-field' };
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

  test('duplicate root keys are rejected without saving or changing source', () => {
    for (const raw of [
      '{"version":1,"theme":"dark","theme":"light"}',
      '{"version":2,"version":1,"theme":"dark"}',
      '{"version":1,"version":2}',
      '{"version":1,"theme":"dark","th\\u0065me":"light"}',
    ]) {
      const m = migrationDemo(raw);
      assert.equal(m.preview().status, 'duplicate-field');
      assert.equal(m.confirm(), 'no-preview');
      assert.deepEqual(m.snapshot(), { legacy: raw, current: null });
    }
  });

  test('key-looking text in a value and nested keys are not repeated root fields', () => {
    const nested = '{"version":1,"theme":"dark","extra":{"theme":"light"}}';
    assert.equal(migrationDemo(nested).preview().status, 'unsupported-field');
    const literal = JSON.stringify({version: 1, theme: 'prefix "theme": suffix'});
    assert.equal(migrationDemo(literal).preview().status, 'unsupported-value');
  });

  test('an existing destination is not overwritten even if its text is empty', () => {
    for (const current of ['', '{"version":2,"preferences":{}}']) {
      const m = migrationDemo(old, current);
      assert.equal(m.preview().status, 'destination-occupied');
      assert.equal(m.confirm(), 'no-preview');
      assert.equal(m.snapshot().current, current);
    }
  });
}
