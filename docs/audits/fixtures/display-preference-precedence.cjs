/* SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors */
/* SPDX-License-Identifier: EUPL-1.2 */
'use strict';

// Generic display-only example: no storage, DOM or application integration.
// The caller can apply this pure resolver again when the system defaults change.
function resolveAppearance(preferences, system) {
  const explicitTheme = preferences.theme === 'light' || preferences.theme === 'dark';
  return {
    theme: explicitTheme ? preferences.theme : system.dark === true ? 'dark' : 'light',
    textSize: preferences.textSize === 'large' ? 'large' : 'standard',
    reduceMotion: preferences.motion === 'reduced' || system.reduceMotion === true,
  };
}

module.exports = { resolveAppearance };

if (require.main === module) {
  const assert = require('node:assert/strict');
  const { test } = require('node:test');

  const light = Object.freeze({ dark: false, reduceMotion: false });
  const darkReduced = Object.freeze({ dark: true, reduceMotion: true });

  test('system choices follow a new snapshot, without modifying preferences', () => {
    const preferences = Object.freeze({ theme: 'system', textSize: 'large', motion: 'system' });
    assert.deepEqual(resolveAppearance(preferences, light),
      { theme: 'light', textSize: 'large', reduceMotion: false });
    assert.deepEqual(resolveAppearance(preferences, darkReduced),
      { theme: 'dark', textSize: 'large', reduceMotion: true });
    assert.deepEqual(resolveAppearance(preferences, light),
      { theme: 'light', textSize: 'large', reduceMotion: false });
  });

  test('explicit theme wins, while reduced motion cannot be undone by the system', () => {
    for (const theme of ['light', 'dark']) {
      const preferences = Object.freeze({ theme, textSize: 'standard', motion: 'reduced' });
      for (const system of [light, darkReduced]) {
        assert.deepEqual(resolveAppearance(preferences, system),
          { theme, textSize: 'standard', reduceMotion: true });
      }
    }
  });

  test('missing or unknown values preserve readable defaults', () => {
    assert.deepEqual(resolveAppearance({}, {}),
      { theme: 'light', textSize: 'standard', reduceMotion: false });
    assert.deepEqual(resolveAppearance({theme:'unknown', textSize:'invalid', motion:'unknown'}, darkReduced),
      { theme: 'dark', textSize: 'standard', reduceMotion: true });
  });
}
