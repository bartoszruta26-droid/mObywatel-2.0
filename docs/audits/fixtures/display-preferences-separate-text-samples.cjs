// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
'use strict';

// Standalone model of text-size previews for independent generic panels.
// No browser, application, preferences storage, or real timers.
function createTextSample(initialSize, paint) {
  let size = initialSize;
  let active;
  return {
    apply(nextSize) {
      size = nextSize;
      if (!active) paint(size);
    },
    open() {
      const session = {};
      active = session;
      paint(size);
      return {
        show(nextSize) {
          if (active !== session) return false;
          paint(nextSize);
          return true;
        },
        close() {
          if (active !== session) return false;
          active = undefined;
          paint(size);
          return true;
        },
      };
    },
  };
}

module.exports = { createTextSample };

if (require.main === module) {
  const assert = require('node:assert/strict');
  const { test } = require('node:test');
  function fixture() {
    const left = [], right = [];
    return {
      left, right,
      a: createTextSample(16, value => left.push(value)),
      b: createTextSample(22, value => right.push(value)),
    };
  }
  test('both panels can display separate sample sizes concurrently', () => {
    const { left, right, a, b } = fixture();
    const x = a.open(), y = b.open();
    assert.equal(x.show(20), true);
    assert.equal(y.show(28), true);
    assert.deepEqual(left, [16, 20]);
    assert.deepEqual(right, [22, 28]);
  });
  test('closing one panel cannot discard the other panel preview', () => {
    const { left, right, a, b } = fixture();
    const x = a.open(), y = b.open();
    x.show(20);
    y.show(28);
    assert.equal(x.close(), true);
    assert.deepEqual(right, [22, 28]);
    assert.equal(y.show(30), true);
    assert.deepEqual(right, [22, 28, 30]);
    assert.deepEqual(left, [16, 20, 16]);
  });
  test('a size applied during preview becomes that panel’s restored size only', () => {
    const { left, right, a, b } = fixture();
    const x = a.open(), y = b.open();
    x.show(20);
    y.show(28);
    b.apply(24);
    assert.deepEqual(right, [22, 28]);
    x.close();
    y.close();
    assert.deepEqual(left, [16, 20, 16]);
    assert.deepEqual(right, [22, 28, 24]);
  });
  test('replacing one preview leaves the other preview usable', () => {
    const { left, right, a, b } = fixture();
    const obsolete = a.open(), y = b.open(), current = a.open();
    assert.equal(obsolete.show(26), false);
    assert.equal(obsolete.close(), false);
    assert.equal(y.show(28), true);
    assert.equal(current.show(18), true);
    assert.deepEqual(left, [16, 16, 18]);
    assert.deepEqual(right, [22, 28]);
  });
}
