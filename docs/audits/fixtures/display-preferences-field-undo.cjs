// SPDX-License-Identifier: CC0-1.0
// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
'use strict';

const options = Object.freeze({
  theme: ['system', 'light', 'dark'],
  textSize: ['standard', 'large'],
  motion: ['system', 'reduced'],
});
const defaults = Object.freeze({theme:'system', textSize:'standard', motion:'system'});

function appearanceDraft(initial = {}) {
  const fields = Object.keys(options);
  const valid = (field, value) => Object.hasOwn(options, field) && options[field].includes(value);
  const saved = Object.fromEntries(fields.map(field => [
    field, valid(field, initial[field]) ? initial[field] : defaults[field],
  ]));
  const draft = {...saved};
  function change(field, value) {
    if (!valid(field, value) || draft[field] === value) return false;
    draft[field] = value;
    return true;
  }
  return {
    change,
    undo(field) {
      if (!Object.hasOwn(options, field)) return false;
      return change(field, saved[field]);
    },
    preview: () => ({...draft}),
    changes: () => Object.fromEntries(fields.filter(field => draft[field] !== saved[field])
      .map(field => [field, draft[field]])),
  };
}

module.exports = {appearanceDraft};

if (require.main === module) {
  const assert = require('node:assert/strict');
  const test = require('node:test');

  test('undo restores the saved theme, not the factory choice or other edits', () => {
    const saved = Object.freeze({theme:'dark', textSize:'standard', motion:'system'});
    const view = appearanceDraft(saved);
    assert.equal(view.change('theme','light'), true);
    assert.equal(view.change('textSize','large'), true);
    assert.equal(view.change('motion','reduced'), true);
    assert.equal(view.undo('theme'), true);
    assert.deepEqual(view.preview(), {theme:'dark', textSize:'large', motion:'reduced'});
    assert.deepEqual(view.changes(), {textSize:'large', motion:'reduced'});
    assert.deepEqual(saved, {theme:'dark', textSize:'standard', motion:'system'});
  });

  test('undo is a no-op for an unchanged or unknown field', () => {
    const view = appearanceDraft();
    assert.equal(view.undo('theme'), false);
    assert.equal(view.undo('unsupported'), false);
    assert.deepEqual(view.changes(), {});
  });

  test('undoing all edits clears the changes without mutating returned copies', () => {
    const view = appearanceDraft({textSize:'large'});
    view.change('textSize','standard');
    view.change('motion','reduced');
    const captured = view.preview();
    assert.equal(view.undo('textSize'), true);
    assert.equal(view.undo('motion'), true);
    assert.deepEqual(view.changes(), {});
    assert.deepEqual(captured,{theme:'system',textSize:'standard',motion:'reduced'});
    captured.theme = 'dark';
    assert.deepEqual(view.preview(),{theme:'system',textSize:'large',motion:'system'});
  });
}
