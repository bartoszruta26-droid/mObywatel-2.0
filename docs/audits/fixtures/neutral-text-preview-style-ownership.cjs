// SPDX-License-Identifier: EUPL-1.2
// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// Standalone demonstration on a fake local style declaration, not application code.
"use strict";
const assert = require("node:assert/strict");
const test = require("node:test");

const key = "--preview-text-size";
const previewValue = "1.25em";

function openTextPreview(style) {
  const prior = style.getPropertyValue(key);
  const priority = style.getPropertyPriority(key);
  style.setProperty(key, previewValue, "");
  let active = true;
  return function closeTextPreview() {
    if (!active) return;
    active = false;
    // Do not undo a distinguishable newer write from another owner.
    if (style.getPropertyValue(key) !== previewValue || style.getPropertyPriority(key) !== "") return;
    if (prior === "") style.removeProperty(key);
    else style.setProperty(key, prior, priority);
  };
}

function fixture(entries = []) {
  const values = new Map(entries);
  const writes = [];
  return {
    writes,
    getPropertyValue: name => values.get(name)?.[0] ?? "",
    getPropertyPriority: name => values.get(name)?.[1] ?? "",
    setProperty(name, value, priority) {
      writes.push(["set", name, value, priority]); values.set(name, [value, priority]);
    },
    removeProperty(name) { writes.push(["remove", name]); values.delete(name); },
  };
}

test("closing restores the local declaration and its previous priority", () => {
  const style = fixture([[key, ["1.08em", "important"]], ["font-size", ["20px", ""]]]);
  const close = openTextPreview(style);
  assert.equal(style.getPropertyValue(key), previewValue);
  assert.equal(style.getPropertyPriority(key), "");
  close();
  assert.equal(style.getPropertyValue(key), "1.08em");
  assert.equal(style.getPropertyPriority(key), "important");
  assert.equal(style.getPropertyValue("font-size"), "20px");
});

test("absence is restored once, without removing a later declaration", () => {
  const style = fixture();
  const close = openTextPreview(style);
  close();
  assert.equal(style.getPropertyValue(key), "");
  style.setProperty(key, "1.4em", "");
  close();
  assert.equal(style.getPropertyValue(key), "1.4em");
  assert.equal(style.writes.filter(([verb]) => verb === "remove").length, 1);
});

for (const [laterValue, laterPriority] of [["1.4em", ""], [previewValue, "important"]]) {
  test("a distinguishable newer declaration survives preview close: " + laterValue + "/" + laterPriority, () => {
    const style = fixture([[key, ["1.08em", ""]]]);
    const close = openTextPreview(style);
    style.setProperty(key, laterValue, laterPriority);
    const writes = style.writes.length;
    close();
    assert.equal(style.writes.length, writes);
    assert.equal(style.getPropertyValue(key), laterValue);
    assert.equal(style.getPropertyPriority(key), laterPriority);
  });
}

test("closing one local preview does not touch another declaration", () => {
  const a = fixture(), b = fixture();
  const closeA = openTextPreview(a), closeB = openTextPreview(b);
  closeA();
  assert.equal(a.getPropertyValue(key), "");
  assert.equal(b.getPropertyValue(key), previewValue);
  closeB();
  assert.equal(b.getPropertyValue(key), "");
});
