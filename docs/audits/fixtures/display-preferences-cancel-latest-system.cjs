// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
// Standalone appearance example; no application, browser, or storage bindings.
const assert = require("node:assert/strict");
const test = require("node:test");

function createPreview(render) {
  const saved = { theme: "system", text: "normal", reduced: false };
  let draft = { ...saved };
  let system = { theme: "light", reduced: false };
  let previous;
  function show() {
    const next = {
      theme: draft.theme === "system" ? system.theme : draft.theme,
      text: draft.text,
      reduced: draft.reduced || system.reduced
    };
    if (previous && Object.keys(next).every(key => next[key] === previous[key])) return;
    previous = next;
    render({ ...next });
  }
  show();
  return {
    preview(options) { draft = { ...draft, ...options }; show(); },
    updateSystem(options) { system = { ...system, ...options }; show(); },
    cancel() { draft = { ...saved }; show(); }
  };
}

test("cancel resolves saved system theme against the latest system snapshot", () => {
  const rendered = [];
  const fixture = createPreview(value => rendered.push(value));
  fixture.preview({ theme: "light", text: "large" });
  fixture.updateSystem({ theme: "dark" });
  assert.deepEqual(rendered, [
    { theme: "light", text: "normal", reduced: false },
    { theme: "light", text: "large", reduced: false }
  ]);
  fixture.cancel();
  assert.deepEqual(rendered.at(-1), { theme: "dark", text: "normal", reduced: false });
  assert.equal(rendered.length, 3);
  fixture.cancel();
  assert.equal(rendered.length, 3);
});

test("cancel preserves a newer system request for reduced motion", () => {
  const rendered = [];
  const fixture = createPreview(value => rendered.push(value));
  fixture.preview({ reduced: true, text: "large" });
  fixture.updateSystem({ reduced: true });
  fixture.cancel();
  assert.deepEqual(rendered.at(-1), { theme: "light", text: "normal", reduced: true });
  fixture.updateSystem({ reduced: false });
  assert.deepEqual(rendered.at(-1), { theme: "light", text: "normal", reduced: false });
  assert.equal(rendered.length, 4);
});
