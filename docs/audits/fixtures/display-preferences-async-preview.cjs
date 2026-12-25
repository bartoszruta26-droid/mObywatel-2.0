/* SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors */
/* SPDX-License-Identifier: CC0-1.0 */
'use strict';

// Standalone, read-only demonstration with an in-memory adapter.
// Local edits apply to the preview only; this demonstrator has no save path.
function createThemePreview(read) {
  let current = null;
  let state = { theme: 'system', origin: 'default' };
  const supported = value => value === 'light' || value === 'dark' || value === 'system';
  return {
    snapshot() { return { ...state }; },
    select(theme) {
      if (!supported(theme)) return false;
      current = null;
      state = { theme, origin: 'local-preview' };
      return true;
    },
    async refresh() {
      const ticket = Symbol('theme-read');
      current = ticket;
      let theme;
      try { theme = await read(); }
      catch { return current === ticket ? 'unavailable' : 'superseded'; }
      if (current !== ticket) return 'superseded';
      if (theme === null) return 'missing';
      if (!supported(theme)) return 'unsupported';
      state = { theme, origin: 'read-preview' };
      return 'observed';
    }
  };
}

module.exports = { createThemePreview };

if (require.main === module) {
  const assert = require('node:assert/strict');
  const { test } = require('node:test');
  function fixture() {
    const pending = [];
    const preview = createThemePreview(() => new Promise((resolve, reject) =>
      pending.push({ resolve, reject })));
    return { preview, pending };
  }

  test('a late successful read cannot overwrite a newer completed read', async () => {
    const { preview, pending } = fixture();
    const older = preview.refresh();
    const latest = preview.refresh();
    pending[1].resolve('dark');
    assert.equal(await latest, 'observed');
    pending[0].resolve('light');
    assert.equal(await older, 'superseded');
    assert.deepEqual(preview.snapshot(), { theme: 'dark', origin: 'read-preview' });
  });

  test('a superseded failure leaves a newer local choice visible', async () => {
    const { preview, pending } = fixture();
    const older = preview.refresh();
    assert.equal(preview.select('dark'), true);
    pending[0].reject(Error('synthetic read failure'));
    assert.equal(await older, 'superseded');
    assert.deepEqual(preview.snapshot(), { theme: 'dark', origin: 'local-preview' });
  });

  test('a late successful read cannot overwrite a newer local choice', async () => {
    const { preview, pending } = fixture();
    const older = preview.refresh();
    preview.select('dark');
    pending[0].resolve('light');
    assert.equal(await older, 'superseded');
    assert.deepEqual(preview.snapshot(), { theme: 'dark', origin: 'local-preview' });
  });

  test('missing or unavailable storage leaves the preview intact', async () => {
    const { preview, pending } = fixture();
    preview.select('dark');
    const missing = preview.refresh();
    pending[0].resolve(null);
    assert.equal(await missing, 'missing');
    const unavailable = preview.refresh();
    pending[1].reject(Error('synthetic read failure'));
    assert.equal(await unavailable, 'unavailable');
    const copy = preview.snapshot();
    copy.theme = 'light';
    assert.deepEqual(preview.snapshot(), { theme: 'dark', origin: 'local-preview' });
  });
}
