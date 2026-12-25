/* SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors */
/* SPDX-License-Identifier: EUPL-1.2 */
'use strict';

// Synthetic display-only observer. No browser, storage or application wiring.
function observeAppearance(preferences, source, present) {
  const selected = {...preferences};
  let disconnected = false, last = null;
  function refresh(system) {
    if (disconnected) return;
    const result = {
      theme: selected.theme === 'dark' || selected.theme === 'light'
        ? selected.theme : system.dark === true ? 'dark' : 'light',
      textSize: selected.textSize === 'large' ? 'large' : 'standard',
      reduceMotion: selected.motion === 'reduced' || system.reduceMotion === true,
    };
    if (last && Object.keys(result).every(key => result[key] === last[key])) return;
    last = result;
    present({...result});
  }
  refresh(source.read());
  const unsubscribe = source.subscribe(refresh);
  return () => {
    if (disconnected) return;
    disconnected = true;
    unsubscribe();
  };
}

module.exports = {observeAppearance};

if (require.main === module) {
  const assert = require('node:assert/strict');
  const test = require('node:test');
  function fixture(preferences) {
    const frames = [];
    let update, detaches = 0;
    const source = {
      read: () => ({dark: false, reduceMotion: false}),
      subscribe(callback) {update=callback; return () => detaches++;},
    };
    const stop = observeAppearance(preferences, source, frame => frames.push(frame));
    return {frames, stop, detaches:()=>detaches, notify:data=>update(data)};
  }
  test('system updates emit only when effective appearance changes', () => {
    const f = fixture({theme:'system', textSize:'large', motion:'system'});
    f.notify({dark:false, reduceMotion:false});
    f.notify({dark:true, reduceMotion:true});
    f.notify({dark:true, reduceMotion:true});
    assert.deepEqual(f.frames, [
      {theme:'light',textSize:'large',reduceMotion:false},
      {theme:'dark',textSize:'large',reduceMotion:true},
    ]);
  });
  test('changes hidden by the explicit theme do not trigger a refresh; motion still can', () => {
    const f = fixture({theme:'light'});
    f.notify({dark:true, reduceMotion:false});
    assert.equal(f.frames.length,1);
    f.notify({dark:true, reduceMotion:true});
    assert.deepEqual(f.frames.at(-1), {theme:'light',textSize:'standard',reduceMotion:true});
    assert.equal(f.frames.length,2);
  });
  test('removing the observer once ignores an already queued notification', () => {
    const f = fixture({theme:'system'});
    f.stop();
    f.stop();
    f.notify({dark:true, reduceMotion:true});
    assert.equal(f.detaches(),1);
    assert.equal(f.frames.length,1);
  });
}
