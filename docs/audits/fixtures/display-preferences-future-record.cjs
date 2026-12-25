/* SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors */
/* SPDX-License-Identifier: EUPL-1.2 */
'use strict';

// Standalone, fictional preference store. No browser or application access.
const DEFAULTS = Object.freeze({theme: 'system', textSize: 'standard', motion: 'system'});
const OPTIONS = Object.freeze({
  theme: ['system', 'light', 'dark'],
  textSize: ['standard', 'large'],
  motion: ['system', 'reduced'],
});
const KEY = 'fictional-display-preferences';
const object = value => value !== null && typeof value === 'object' && !Array.isArray(value);
const clean = record => Object.fromEntries(Object.keys(DEFAULTS).map(key => [
  key, object(record) && Object.hasOwn(record, key) && OPTIONS[key].includes(record[key])
    ? record[key] : DEFAULTS[key],
]));

function openAppearance(storage) {
  let gate = 'writable';
  let preferences = {...DEFAULTS};
  try {
    const raw = storage.getItem(KEY);
    if (raw != null) {
      const envelope = JSON.parse(raw);
      if (object(envelope) && envelope.version === 2 && object(envelope.preferences)) {
        preferences = clean(envelope.preferences);
      } else {
        gate = object(envelope) && Number.isInteger(envelope.version) && envelope.version > 2
          ? 'future-version' : 'unreadable-format';
      }
    }
  } catch {
    gate = 'unreadable-store';
  }
  return {
    snapshot: () => ({...preferences}),
    change(key, value) {
      if (!Object.hasOwn(OPTIONS, key) || !OPTIONS[key].includes(value)) return 'invalid';
      preferences = {...preferences, [key]: value};
      if (gate !== 'writable') return gate;
      try {
        storage.setItem(KEY, JSON.stringify({version: 2, preferences}));
        return 'saved';
      } catch {
        return 'temporary';
      }
    },
  };
}

module.exports = {openAppearance};

if (require.main === module) {
  const assert = require('node:assert/strict');
  const {test} = require('node:test');

  function memory(initial) {
    let raw = initial;
    return {
      getItem: () => raw, writes: [],
      setItem(key, value) { this.writes.push(key); raw = value; },
    };
  }

  test('an older reader allows local edits without overwriting a future record', () => {
    const exact = '{ "version": 4, "appearance": { "theme": "plum", "zoom": 1.5 } }\n';
    const storage = memory(exact);
    const view = openAppearance(storage);
    assert.deepEqual(view.snapshot(), DEFAULTS);
    assert.equal(view.change('theme', 'dark'), 'future-version');
    assert.equal(view.change('motion', 'reduced'), 'future-version');
    assert.deepEqual(view.snapshot(), {...DEFAULTS, theme: 'dark', motion: 'reduced'});
    assert.deepEqual(storage.writes, []);
    assert.equal(storage.getItem(KEY), exact);
    assert.deepEqual(openAppearance(storage).snapshot(), DEFAULTS);
  });

  test('a known writable store can still persist the supported envelope', () => {
    const storage = memory('{"version":2,"preferences":{"theme":"dark"}}');
    const view = openAppearance(storage);
    assert.equal(view.change('textSize', 'large'), 'saved');
    assert.deepEqual(openAppearance(storage).snapshot(), {...DEFAULTS, theme: 'dark', textSize: 'large'});
    assert.deepEqual(storage.writes, [KEY]);
  });

  test('an inaccessible read does not justify replacing an unknown saved value', () => {
    let writeCount = 0;
    const view = openAppearance({
      getItem() { throw Error('fictional read failure'); },
      setItem() { writeCount++; },
    });
    assert.equal(view.change('textSize', 'large'), 'unreadable-store');
    assert.equal(view.snapshot().textSize, 'large');
    assert.equal(writeCount, 0);
  });
}
