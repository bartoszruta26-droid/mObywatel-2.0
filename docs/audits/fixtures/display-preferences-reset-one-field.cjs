// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
'use strict';

// Standalone appearance demo; no application, local storage or browser access.
const defaults = Object.freeze({ theme: 'system', textSize: 'standard', motion: 'system' });

function resetPreviewField(draft, field) {
  if (!Object.hasOwn(defaults, field) || draft[field] === defaults[field]) return draft;
  return { ...draft, [field]: defaults[field] };
}

function stageAppearance(applied) {
  let draft = applied;
  return {
    preview: () => draft,
    reset: field => { draft = resetPreviewField(draft, field); return draft; },
    cancel: () => { draft = applied; return draft; }
  };
}

if (require.main === module) {
  const assert = require('node:assert/strict');
  const { test } = require('node:test');
  const current = Object.freeze({ theme: 'dark', textSize: 'large', motion: 'reduced', note: 'fikcyjna' });

  test('resetting only text size preserves theme, motion and unrelated values', () => {
    const draft = stageAppearance(current);
    assert.deepEqual(draft.reset('textSize'), { ...current, textSize: 'standard' });
    assert.equal(current.textSize, 'large');
  });

  test('multiple field resets can be canceled together without changing applied settings', () => {
    const draft = stageAppearance(current);
    draft.reset('theme');
    draft.reset('motion');
    assert.deepEqual(draft.preview(), { ...current, theme: 'system', motion: 'system' });
    assert.strictEqual(draft.cancel(), current);
    assert.strictEqual(draft.preview(), current);
  });

  test('resetting the same field again does not create another preview', () => {
    const draft = stageAppearance(current);
    const first = draft.reset('motion');
    assert.strictEqual(draft.reset('motion'), first);
  });

  test('an unknown reset target does not change any field', () => {
    const draft = stageAppearance(current);
    for (const field of ['note', 'unknown', 'constructor']) assert.strictEqual(draft.reset(field), current);
  });
}

module.exports = { stageAppearance };
