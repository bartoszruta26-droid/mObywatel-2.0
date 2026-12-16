/* SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors */
/* SPDX-License-Identifier: EUPL-1.2 */
'use strict';

// Standalone display sample; no application state, network or disk storage.
const defaults = Object.freeze({theme:'system', textSize:'standard', motion:'system'});
const options = Object.freeze({
  theme:['system','light','dark'],
  textSize:['standard','large'],
  motion:['system','reduced'],
});

function previewPresets(onRender = () => {}) {
  let settings = defaults;
  return {
    current() { return settings; },
    apply(preset) {
      if (!preset || typeof preset !== 'object' || Array.isArray(preset)) return 'invalid';
      const entries = Object.entries(preset);
      if (entries.some(([key,value]) => !Object.hasOwn(options,key) || !options[key].includes(value)))
        return 'invalid';
      if (entries.every(([key,value]) => settings[key] === value)) return 'unchanged';
      const updated = Object.freeze({...settings, ...Object.fromEntries(entries)});
      settings = updated;
      onRender(updated);
      return 'applied';
    },
  };
}

module.exports = {previewPresets};

if (require.main === module) {
  const test = require('node:test');
  const assert = require('node:assert/strict');

  test('three appearance choices arrive together in a single render', () => {
    const seen = [];
    const preview = previewPresets(next => seen.push(next));
    const selection = {theme:'dark', textSize:'large', motion:'reduced'};
    assert.equal(preview.apply(selection), 'applied');
    assert.deepEqual(seen, [selection]);
    assert.equal(preview.current(), seen[0]);
    assert.throws(() => { seen[0].theme = 'light'; }, TypeError);
    selection.motion = 'system';
    assert.equal(preview.current().motion, 'reduced');
  });

  test('an unsupported choice prevents even the valid choices from being applied', () => {
    const seen = [];
    const preview = previewPresets(next => seen.push(next));
    const before = preview.current();
    assert.equal(preview.apply({theme:'dark', textSize:'unsupported'}), 'invalid');
    assert.equal(preview.current(), before);
    assert.deepEqual(seen, []);
  });

  test('a partial preset preserves the other values and repeating it does not repaint', () => {
    const seen = [];
    const preview = previewPresets(next => seen.push(next));
    assert.equal(preview.apply({textSize:'large'}), 'applied');
    assert.equal(preview.apply({textSize:'large'}), 'unchanged');
    assert.deepEqual(seen, [{theme:'system', textSize:'large', motion:'system'}]);
  });
}
