// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
"use strict";

const assert = require("node:assert/strict");
const test = require("node:test");

const key = "appearance-demo:v1";
const defaults = Object.freeze({ theme: "system", textScale: 100, reduceMotion: "system" });

// Standalone prototype with fictional data and a synchronous in-memory adapter.
function resetAppearance(store, current) {
  try {
    store.removeItem(key);
  } catch {
    return { appearance: { ...current }, reset: false };
  }
  return { appearance: { ...defaults }, reset: true };
}

test("reset removes only the appearance entry and returns a fresh copy of defaults", () => {
  const stored = new Map([[key, "example appearance"], ["demo:unrelated", "keep"]]);
  const store = {
    removeItem: name => stored.delete(name),
    clear: () => stored.clear()
  };
  const result = resetAppearance(store, { theme: "dark", textScale: 125, reduceMotion: true });
  assert.deepEqual(result, { appearance: defaults, reset: true });
  assert.deepEqual([...stored.entries()], [["demo:unrelated", "keep"]]);
  result.appearance.textScale = 140;
  assert.equal(resetAppearance(store, {}).appearance.textScale, 100);
});

test("failure to remove the preference preserves the currently applied values", () => {
  const applied = { theme: "dark", textScale: 125, reduceMotion: true };
  let calls = 0;
  const result = resetAppearance({ removeItem(name) {
    assert.equal(name, key);
    calls++;
    throw Error("fictional store unavailable");
  } }, applied);
  assert.deepEqual(result, { appearance: applied, reset: false });
  assert.equal(calls, 1);
  assert.notStrictEqual(result.appearance, applied);
});
