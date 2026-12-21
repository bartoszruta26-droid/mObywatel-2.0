// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
"use strict";

// Offline demo of the lifecycle of a purely decorative sample.
// It does not access window, storage, an app, a device or a network.
function createMotionSample({schedule, cancel, show}) {
  let visible = true;
  let reduced = false;
  let epoch = 0;
  let pending = null;

  function stop() {
    epoch++;
    if (pending !== null) {
      const job = pending;
      pending = null;
      cancel(job);
    }
    show("still");
  }

  return Object.freeze({
    start() {
      if (!visible || reduced || pending !== null) return false;
      const ticket = ++epoch;
      pending = schedule(() => {
        if (epoch !== ticket || !visible || reduced) return;
        pending = null;
        show("still");
      });
      show("moving");
      return true;
    },
    setVisible(value) {
      visible = value === true;
      if (!visible) stop();
    },
    setReduced(value) {
      reduced = value !== false;
      if (reduced) stop();
    },
  });
}

module.exports = { createMotionSample };

// Run: node --test docs/audits/fixtures/display-preferences-motion-visibility.cjs
if (require.main === module) {
  const assert = require("node:assert/strict");
  const test = require("node:test");

  function fixture() {
    const jobs = [], canceled = [], shown = [];
    const demo = createMotionSample({
      schedule(callback) { jobs.push(callback); return jobs.length - 1; },
      cancel(handle) { canceled.push(handle); },
      show(value) { shown.push(value); },
    });
    return {jobs, canceled, shown, demo};
  }

  test("hiding the sample cancels even timer zero and restores a still preview", () => {
    const h = fixture();
    assert.equal(h.demo.start(), true);
    h.demo.setVisible(false);
    assert.deepEqual(h.canceled, [0]);
    assert.deepEqual(h.shown, ["moving", "still"]);
    assert.equal(h.demo.start(), false);
    h.demo.setVisible(true);
    assert.equal(h.jobs.length, 1);
    assert.deepEqual(h.shown, ["moving", "still"]);
  });

  test("an old callback cannot stop a later explicitly started sample", () => {
    const h = fixture();
    h.demo.start();
    h.demo.setVisible(false);
    h.demo.setVisible(true);
    assert.equal(h.demo.start(), true);
    h.jobs[0]();
    assert.equal(h.shown.at(-1), "moving");
    assert.equal(h.demo.start(), false);
    h.jobs[1]();
    assert.deepEqual(h.shown, ["moving", "still", "moving", "still"]);
  });

  test("returning to a visible tab never overrides the user's reduced-motion choice", () => {
    const h = fixture();
    h.demo.start();
    h.demo.setVisible(false);
    h.demo.setReduced(true);
    h.demo.setVisible(true);
    assert.equal(h.demo.start(), false);
    assert.equal(h.jobs.length, 1);
    h.demo.setReduced(false);
    assert.equal(h.jobs.length, 1);
    assert.equal(h.demo.start(), true);
  });
}
