/* SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors */
/* SPDX-License-Identifier: CC0-1.0 */
'use strict';

// Standalone theme decision for the neutral prototype. The host supplies the
// fictional system state; this fixture does not touch the DOM or storage.
function previewPalette(preference, system) {
  const savedTheme = ['light', 'dark', 'system'].includes(preference?.theme)
    ? preference.theme : 'system';
  const theme = savedTheme === 'system' ? system?.theme : savedTheme;
  const mode = system?.usesManagedPalette === true ? 'managed'
    : theme === 'light' || theme === 'dark' ? theme : 'unresolved';
  return { mode, savedTheme };
}

module.exports = { previewPalette };

// Run: node --test docs/audits/fixtures/display-preferences-system-palette-override.cjs
if (require.main === module) {
  const test = require('node:test');
  const assert = require('node:assert/strict');

  test('a managed palette temporarily wins over an explicit theme without changing the saved choice', () => {
    const saved = Object.freeze({ theme: 'dark', textSize: 'large', motion: 'reduced' });
    assert.deepEqual(previewPalette(saved, { theme: 'light', usesManagedPalette: true }),
      { mode: 'managed', savedTheme: 'dark' });
    assert.deepEqual(previewPalette(saved, { theme: 'light', usesManagedPalette: false }),
      { mode: 'dark', savedTheme: 'dark' });
    assert.deepEqual(saved, { theme: 'dark', textSize: 'large', motion: 'reduced' });
  });

  test('system preference reflects the current, not the former, theme on exit', () => {
    const saved = { theme: 'system' };
    assert.deepEqual(previewPalette(saved, { theme: 'dark', usesManagedPalette: false }),
      { mode: 'dark', savedTheme: 'system' });
    assert.deepEqual(previewPalette(saved, { theme: 'light', usesManagedPalette: true }),
      { mode: 'managed', savedTheme: 'system' });
    assert.deepEqual(previewPalette(saved, { theme: 'light', usesManagedPalette: false }),
      { mode: 'light', savedTheme: 'system' });
  });

  test('an explicit edit during the override determines the resumed theme', () => {
    const before = Object.freeze({ theme: 'dark' });
    const edited = Object.freeze({ theme: 'light' });
    assert.equal(previewPalette(before, { usesManagedPalette: true }).mode, 'managed');
    assert.deepEqual(previewPalette(edited, { usesManagedPalette: true }),
      { mode: 'managed', savedTheme: 'light' });
    assert.deepEqual(previewPalette(edited, { theme: 'dark' }),
      { mode: 'light', savedTheme: 'light' });
  });

  test('unknown system data is not confused with an active policy or fixed theme', () => {
    assert.deepEqual(previewPalette(undefined, {}), { mode: 'unresolved', savedTheme: 'system' });
    assert.deepEqual(previewPalette({ theme: 'custom' }, { usesManagedPalette: 'true' }),
      { mode: 'unresolved', savedTheme: 'system' });
  });
}
