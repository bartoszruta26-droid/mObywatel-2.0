// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
"use strict";

// Standalone model with a recording callback. No application, browser, or storage.
function createTextSizeDraft(record) {
  let draft = "100";
  let composing = false;
  function apply() {
    if (composing || !/^[0-9]{2,3}$/.test(draft)) return false;
    const percent = Number(draft);
    if (percent < 80 || percent > 200) return false;
    record(percent);
    return true;
  }
  return {
    input(value) { draft = value; },
    compositionStart() { composing = true; },
    compositionEnd(value) { draft = value; composing = false; },
    apply,
    keydown(event) {
      if (event.key !== "Enter" || event.defaultPrevented || event.isComposing ||
          composing || event.repeat || event.altKey || event.ctrlKey ||
          event.metaKey || event.shiftKey) return false;
      event.preventDefault();
      return apply();
    }
  };
}

module.exports = { createTextSizeDraft };

if (require.main === module) {
  const assert = require("node:assert/strict");
  const test = require("node:test");
  function enter(overrides = {}) {
    return { key: "Enter", defaultPrevented: false,
      preventDefault() { this.defaultPrevented = true; }, ...overrides };
  }
  test("IME Enter and an overlapping apply cannot commit a complete-looking draft", () => {
    const saved = [];
    const editor = createTextSizeDraft(value => saved.push(value));
    editor.compositionStart();
    editor.input("125");
    const composingEnter = enter();
    assert.equal(editor.keydown(composingEnter), false);
    assert.equal(composingEnter.defaultPrevented, false);
    assert.equal(editor.apply(), false);
    editor.compositionEnd("150");
    assert.deepEqual(saved, []);
    const intentional = enter();
    assert.equal(editor.keydown(intentional), true);
    assert.equal(intentional.defaultPrevented, true);
    assert.deepEqual(saved, [150]);
  });
  test("an IME-marked key, repeated Enter, and modifiers retain their native behavior", () => {
    const saved = [];
    const editor = createTextSizeDraft(value => saved.push(value));
    editor.input("150");
    for (const flags of [{ isComposing: true }, { repeat: true }, { altKey: true },
      { ctrlKey: true }, { metaKey: true }, { shiftKey: true },
      { defaultPrevented: true }, { key: "Escape" }]) {
      const key = enter(flags);
      assert.equal(editor.keydown(key), false);
      assert.equal(key.defaultPrevented, flags.defaultPrevented ?? false);
    }
    assert.deepEqual(saved, []);
  });
  test("an incomplete composition cannot save until a valid value is intentionally applied", () => {
    const saved = [];
    const editor = createTextSizeDraft(value => saved.push(value));
    editor.compositionStart();
    editor.compositionEnd("1");
    assert.equal(editor.apply(), false);
    assert.deepEqual(saved, []);
    editor.input("120");
    assert.equal(editor.apply(), true);
    assert.deepEqual(saved, [120]);
  });
}
