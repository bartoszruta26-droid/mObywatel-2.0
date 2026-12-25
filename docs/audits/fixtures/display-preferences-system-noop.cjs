/* SPDX-License-Identifier: CC0-1.0
 * SPDX-FileCopyrightText: 2026
 * Standalone appearance demo; no network, application, or persistent storage.
 */
"use strict";

function createSystemPreview(preferences, initialSystem, render) {
  const prefs = { ...preferences };
  let current;
  function applySystem(system = {}) {
    const candidate = {
      theme: prefs.theme === "system" ? (system.dark === true ? "dark" : "light") : prefs.theme,
      textSize: prefs.textSize,
      reducedMotion: prefs.reducedMotion === true || system.reducedMotion === true,
    };
    if (current && current.theme === candidate.theme &&
        current.textSize === candidate.textSize &&
        current.reducedMotion === candidate.reducedMotion) {
      return false;
    }
    current = candidate;
    render({ ...current });
    return true;
  }
  applySystem(initialSystem);
  return applySystem;
}

module.exports = { createSystemPreview };

if (require.main === module) {
  const assert = require("node:assert/strict");
  const test = require("node:test");

  test("a system theme change does not repaint an explicit theme", () => {
    const paints = [];
    const source = { theme: "light", textSize: "large", reducedMotion: false };
    const apply = createSystemPreview(source, { dark: false }, value => paints.push(value));
    assert.equal(apply({ dark: true }), false);
    assert.equal(apply({ dark: false }), false);
    assert.deepEqual(paints, [{ theme: "light", textSize: "large", reducedMotion: false }]);
    assert.deepEqual(source, { theme: "light", textSize: "large", reducedMotion: false });
  });

  test("a new effective system theme or motion choice repaints once", () => {
    const paints = [];
    const apply = createSystemPreview({ theme: "system", textSize: "normal", reducedMotion: false },
      { dark: false }, value => paints.push(value));
    assert.equal(apply({ dark: true }), true);
    assert.equal(apply({ dark: true }), false);
    assert.equal(apply({ dark: true, reducedMotion: true }), true);
    assert.equal(apply({ dark: true, reducedMotion: true }), false);
    assert.deepEqual(paints.map(value => [value.theme, value.reducedMotion]),
      [["light", false], ["dark", false], ["dark", true]]);
  });

  test("the renderer cannot mutate retained state or turn off explicit reduced motion", () => {
    let count = 0;
    const apply = createSystemPreview({ theme: "system", textSize: "normal", reducedMotion: true },
      { dark: true, reducedMotion: true }, value => {
        count++;
        value.reducedMotion = false;
      });
    assert.equal(apply({ dark: true, reducedMotion: false }), false);
    assert.equal(count, 1);
  });
}
