// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
'use strict';

// Standalone text-size stepper for a neutral settings demo. No DOM or storage.
const sizes = Object.freeze([100, 110, 125, 150, 200]);

function describeSize(raw) {
  const known = sizes.indexOf(raw);
  const index = known < 0 ? 0 : known;
  return { percent: sizes[index], canDecrease: index > 0, canIncrease: index < sizes.length - 1 };
}

function stepPreview(raw, direction) {
  const current = describeSize(raw);
  if (direction === 'increase' && current.canIncrease) {
    return describeSize(sizes[sizes.indexOf(current.percent) + 1]);
  }
  if (direction === 'decrease' && current.canDecrease) {
    return describeSize(sizes[sizes.indexOf(current.percent) - 1]);
  }
  return current;
}

if (require.main === module) {
  const { test } = require('node:test');
  const assert = require('node:assert/strict');

  test('each text-size boundary disables only the corresponding direction', () => {
    assert.deepEqual(describeSize(100), { percent: 100, canDecrease: false, canIncrease: true });
    assert.deepEqual(describeSize(200), { percent: 200, canDecrease: true, canIncrease: false });
    assert.deepEqual(describeSize(125), { percent: 125, canDecrease: true, canIncrease: true });
  });

  test('repeated key actions stop at the boundary, and the next reverse step works', () => {
    let now = 150;
    for (let i = 0; i < 10; i++) now = stepPreview(now, 'increase').percent;
    assert.equal(now, 200);
    assert.deepEqual(stepPreview(now, 'decrease'), describeSize(150));
    for (let i = 0; i < 10; i++) now = stepPreview(now, 'decrease').percent;
    assert.equal(now, 100);
    assert.deepEqual(stepPreview(now, 'increase'), describeSize(110));
  });

  test('missing or non-preset sizes start from the default, without coercion', () => {
    for (const raw of [undefined, null, '150', 151, NaN, -200]) {
      assert.deepEqual(describeSize(raw), describeSize(100));
      assert.deepEqual(stepPreview(raw, 'increase'), describeSize(110));
    }
  });

  test('an unrelated action leaves both the size and boundaries unchanged', () => {
    assert.deepEqual(stepPreview(125, 'unknown'), describeSize(125));
  });
}

module.exports = { describeSize, stepPreview };
