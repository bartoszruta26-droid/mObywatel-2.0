/* SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors */
/* SPDX-License-Identifier: EUPL-1.2 */
'use strict';

// Standalone, generic demo; no application state or real storage is accessed.
// Run the self-check: node --test docs/audits/fixtures/display-preferences-demo.cjs
const KEY = 'neutral-display-preferences-v1';
const DEFAULTS = Object.freeze({theme: 'system', textSize: 'standard', motion: 'system'});
const OPTIONS = Object.freeze({
  theme: ['system', 'light', 'dark'],
  textSize: ['standard', 'large'],
  motion: ['system', 'reduced'],
});

function clean(value) {
  const valid = value !== null && typeof value === 'object' && !Array.isArray(value);
  return Object.fromEntries(Object.keys(DEFAULTS).map(key => {
    const field = valid && Object.hasOwn(value, key) ? value[key] : undefined;
    return [key, OPTIONS[key].includes(field) ? field : DEFAULTS[key]];
  }));
}

function createPreferences(storage) {
  let preferences = clean(null);
  try {
    preferences = clean(JSON.parse(storage?.getItem(KEY) ?? 'null'));
  } catch {
    // Invalid content or unavailable storage must not block opening the demo.
  }
  return {
    snapshot() { return {...preferences}; },
    set(key, value) {
      if (!Object.hasOwn(OPTIONS, key) || !OPTIONS[key].includes(value)) return 'invalid';
      preferences = {...preferences, [key]: value};
      try {
        if (typeof storage?.setItem !== 'function') return 'temporary';
        storage.setItem(KEY, JSON.stringify(preferences));
        return 'saved';
      } catch {
        return 'temporary';
      }
    },
  };
}

module.exports = {createPreferences};

if (require.main === module) {
  const assert = require('node:assert/strict');
  const test = require('node:test');
  const fake = contents => {
    let value = contents;
    const writes = [];
    return {getItem: () => value, setItem(key, next) { writes.push([key, next]); value = next; }, writes};
  };

  test('missing, corrupt and wrong-shape values start with defaults without writes', () => {
    for (const value of [null, '{', '[]', '4', 'null']) {
      const storage = fake(value);
      assert.deepEqual(createPreferences(storage).snapshot(), DEFAULTS);
      assert.deepEqual(storage.writes, []);
    }
  });
  test('a valid setting survives independently of other invalid fields', () => {
    const storage = fake('{"theme":"dark","textSize":5,"motion":"unknown","extra":"unrelated"}');
    assert.deepEqual(createPreferences(storage).snapshot(), {...DEFAULTS, theme:'dark'});
    assert.deepEqual(storage.writes, []);
  });
  test('read and write failures retain usable defaults and allow a temporary change', () => {
    const storage = {getItem() { throw Error('fixture read failure'); }, setItem() { throw Error('fixture write failure'); }};
    const current = createPreferences(storage);
    assert.deepEqual(current.snapshot(), DEFAULTS);
    assert.equal(current.set('motion', 'reduced'), 'temporary');
    assert.equal(current.snapshot().motion, 'reduced');
    assert.equal(createPreferences(storage).snapshot().motion, 'system');
  });
  test('a saved valid change survives a fresh instance; invalid changes never write', () => {
    const storage = fake(null);
    const current = createPreferences(storage);
    assert.equal(current.set('textSize', 'large'), 'saved');
    assert.equal(current.set('textSize', 'huge'), 'invalid');
    assert.equal(current.set('unknown', 'large'), 'invalid');
    assert.equal(createPreferences(storage).snapshot().textSize, 'large');
    assert.equal(storage.writes.length, 1);
    assert.equal(storage.writes[0][0], KEY);
  });
  test('editing a returned snapshot does not edit current preferences', () => {
    const current = createPreferences();
    const previous = current.snapshot();
    previous.theme = 'dark';
    assert.equal(current.snapshot().theme, 'system');
    assert.equal(current.set('theme', 'light'), 'temporary');
    assert.equal(current.snapshot().theme, 'light');
  });
}
