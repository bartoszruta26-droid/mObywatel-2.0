// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
'use strict';

// Standalone preference-preview keyboard policy. No DOM or storage access.
function shouldClosePreview({ active, ownsTarget, event }) {
  return active === true && ownsTarget === true && event.key === 'Escape' &&
    !event.defaultPrevented && !event.isComposing && !event.repeat &&
    !event.altKey && !event.ctrlKey && !event.metaKey && !event.shiftKey;
}
function handlePreviewKey(state, { closePreview }) {
  if (!shouldClosePreview(state)) return false;
  state.event.preventDefault();
  closePreview();
  return true;
}
module.exports = { handlePreviewKey };

if (require.main === module) {
  const assert = require('node:assert/strict');
  const { test } = require('node:test');
  function fixture({ behavior={}, active=true, ownsTarget=true } = {}) {
    const committed = { textSize: 16 };
    const draft = { textSize: 20 };
    const actions = [];
    const event = { key: 'Escape', preventDefault() { actions.push('prevent default'); }, ...behavior };
    const state = { preview: 24 };
    const handled = handlePreviewKey({active, ownsTarget, event}, {
      closePreview() { actions.push('close'); state.preview = null; },
    });
    return { committed, draft, actions, state, handled };
  }
  test('plain Escape ends only the current preview, leaving the unsaved size', () => {
    const got = fixture();
    assert.equal(got.handled, true);
    assert.deepEqual(got.actions, ['prevent default', 'close']);
    assert.equal(got.state.preview, null);
    assert.deepEqual(got.draft, {textSize: 20});
    assert.deepEqual(got.committed, {textSize: 16});
  });
  const ignored = [
    ['composition', {behavior:{isComposing:true}}],
    ['already handled', {behavior:{defaultPrevented:true}}],
    ['held Escape', {behavior:{repeat:true}}],
    ['another control', {ownsTarget:false}],
    ['closed preview', {active:false}],
    ['Enter', {behavior:{key:'Enter'}}],
    ...['altKey','ctrlKey','metaKey','shiftKey'].map(key => [key, {behavior:{[key]:true}}]),
  ];
  for (const [label, options] of ignored) {
    test('keyboard event is left alone: ' + label, () => {
      const got = fixture(options);
      assert.equal(got.handled, false);
      assert.deepEqual(got.actions, []);
      assert.equal(got.state.preview, 24);
    });
  }
}
