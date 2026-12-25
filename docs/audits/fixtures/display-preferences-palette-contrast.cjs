/* SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors */
/* SPDX-License-Identifier: CC0-1.0 */
'use strict';

// Standalone, fictional theme preview. No browser, application or saved data.
// Checks normal-text pairs only, not overall accessibility conformance.
// https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum
const palettes = Object.freeze({
  light: Object.freeze({ background: '#FFFFFF', text: '#1F2937', secondaryText: '#4B5563' }),
  dark: Object.freeze({ background: '#111827', text: '#F9FAFB', secondaryText: '#CBD5E1' }),
});

function luminance(color) {
  if (typeof color !== 'string' || color.length !== 7 || !/^#[0-9a-f]{6}$/i.test(color)) {
    throw new TypeError('Expected an opaque #RRGGBB color');
  }
  const channels = [1, 3, 5].map(i => {
    const value = Number.parseInt(color.slice(i, i + 2), 16) / 255;
    return value <= 0.04045 ? value / 12.92 : ((value + 0.055) / 1.055) ** 2.4;
  });
  return 0.2126 * channels[0] + 0.7152 * channels[1] + 0.0722 * channels[2];
}

function contrastRatio(foreground, background) {
  const a = luminance(foreground), b = luminance(background);
  return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
}

function checkTextPair(foreground, background) {
  const ratio = contrastRatio(foreground, background);
  return { ratio, passes: ratio >= 4.5 };
}

function checkPreview(theme, systemTheme) {
  const effective = theme === 'system' ? systemTheme : theme;
  if (effective !== 'light' && effective !== 'dark') return { status: 'unresolved' };
  const { background, text, secondaryText } = palettes[effective];
  return { status: 'ready', theme: effective, text: checkTextPair(text, background),
    secondaryText: checkTextPair(secondaryText, background) };
}

module.exports = { checkPreview, checkTextPair, contrastRatio };

// Run: node --test docs/audits/fixtures/display-preferences-palette-contrast.cjs
if (require.main === module) {
  const test = require('node:test');
  const assert = require('node:assert/strict');

  test('black and white reach 21:1 in either order; identical colors give 1:1', () => {
    assert.equal(contrastRatio('#000000', '#FFFFFF'), 21);
    assert.equal(contrastRatio('#FFFFFF', '#000000'), 21);
    assert.equal(contrastRatio('#123abc', '#123ABC'), 1);
  });

  test('normal-text threshold is not rounded before comparison', () => {
    const below = checkTextPair('#777777', '#FFFFFF');
    assert.equal(below.ratio.toFixed(1), '4.5');
    assert.equal(below.passes, false);
    assert.equal(checkTextPair('#767676', '#FFFFFF').passes, true);
  });

  test('opaque six-digit colors only', () => {
    for (const bad of ['#FFFFFF\n', '#fff', '#FFFFFF80', '#gggggg', 'transparent', null]) {
      assert.throws(() => contrastRatio(bad, '#FFFFFF'), TypeError);
    }
  });

  for (const mode of ['light', 'dark']) {
    test(`both normal-text roles pass in the explicit and system ${mode} palettes`, () => {
      const explicit = checkPreview(mode, mode === 'light' ? 'dark' : 'light');
      assert.equal(explicit.theme, mode);
      assert.equal(explicit.text.passes, true);
      assert.equal(explicit.secondaryText.passes, true);
      assert.deepEqual(checkPreview('system', mode), explicit);
    });
  }

  test('unknown system or explicit setting is not reported as passing', () => {
    assert.deepEqual(checkPreview('system', undefined), { status: 'unresolved' });
    assert.deepEqual(checkPreview('custom', 'dark'), { status: 'unresolved' });
  });
}
