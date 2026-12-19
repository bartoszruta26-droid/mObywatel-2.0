// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
// Isolated preference model; no application or browser bindings.
const assert = require("node:assert/strict");
const test = require("node:test");

function view({ inspect, store, paint }, system) {
  let policy = inspect() ?? "system";
  let painted;
  const resolve = choice => choice === "system" ? system : choice;
  function render() {
    const next = resolve(policy);
    if (next === painted) return;
    painted = next;
    paint(next);
  }
  render();
  return {
    choose(next) {
      if (!["system", "light", "dark"].includes(next) || next === policy) return false;
      store(next);
      policy = next;
      render();
      return true;
    },
    systemChanged(next) { system = next; render(); }
  };
}

function harness(initial) {
  let current = initial;
  const draws = [], writes = [];
  return { draws, writes, api: {
    inspect: () => current,
    store(next) { current = next; writes.push(next); },
    paint(next) { draws.push(next); }
  } };
}

test("an explicit light choice is saved even when system is already light", () => {
  const h = harness("system");
  const ui = view(h.api, "light");
  assert.equal(ui.choose("light"), true);
  assert.equal(ui.choose("light"), false);
  assert.deepEqual(h.writes, ["light"]);
  assert.deepEqual(h.draws, ["light"]);
  ui.systemChanged("dark");
  assert.deepEqual(h.draws, ["light"]);
  view(h.api, "dark");
  assert.deepEqual(h.draws, ["light", "light"]);
});

test("returning to system is saved even when the light appearance stays the same", () => {
  const h = harness("light");
  const ui = view(h.api, "light");
  assert.equal(ui.choose("system"), true);
  assert.deepEqual(h.writes, ["system"]);
  assert.deepEqual(h.draws, ["light"]);
  ui.systemChanged("dark");
  assert.deepEqual(h.draws, ["light", "dark"]);
  view(h.api, "dark");
  assert.deepEqual(h.draws, ["light", "dark", "dark"]);
});
