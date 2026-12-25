// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
// Standalone preference model. Only synthetic fields and a fake writer.
const assert = require("node:assert/strict");
const test = require("node:test");

function editor(initial, write) {
  const fields = ["theme", "text"];
  let saved = { ...initial };
  let draft = { ...initial };
  const conflicts = new Set();
  return {
    edit(key, value) { if (fields.includes(key)) draft[key] = value; },
    receive(next) {
      for (const key of fields) {
        if (draft[key] === saved[key]) draft[key] = next[key];
        if (draft[key] === next[key]) conflicts.delete(key);
        else if (next[key] !== saved[key]) conflicts.add(key);
      }
      saved = { ...next };
    },
    resolve(key, selection) {
      if (!conflicts.has(key) || !["saved", "draft"].includes(selection)) return false;
      if (selection === "saved") draft[key] = saved[key];
      conflicts.delete(key);
      return true;
    },
    apply() {
      if (conflicts.size) return "conflict";
      if (fields.every(key => draft[key] === saved[key])) return "unchanged";
      write({ ...draft });
      saved = { ...draft };
      return "saved";
    },
    snapshot: () => ({ draft: { ...draft }, conflicts: [...conflicts] })
  };
}

for (const selection of ["saved", "draft"]) {
  test("an explicit conflict choice preserves an unrelated draft edit: " + selection, () => {
    const writes = [];
    const model = editor({ theme: "system", text: "normal" }, value => writes.push(value));
    model.edit("theme", "light");
    model.edit("text", "large");
    model.receive({ theme: "dark", text: "normal" });
    model.receive({ theme: "dark", text: "normal" });
    assert.deepEqual(model.snapshot().conflicts, ["theme"]);
    assert.equal(model.apply(), "conflict");
    assert.deepEqual(writes, []);

    assert.equal(model.resolve("theme", selection), true);
    assert.equal(model.apply(), "saved");
    assert.deepEqual(writes, [{ theme: selection === "saved" ? "dark" : "light", text: "large" }]);
    assert.equal(model.apply(), "unchanged");
  });
}
