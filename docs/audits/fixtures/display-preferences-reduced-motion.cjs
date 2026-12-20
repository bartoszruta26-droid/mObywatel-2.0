// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
'use strict';

// Standalone policy for optional visual transitions in a neutral demo.
// Unknown system state is not permission to move. No browser or storage access.
function motionPreview(preference, system) {
  const savedMotion = preference?.motion === 'reduced' ? 'reduced' : 'system';
  const systemPreference = system?.reduceMotion;
  return {
    savedMotion,
    optionalTransitions: savedMotion === 'system' && systemPreference === false,
  };
}

module.exports = { motionPreview };

if (require.main === module) {
  const { test } = require('node:test');
  const assert = require('node:assert/strict');

  test('system mode follows current state without overwriting the saved choice', () => {
    const saved = Object.freeze({ theme: 'dark', motion: 'system', textSize: 'large' });
    assert.deepEqual([false, true, false].map(reduceMotion => motionPreview(saved, { reduceMotion })), [
      { savedMotion: 'system', optionalTransitions: true },
      { savedMotion: 'system', optionalTransitions: false },
      { savedMotion: 'system', optionalTransitions: true },
    ]);
    assert.deepEqual(saved, { theme: 'dark', motion: 'system', textSize: 'large' });
  });

  test('explicit reduced motion wins when the system stops requesting it', () => {
    const saved = Object.freeze({ motion: 'reduced' });
    for (const reduceMotion of [true, false, undefined]) {
      assert.deepEqual(motionPreview(saved, { reduceMotion }),
        { savedMotion: 'reduced', optionalTransitions: false });
    }
  });

  test('unknown or wrongly typed system values keep optional transitions off', () => {
    for (const system of [undefined, {}, { reduceMotion: null }, { reduceMotion: 0 }, { reduceMotion: 'false' }]) {
      assert.deepEqual(motionPreview({ motion: 'system' }, system),
        { savedMotion: 'system', optionalTransitions: false });
    }
  });

  test('missing or unsupported saved values fall back to the system preference', () => {
    for (const saved of [undefined, {}, { motion: 'full' }, { motion: false }]) {
      assert.deepEqual(motionPreview(saved, { reduceMotion: true }),
        { savedMotion: 'system', optionalTransitions: false });
      assert.deepEqual(motionPreview(saved, { reduceMotion: false }),
        { savedMotion: 'system', optionalTransitions: true });
    }
  });
}
