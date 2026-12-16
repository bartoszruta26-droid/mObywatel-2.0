// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
// Standalone neutral settings fixture. No app or persistence provider.
"use strict";
const assert = require("node:assert/strict");
const test = require("node:test");

function textSizeEditor(initial, { paint, save }) {
  let applied = initial, preview = initial, draft = String(initial);
  function parse() {
    if (!/^\d{2,3}$/.test(draft)) return null;
    const size = Number(draft);
    return size >= 80 && size <= 200 ? size : null;
  }
  return {
    change(text) {
      draft = text;
      const next = parse();
      if (next !== null && next !== preview) { preview = next; paint(next); }
    },
    apply() {
      const next = parse();
      if (next === null) return false;
      if (next !== applied) { save(next); applied = next; }
      return true;
    },
    cancel() {
      draft = String(applied);
      if (preview !== applied) { preview = applied; paint(applied); }
    },
    state: () => ({ applied, preview, draft }),
  };
}

test("clearing the text size to type a replacement does not save or repaint", () => {
  const paints = [], saves = [];
  const e = textSizeEditor(100, {paint: n => paints.push(n), save: n => saves.push(n)});
  for (const interim of ["", "1", "201", "1e2"]) {
    e.change(interim);
    assert.deepEqual(e.state(), {applied: 100, preview: 100, draft: interim});
    assert.equal(e.apply(), false);
  }
  assert.deepEqual(paints, []);
  assert.deepEqual(saves, []);
  e.change("125");
  assert.deepEqual(paints, [125]);
  assert.equal(e.apply(), true);
  assert.deepEqual(saves, [125]);
  assert.deepEqual(e.state(), {applied: 125, preview: 125, draft: "125"});
});

test("cancel restores the applied size even when the latest draft is incomplete", () => {
  const paints = [], saves = [];
  const e = textSizeEditor(125, {paint: n => paints.push(n), save: n => saves.push(n)});
  e.change("150");
  e.change("");
  e.cancel();
  assert.deepEqual(e.state(), {applied: 125, preview: 125, draft: "125"});
  assert.deepEqual(paints, [150, 125]);
  assert.deepEqual(saves, []);
});
