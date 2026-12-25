/* SPDX-License-Identifier: CC0-1.0
 * SPDX-FileCopyrightText: 2026
 * Standalone appearance demo using an injected fictional store.
 */
"use strict";

const fields = ["theme", "textSize", "reducedMotion"];

function createSaveDemo(initial, save) {
  let saved = { ...initial };
  let draft = { ...saved };

  function edit(next) {
    draft = Object.fromEntries(fields.map(key => [key,
      Object.hasOwn(next, key) ? next[key] : draft[key]]));
  }

  function apply() {
    if (fields.every(key => Object.is(draft[key], saved[key]))) return "unchanged";
    const snapshot = { ...draft };
    try {
      save({ ...snapshot });
    } catch {
      return "failed";
    }
    saved = snapshot;
    return "saved";
  }

  return { edit, apply, getDraft: () => ({ ...draft }), getSaved: () => ({ ...saved }) };
}

module.exports = { createSaveDemo };

if (require.main === module) {
  const assert = require("node:assert/strict");
  const test = require("node:test");
  const base = { theme: "dark", textSize: "system", reducedMotion: false };

  test("applying unchanged or fully reverted choices performs no writes", () => {
    const writes = [];
    const panel = createSaveDemo(base, value => writes.push(value));
    assert.equal(panel.apply(), "unchanged");
    panel.edit({ theme: "light", textSize: "large" });
    panel.edit({ textSize: "system", theme: "dark" });
    assert.equal(panel.apply(), "unchanged");
    assert.deepEqual(writes, []);
  });

  test("a successful write establishes the baseline for the next apply", () => {
    const writes = [];
    const panel = createSaveDemo(base, value => writes.push(value));
    panel.edit({ reducedMotion: true });
    assert.equal(panel.apply(), "saved");
    assert.equal(panel.apply(), "unchanged");
    assert.deepEqual(writes, [{ ...base, reducedMotion: true }]);
  });

  test("a failed write does not mark the choice saved or skip the next explicit retry", () => {
    const writes = [];
    const panel = createSaveDemo(base, value => {
      writes.push(value);
      if (writes.length === 1) throw new Error("unavailable fixture");
    });
    panel.edit({ theme: "light" });
    assert.equal(panel.apply(), "failed");
    assert.deepEqual(panel.getSaved(), base);
    assert.equal(panel.getDraft().theme, "light");
    assert.equal(panel.apply(), "saved");
    assert.equal(panel.apply(), "unchanged");
    assert.deepEqual(writes, [{ ...base, theme: "light" }, { ...base, theme: "light" }]);
  });
}
