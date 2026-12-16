// SPDX-License-Identifier: CC0-1.0
// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
'use strict';

const OPTIONS = Object.freeze({
  theme: ['system', 'light', 'dark'],
  textSize: ['standard', 'large'],
  motion: ['system', 'reduced'],
});
const DEFAULTS = Object.freeze({theme:'system', textSize:'standard', motion:'system'});

// Standalone proposal. No storage, events, DOM, or application integration.
function reconcileAppearance(base, draft, saved) {
  const fields = Object.keys(OPTIONS);
  if (![base, draft, saved].every(record => record && fields.every(
    field => Object.hasOwn(record, field) && OPTIONS[field].includes(record[field])
  ))) throw new TypeError('Invalid appearance snapshot');
  const preview = {};
  const conflicts = [];
  for (const field of fields) {
    const localChanged = draft[field] !== base[field];
    const savedChanged = saved[field] !== base[field];
    preview[field] = localChanged ? draft[field] : saved[field];
    if (localChanged && savedChanged && draft[field] !== saved[field]) conflicts.push(field);
  }
  // Cancel always restores the newest saved snapshot, never the obsolete base.
  const cancel = Object.fromEntries(fields.map(field => [field, saved[field]]));
  return {preview, conflicts, cancel};
}

module.exports = {reconcileAppearance};

if (require.main === module) {
  const assert = require('node:assert/strict');
  const test = require('node:test');
  test('a new saved theme does not replace a local text-size draft', () => {
    const saved = Object.freeze({...DEFAULTS, theme:'dark'});
    const draft = Object.freeze({...DEFAULTS, textSize:'large'});
    const out = reconcileAppearance(DEFAULTS, draft, saved);
    assert.deepEqual(out, {preview:{theme:'dark',textSize:'large',motion:'system'}, conflicts:[], cancel:saved});
    out.cancel.theme = 'light';
    assert.equal(saved.theme, 'dark');
  });
  test('opposite changes to the same field keep the draft and flag only that field', () => {
    const draft = {...DEFAULTS,theme:'light',motion:'reduced'};
    const saved = {...DEFAULTS,theme:'dark',textSize:'large',motion:'reduced'};
    const out = reconcileAppearance(DEFAULTS,draft,saved);
    assert.deepEqual(out.preview,{theme:'light',textSize:'large',motion:'reduced'});
    assert.deepEqual(out.conflicts,['theme']);
    assert.deepEqual(out.cancel,saved);
  });
  test('the same change on both sides is not a conflict or a pending difference', () => {
    const choice = {...DEFAULTS,motion:'reduced'};
    const out = reconcileAppearance(DEFAULTS,choice,choice);
    assert.deepEqual(out.preview,out.cancel);
    assert.deepEqual(out.conflicts,[]);
  });
  test('invalid input does not apply part of a saved snapshot', () => {
    assert.throws(() => reconcileAppearance(DEFAULTS,DEFAULTS,{...DEFAULTS, textSize:'tiny'}),TypeError);
    assert.deepEqual(DEFAULTS,{theme:'system',textSize:'standard',motion:'system'});
  });
}
