// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
// Standalone demonstration for a generic appearance preview. Uses no browser,
// real focus, storage, network, account, or application code.
"use strict";
const assert = require("node:assert/strict");
const test = require("node:test");

function returnTarget({ focusOwner, opener, settingsHeading }) {
  // A click or Tab that already moved focus somewhere else wins.
  if (focusOwner !== "preview" && focusOwner !== "document") return null;
  const usable = item => item && item.connected && item.visible && item.focusable && !item.disabled;
  if (usable(opener)) return opener.id;
  return usable(settingsHeading) ? settingsHeading.id : null;
}

function control(id, overrides = {}) {
  return { id, connected: true, visible: true, focusable: true, disabled: false, ...overrides };
}

const focusFallback = control("appearance-heading");

test("leaving a text-size preview returns focus to the available opener", () => {
  for (const focusOwner of ["preview", "document"]) {
    assert.equal(returnTarget({
      focusOwner, opener: control("text-size"), settingsHeading: focusFallback,
    }), "text-size");
  }
});

for (const state of [{ connected: false }, { visible: false }, { disabled: true }, { focusable: false }]) {
  test("an unavailable preview opener falls back to the appearance heading: " + JSON.stringify(state), () => {
    assert.equal(returnTarget({
      focusOwner: "preview", opener: control("text-size", state), settingsHeading: focusFallback,
    }), "appearance-heading");
  });
}

test("closing the preview leaves focus already moved to another control or surface", () => {
  for (const focusOwner of ["another-control", "another-surface", "unknown"]) {
    assert.equal(returnTarget({
      focusOwner, opener: control("text-size"), settingsHeading: focusFallback,
    }), null);
  }
});

test("if both targets are unavailable, the prototype does not choose a hidden control", () => {
  assert.equal(returnTarget({
    focusOwner: "document", opener: undefined,
    settingsHeading: control("appearance-heading", { visible: false }),
  }), null);
});
