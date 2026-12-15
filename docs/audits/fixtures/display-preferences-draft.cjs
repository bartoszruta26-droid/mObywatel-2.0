/* SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors */
/* SPDX-License-Identifier: EUPL-1.2 */
'use strict';

// Standalone draft-state demo; no app integration, DOM or persistent storage.
const defaults = Object.freeze({theme:'system', textSize:'standard', motion:'system'});
const allowed = {
  theme:['system','light','dark'],
  textSize:['standard','large'],
  motion:['system','reduced'],
};

function createDraft(initial = {}) {
  let applied = {...defaults};
  for (const key of Object.keys(allowed)) {
    if (Object.hasOwn(initial,key) && allowed[key].includes(initial[key])) applied[key] = initial[key];
  }
  let draft = {...applied};
  return {
    snapshot() { return {applied:{...applied}, preview:{...draft}}; },
    change(key,value) {
      if (!Object.hasOwn(allowed,key) || !allowed[key].includes(value)) return false;
      draft[key] = value;
      return true;
    },
    resetPreview() { draft = {...defaults}; },
    cancel() { draft = {...applied}; },
    apply() { applied = {...draft}; },
  };
}
module.exports = {createDraft};

if (require.main === module) {
  const assert = require('node:assert/strict');
  const {test} = require('node:test');

  test('reset preview can be cancelled without changing applied settings',()=>{
    const initial = {theme:'dark',textSize:'large',motion:'reduced'};
    const model = createDraft(initial);
    model.resetPreview();
    assert.deepEqual(model.snapshot(),{applied:initial,preview:defaults});
    model.cancel();
    assert.deepEqual(model.snapshot(),{applied:initial,preview:initial});
  });

  test('applying changes resets the point that cancel restores',()=>{
    const model = createDraft();
    assert.equal(model.change('motion','reduced'),true);
    model.apply();
    model.change('theme','dark');
    model.cancel();
    assert.deepEqual(model.snapshot(),{
      applied:{...defaults,motion:'reduced'},preview:{...defaults,motion:'reduced'},
    });
  });

  test('invalid values and an edited copy do not affect either state',()=>{
    const model = createDraft({theme:'unknown'});
    assert.equal(model.change('textSize','tiny'),false);
    assert.equal(model.change('unrelated','dark'),false);
    const snapshot = model.snapshot();
    snapshot.applied.theme = 'dark';snapshot.preview.motion = 'reduced';
    assert.deepEqual(model.snapshot(),{applied:defaults,preview:defaults});
  });
}
