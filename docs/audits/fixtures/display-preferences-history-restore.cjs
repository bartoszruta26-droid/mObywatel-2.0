/* SPDX-License-Identifier: CC0-1.0 */
/* SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors */
'use strict';

// Standalone model for a restored browser history entry.
// The read adapter and page events below are synthetic. Nothing is saved.
const themes = new Set(['system', 'light', 'dark']);
const sizes = new Set([100, 125, 150, 175, 200]);

function recognized(value) {
  return value !== null && typeof value === 'object' &&
    themes.has(value.theme) && sizes.has(value.textPercent);
}

function createRestoredAppearance(read, initial) {
  if (!recognized(initial)) throw new TypeError('Expected synthetic appearance');
  let applied = { theme: initial.theme, textPercent: initial.textPercent };
  let draftSize;
  let generation = 0;
  let status = 'initial';

  return {
    previewSize(value) {
      if (!sizes.has(value)) return false;
      draftSize = value;
      return true;
    },
    discardPreview() { draftSize = undefined; },
    async onPageShow(event) {
      // Only a restored page may have missed changes while it was suspended.
      if (event?.persisted !== true) return;
      const ticket = ++generation;
      let saved;
      try { saved = await read(); }
      catch { saved = null; }
      if (ticket !== generation) return;
      if (!recognized(saved)) {
        status = 'read-unavailable';
        return;
      }
      applied = { theme: saved.theme, textPercent: saved.textPercent };
      status = 'read-confirmed';
    },
    view() {
      return { applied: { ...applied }, previewSize: draftSize ?? applied.textPercent,
        hasDraft: draftSize !== undefined, status };
    },
  };
}

module.exports = { createRestoredAppearance };

if (require.main === module) {
  const assert = require('node:assert/strict');
  const test = require('node:test');
  const initial = {theme: 'system', textPercent: 100};

  test('ordinary page display avoids re-reading; cached history restoration reads again', async () => {
    let calls = 0;
    const appearance = createRestoredAppearance(async () => {
      calls++;
      return {theme: 'dark', textPercent: 125};
    }, initial);
    await appearance.onPageShow({persisted: false});
    assert.equal(calls, 0);
    assert.deepEqual(appearance.view().applied, initial);
    await appearance.onPageShow({persisted: true});
    assert.equal(calls, 1);
    assert.deepEqual(appearance.view(), {
      applied: {theme: 'dark', textPercent: 125}, previewSize: 125,
      hasDraft: false, status: 'read-confirmed',
    });
  });

  test('a size draft edited during a restore stays local until discarded', async () => {
    let complete;
    const appearance = createRestoredAppearance(() => new Promise(resolve => {
      complete = resolve;
    }), initial);
    const reading = appearance.onPageShow({persisted: true});
    appearance.previewSize(175);
    complete({theme: 'dark', textPercent: 125});
    await reading;
    assert.deepEqual(appearance.view(), {
      applied: {theme: 'dark', textPercent: 125}, previewSize: 175,
      hasDraft: true, status: 'read-confirmed',
    });
    appearance.discardPreview();
    assert.equal(appearance.view().previewSize, 125);
  });

  test('failed or unrecognized re-read does not replace applied values or draft', async () => {
    let count = 0;
    const appearance = createRestoredAppearance(async () => {
      if (++count === 1) throw Error('fictional read failure');
      return {theme: 'dark', textPercent: null};
    }, initial);
    appearance.previewSize(150);
    for (let i = 0; i < 2; i++) {
      await appearance.onPageShow({persisted: true});
      assert.deepEqual(appearance.view(), {
        applied: initial, previewSize: 150, hasDraft: true, status: 'read-unavailable',
      });
    }
  });

  test('a late read from an older restoration cannot replace the latest observed state', async () => {
    const complete = [];
    const appearance = createRestoredAppearance(() => new Promise(resolve => complete.push(resolve)), initial);
    const previous = appearance.onPageShow({persisted: true});
    const current = appearance.onPageShow({persisted: true});
    complete[1]({theme: 'dark', textPercent: 150});
    await current;
    complete[0]({theme: 'light', textPercent: 175});
    await previous;
    assert.deepEqual(appearance.view().applied, {theme: 'dark', textPercent: 150});
  });
}
