// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
'use strict';

// Standalone appearance fixture: no DOM, preferences store or real timer.
function createPreviewHost({ enqueue, cancel, currentTheme, paint }) {
  let active;
  function retire(session) {
    if (active !== session) return false;
    active = undefined;
    if (session.pending) {
      cancel(session.pending.handle);
      session.pending = undefined;
    }
    return true;
  }
  return {
    open() {
      if (active) retire(active);
      const session = { pending: undefined };
      active = session;
      return {
        preview(theme) {
          if (active !== session || !['light', 'dark'].includes(theme)) return false;
          const previous = session.pending;
          const job = {};
          session.pending = job;
          if (previous) cancel(previous.handle);
          job.handle = enqueue(() => {
            if (active !== session || session.pending !== job) return;
            session.pending = undefined;
            paint(theme);
          });
          return true;
        },
        close() {
          if (!retire(session)) return false;
          paint(currentTheme());
          return true;
        }
      };
    }
  };
}

module.exports = { createPreviewHost };

if (require.main === module) {
  const assert = require('node:assert/strict');
  const { test } = require('node:test');
  function fixture() {
    const queue = [], canceled = [], rendered = [];
    let theme = 'light';
    const host = createPreviewHost({
      enqueue(callback) { return queue.push(callback) - 1; },
      cancel(handle) { canceled.push(handle); },
      currentTheme: () => theme,
      paint: value => rendered.push(value)
    });
    return { host, queue, canceled, rendered, setTheme(value) { theme = value; } };
  }
  test('closing restores the latest applied theme, not the value from opening', () => {
    const f = fixture(), old = f.host.open();
    old.preview('light');
    f.setTheme('dark');
    assert.equal(old.close(), true);
    assert.deepEqual(f.canceled, [0]);
    f.queue[0]();
    assert.deepEqual(f.rendered, ['dark']);
  });
  test('reopening invalidates the first editor even if its canceled callback runs', () => {
    const f = fixture(), old = f.host.open();
    old.preview('light');
    const next = f.host.open();
    next.preview('dark');
    assert.equal(old.close(), false);
    assert.equal(old.preview('light'), false);
    f.queue[0]();
    f.queue[1]();
    assert.deepEqual(f.canceled, [0]);
    assert.deepEqual(f.rendered, ['dark']);
  });
  test('the last preview request wins within one editor', () => {
    const f = fixture(), editor = f.host.open();
    editor.preview('light');
    editor.preview('dark');
    f.queue[0]();
    f.queue[1]();
    assert.deepEqual(f.rendered, ['dark']);
  });
  test('an old close cannot close the replacement editor or restore over it', () => {
    const f = fixture(), old = f.host.open(), next = f.host.open();
    assert.equal(old.close(), false);
    assert.equal(next.preview('dark'), true);
    f.queue[0]();
    f.setTheme('light');
    assert.equal(next.close(), true);
    assert.equal(next.close(), false);
    assert.deepEqual(f.rendered, ['dark', 'light']);
  });
}
