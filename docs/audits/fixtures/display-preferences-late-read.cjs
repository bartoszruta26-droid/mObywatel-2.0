/* SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors */
/* SPDX-License-Identifier: EUPL-1.2 */
'use strict';

// Demonstration of one asynchronous startup read; no app or storage access.
const defaults = {theme:'system',textSize:'standard',motion:'system'};
const allowed = {theme:['system','light','dark'],textSize:['standard','large'],motion:['system','reduced']};
function createAppearance(read) {
  const state = {...defaults};
  const edited = new Set();
  let started;
  return {
    snapshot: () => ({...state}),
    change(key,value) {
      if (!Object.hasOwn(allowed,key) || !allowed[key].includes(value)) return false;
      edited.add(key);
      state[key] = value;
      return true;
    },
    load() {
      started ??= Promise.resolve().then(read).then(saved => {
        if (!saved || typeof saved!=='object' || Array.isArray(saved)) return 'unavailable';
        for (const key of Object.keys(defaults)) {
          if (!edited.has(key) && Object.hasOwn(saved,key) && allowed[key].includes(saved[key])) state[key]=saved[key];
        }
        return 'read';
      }, () => 'unavailable');
      return started;
    },
  };
}
module.exports = {createAppearance};

if (require.main === module) {
  const assert=require('node:assert/strict');
  const {test}=require('node:test');
  test('late read applies only untouched appearance fields and keeps explicit default choice', async()=>{
    let finish, reads=0;
    const model=createAppearance(()=>{reads++;return new Promise(resolve=>{finish=resolve;});});
    const before=model.load();
    assert.equal(model.load(),before);
    await Promise.resolve();
    model.change('theme','system');
    model.change('motion','reduced');
    finish({theme:'dark',textSize:'large',motion:'system'});
    assert.equal(await before,'read');
    assert.equal(reads,1);
    assert.deepEqual(model.snapshot(),{theme:'system',textSize:'large',motion:'reduced'});
  });
  test('a failed startup read preserves a local text preference', async()=>{
    const model=createAppearance(()=>Promise.reject(Error('fixture')));
    const read=model.load();
    model.change('textSize','large');
    assert.equal(await read,'unavailable');
    assert.deepEqual(model.snapshot(),{...defaults,textSize:'large'});
  });
}
