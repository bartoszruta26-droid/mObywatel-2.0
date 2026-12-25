/* SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors */
/* SPDX-License-Identifier: EUPL-1.2 */
'use strict';

// Generic two-view model, using a caller-supplied in-memory source only.
// No storage, browser, Android or actual message events.
function attachAppearanceView(source, preference, render) {
  let theme = preference, closed = false;
  const apply = snapshot => {
    if (!closed) render(theme === 'system' ? (snapshot.dark ? 'dark' : 'light') : theme,
      snapshot.reduceMotion === true);
  };
  // Keep the unsubscribe handle per view, not one shared handle for all.
  const release = source.listen(apply);
  apply(source.read());
  return {
    theme(value) {
      if (closed || !['light','dark','system'].includes(value)) return;
      theme=value;
      apply(source.read());
    },
    close() {
      if (closed) return;
      closed=true;
      release();
    },
  };
}

module.exports = {attachAppearanceView};

if (require.main === module) {
  const test = require('node:test');
  const assert = require('node:assert/strict');
  function fixture() {
    const listeners = new Set();
    let snapshot = {dark:false,reduceMotion:false};
    return {
      read:()=>snapshot,
      listen(callback) {
        listeners.add(callback);
        return ()=>listeners.delete(callback);
      },
      emit(value) {snapshot=value; for(const listener of [...listeners]) listener(value);},
      count:()=>listeners.size,
    };
  }
  test('two independent views can follow different policies on the same source',()=>{
    const source=fixture(), a=[], b=[];
    const first=attachAppearanceView(source,'system',(...frame)=>a.push(frame));
    const second=attachAppearanceView(source,'light',(...frame)=>b.push(frame));
    source.emit({dark:true,reduceMotion:true});
    assert.deepEqual(a.at(-1),['dark',true]);
    assert.deepEqual(b.at(-1),['light',true]);
    first.theme('light');
    second.theme('system');
    assert.deepEqual(a.at(-1),['light',true]);
    assert.deepEqual(b.at(-1),['dark',true]);
    assert.equal(source.count(),2);
  });
  test('closing one view never removes the other subscription',()=>{
    const source=fixture(), a=[], b=[];
    const first=attachAppearanceView(source,'system',(...frame)=>a.push(frame));
    const second=attachAppearanceView(source,'system',(...frame)=>b.push(frame));
    first.close();
    first.close();
    source.emit({dark:true,reduceMotion:false});
    assert.deepEqual(a,[['light',false]]);
    assert.deepEqual(b,[['light',false],['dark',false]]);
    assert.equal(source.count(),1);
    second.close();
    assert.equal(source.count(),0);
  });
}
