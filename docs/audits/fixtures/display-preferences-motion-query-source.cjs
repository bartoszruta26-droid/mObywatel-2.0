/* SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors */
/* SPDX-License-Identifier: CC0-1.0 */
"use strict";

// Standalone demo adapter for a supplied media-query-shaped object.
// No global browser state, saved preferences, or application wiring.
function motionQuerySource(query) {
  function read() {
    const current = query?.matches;
    return { reduceMotion: typeof current === "boolean" ? current : undefined };
  }
  function subscribe(report) {
    const modern = typeof query?.addEventListener === "function" &&
      typeof query.removeEventListener === "function";
    const legacy = typeof query?.addListener === "function" && typeof query.removeListener === "function";
    if (!modern && !legacy) return () => {};
    let disposed = false;
    // The event only signals invalidation; its snapshot may be older than matches.
    const handler = () => { if (!disposed) report(read()); };
    if (modern) query.addEventListener("change", handler);
    else query.addListener(handler);
    return () => {
      if (disposed) return;
      disposed = true;
      if (modern) query.removeEventListener("change", handler);
      else query.removeListener(handler);
    };
  }
  return { read, subscribe };
}

module.exports = { motionQuerySource };
if (require.main === module) {
  const assert = require("node:assert/strict");
  const { test } = require("node:test");
  function source() {
    const calls = [];
    const query = {
      matches: false,
      addEventListener(type, cb) { assert.equal(this, query); calls.push(["modern+", type, cb]); },
      removeEventListener(type, cb) { assert.equal(this, query); calls.push(["modern-", type, cb]); },
      addListener(cb) { assert.equal(this, query); calls.push(["legacy+", cb]); },
      removeListener(cb) { assert.equal(this, query); calls.push(["legacy-", cb]); }
    };
    return { calls, query };
  }
  test("modern pair wins; a late event reads the current system value", () => {
    const { query, calls } = source(), frames = [];
    const adapter = motionQuerySource(query);
    assert.deepEqual(adapter.read(), { reduceMotion: false });
    const close = adapter.subscribe(value => frames.push(value.reduceMotion));
    const cb = calls[0][2];
    query.matches = true;
    cb({ matches: false });
    close();
    close();
    query.matches = false;
    cb({ matches: true });
    assert.deepEqual(frames, [true]);
    assert.deepEqual(calls, [["modern+", "change", cb], ["modern-", "change", cb]]);
  });
  test("incomplete modern pair selects the full legacy pair", () => {
    const { query, calls } = source(), frames = [];
    delete query.removeEventListener;
    const adapter = motionQuerySource(query);
    const close = adapter.subscribe(value => frames.push(value.reduceMotion));
    const cb = calls[0][1];
    query.matches = false;
    cb({ matches: true });
    close();
    cb({ matches: false });
    assert.deepEqual(frames, [false]);
    assert.deepEqual(calls, [["legacy+", cb], ["legacy-", cb]]);
  });
  test("partial pairs are never mixed and unknown input is not read as false", () => {
    const { query, calls } = source();
    delete query.removeEventListener;
    delete query.addListener;
    const adapter = motionQuerySource(query);
    adapter.subscribe(() => assert.fail("no active subscription should exist"))();
    assert.deepEqual(calls, []);
    query.matches = "false";
    assert.deepEqual(adapter.read(), { reduceMotion: undefined });
    assert.deepEqual(motionQuerySource(null).read(), { reduceMotion: undefined });
  });
}
