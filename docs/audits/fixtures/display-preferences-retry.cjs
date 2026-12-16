/* SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors */
/* SPDX-License-Identifier: EUPL-1.2 */
'use strict';

// Standalone appearance fixture; injected writer never touches real storage.
function createRetryModel(write) {
  let current = {theme:'system', textSize:'standard', motion:'system'};
  let pending = false;
  const options = {theme:['system','light','dark'], textSize:['standard','large'], motion:['system','reduced']};
  return {
    snapshot() { return {appearance:{...current}, pending}; },
    change(key,value) {
      if (!Object.hasOwn(options,key) || !options[key].includes(value) || current[key] === value) return false;
      current = {...current,[key]:value};
      pending = true;
      return true;
    },
    save() {
      if (!pending) return 'unchanged';
      try { write({...current}); } catch { return 'temporary'; }
      pending = false;
      return 'saved';
    },
  };
}
module.exports = {createRetryModel};

if (require.main === module) {
  const assert = require('node:assert/strict');
  const {test} = require('node:test');
  test('explicit retry writes the latest appearance, not the failed snapshot', () => {
    const attempts = [];
    const model = createRetryModel(value => {attempts.push(value); if (attempts.length===1) throw Error('fixture');});
    model.change('theme','dark');
    assert.equal(model.save(),'temporary');
    model.change('theme','light');
    model.change('textSize','large');
    assert.equal(model.save(),'saved');
    assert.deepEqual(attempts,[{theme:'dark',textSize:'standard',motion:'system'},
      {theme:'light',textSize:'large',motion:'system'}]);
    assert.equal(model.snapshot().pending,false);
    assert.equal(model.save(),'unchanged');
    assert.equal(attempts.length,2);
  });
  test('two failed attempts leave the current ordinary preference pending', () => {
    const model = createRetryModel(() => {throw Error('fixture');});
    assert.equal(model.change('motion','reduced'), true);
    assert.equal(model.save(),'temporary');
    assert.equal(model.save(),'temporary');
    assert.deepEqual(model.snapshot(),{appearance:{theme:'system',textSize:'standard',motion:'reduced'},pending:true});
  });
}
