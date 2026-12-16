// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
"use strict";

const assert = require("node:assert/strict");
const test = require("node:test");

// Standalone demo: the preview and persistence receive copies of plain values.
// This fixture is not imported by the application.
function createAppearance(initial, persist) {
  let applied = { ...initial };
  let draft = { ...applied };
  return {
    edit(patch) { draft = { ...draft, ...patch }; },
    read() { return { applied: { ...applied }, draft: { ...draft } }; },
    cancel() { draft = { ...applied }; },
    save() {
      const snapshot = { ...draft };
      persist({ ...snapshot });
      applied = snapshot;
    }
  };
}

function initialAppearance() {
  return { theme: "light", textScale: 100, reduceMotion: false };
}

test("changing input or a displayed snapshot cannot overwrite the internal preferences", () => {
  const input = initialAppearance();
  const demo = createAppearance(input, () => assert.fail("unexpected save"));
  input.theme = "dark";
  const shown = demo.read();
  shown.applied.textScale = 200;
  shown.draft.reduceMotion = true;
  assert.deepEqual(demo.read(), { applied: initialAppearance(), draft: initialAppearance() });
  demo.edit({ textScale: 125 });
  assert.equal(shown.draft.textScale, 100);
  demo.cancel();
  assert.deepEqual(demo.read(), { applied: initialAppearance(), draft: initialAppearance() });
});

test("changing the object given to storage cannot alter the applied appearance", () => {
  let recorded;
  const demo = createAppearance(initialAppearance(), value => {
    recorded = { ...value };
    value.theme = "dark";
  });
  demo.edit({ textScale: 125, reduceMotion: true });
  demo.save();
  assert.deepEqual(recorded, { theme: "light", textScale: 125, reduceMotion: true });
  assert.deepEqual(demo.read().applied, recorded);
  assert.deepEqual(demo.read().draft, recorded);
});
