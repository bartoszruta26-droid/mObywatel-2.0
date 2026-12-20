// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
"use strict";

// Standalone model: notices prompt a fresh read of one demo preference.
// No browser storage, account, application code or writes are involved.
const APPEARANCE_KEY = "demo.appearance";
const themes = new Set(["system", "light", "dark"]);

function followExternalTheme({read, subscribe, preview}) {
  let visible = "system";
  let closed = false;
  const unsubscribe = subscribe((key) => {
    // A null key means the store may have been cleared. It is not proof
    // this particular preference is gone, so verify it by reading.
    if (closed || (key !== APPEARANCE_KEY && key !== null)) return;
    let value;
    try {
      value = read(APPEARANCE_KEY);
    } catch {
      return; // Cannot infer a reset from a failed read.
    }
    const next = value === null ? "system" : value?.theme;
    if (!themes.has(next) || next === visible) return;
    visible = next;
    preview(next);
  });
  return function close() {
    if (closed) return;
    closed = true;
    unsubscribe();
  };
}

const assert = require("node:assert/strict");
const test = require("node:test");
function fixture() {
  let listener, reads = 0, detached = 0, value = {theme: "dark"};
  const rendered = [];
  const close = followExternalTheme({
    read(key) {
      assert.equal(key, APPEARANCE_KEY);
      reads++;
      if (value instanceof Error) throw value;
      return value;
    },
    subscribe(callback) {
      listener = callback;
      return () => { detached++; };
    },
    preview(theme) { rendered.push(theme); }
  });
  return {
    close, rendered,
    send: key => listener(key),
    set: next => { value = next; },
    counts: () => [reads, detached]
  };
}

test("unrelated notices never read or reset the appearance", () => {
  const h = fixture();
  h.send("demo.unrelated");
  assert.deepEqual(h.counts(), [0, 0]);
  assert.deepEqual(h.rendered, []);
});

test("store-wide notice only resets the preview when a fresh read confirms absence", () => {
  const h = fixture();
  h.send(APPEARANCE_KEY);
  h.send(null);
  h.set(new Error("synthetic read failure"));
  h.send(null);
  h.set({theme: "unsupported"});
  h.send(APPEARANCE_KEY);
  assert.deepEqual(h.rendered, ["dark"]);
  h.set(null);
  h.send(null);
  h.send(null);
  assert.deepEqual(h.rendered, ["dark", "system"]);
  assert.deepEqual(h.counts(), [6, 0]);
});

test("a notice already queued at close cannot update the preview", () => {
  const h = fixture();
  h.send(APPEARANCE_KEY);
  h.close();
  h.close();
  h.set({theme: "light"});
  h.send(APPEARANCE_KEY);
  assert.deepEqual(h.rendered, ["dark"]);
  assert.deepEqual(h.counts(), [1, 1]);
});
