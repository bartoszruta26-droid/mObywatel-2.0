// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
'use strict';

// Standalone model of a generic settings swatch. No DOM, storage or real timer.
function createSwatchPreview({ schedule, unschedule, show }) {
  let allowed = false;
  let pending = null;

  function finishNow() {
    if (!pending) return;
    const job = pending;
    pending = null;
    unschedule(job.handle);
    show(job.color);
  }

  return {
    setMotionAllowed(value) {
      allowed = value === true;
      if (!allowed) finishNow();
    },
    preview(color) {
      if (pending) {
        const obsolete = pending;
        pending = null;
        unschedule(obsolete.handle);
      }
      if (!allowed) {
        show(color);
        return;
      }
      const job = { color };
      pending = job;
      // The stub, like a browser timer, queues the callback rather than running it inline.
      job.handle = schedule(() => {
        if (pending !== job) return;
        pending = null;
        show(job.color);
      });
    }
  };
}

module.exports = { createSwatchPreview };

if (require.main === module) {
  const { test } = require('node:test');
  const assert = require('node:assert/strict');

  function setup() {
    const callbacks = [];
    const cancelled = [];
    const shown = [];
    const view = createSwatchPreview({
      schedule(callback) { return callbacks.push(callback) - 1; },
      unschedule(handle) { cancelled.push(handle); },
      show(color) { shown.push(color); }
    });
    return { view, callbacks, cancelled, shown };
  }

  test('turning on reduced motion finalizes a pending preview once', () => {
    const { view, callbacks, cancelled, shown } = setup();
    view.setMotionAllowed(true);
    view.preview('violet');
    assert.deepEqual(shown, []);
    view.setMotionAllowed(false);
    view.setMotionAllowed(false);
    callbacks[0]();
    assert.deepEqual(shown, ['violet']);
    assert.deepEqual(cancelled, [0]);
  });

  test('motion permission returning does not restart the cleared preview', () => {
    const { view, callbacks, cancelled, shown } = setup();
    view.setMotionAllowed(true);
    view.preview('violet');
    view.setMotionAllowed(false);
    view.setMotionAllowed(true);
    view.preview('teal');
    callbacks[0]();
    assert.deepEqual(shown, ['violet']);
    callbacks[1]();
    assert.deepEqual(shown, ['violet', 'teal']);
    assert.deepEqual(cancelled, [0]);
  });

  test('missing permission renders directly without queuing a callback', () => {
    const { view, callbacks, shown } = setup();
    view.setMotionAllowed(undefined);
    view.preview('teal');
    assert.deepEqual(callbacks, []);
    assert.deepEqual(shown, ['teal']);
  });

  test('the newer swatch supersedes a pending one even if its callback fires late', () => {
    const { view, callbacks, cancelled, shown } = setup();
    view.setMotionAllowed(true);
    view.preview('violet');
    view.preview('teal');
    callbacks[1]();
    callbacks[0]();
    callbacks[1]();
    assert.deepEqual(shown, ['teal']);
    assert.deepEqual(cancelled, [0]);
  });
}
