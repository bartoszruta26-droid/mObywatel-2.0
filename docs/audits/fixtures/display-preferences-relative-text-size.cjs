/* SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors */
/* SPDX-License-Identifier: CC0-1.0 */

'use strict';
const assert = require('node:assert/strict');
const test = require('node:test');

const property = '--demo-content-text-size';

// The standalone demo's content rule consumes this property, with an inherited
// font-size fallback. Neither the root style nor storage is part of this adapter.
function previewTextSize(contentStyle, preference) {
    if (preference === 'large') {
        contentStyle.setProperty(property, '1.25em');
    } else {
        contentStyle.removeProperty(property);
    }
}

function style(initial = {}) {
    const values = new Map(Object.entries(initial));
    return {
        values,
        setProperty(name, value) { values.set(name, value); },
        removeProperty(name) { values.delete(name); },
    };
}

test('large text is relative and scoped to the currently selected demo content', () => {
    const root = style({'font-size': '112.5%'});
    const first = style({color: 'inherit'});
    const second = style();
    previewTextSize(first, 'large');
    assert.equal(first.values.get(property), '1.25em');
    assert.equal(first.values.get('color'), 'inherit');
    assert.equal(second.values.has(property), false);
    assert.deepEqual([...root.values], [['font-size', '112.5%']]);

    root.setProperty('font-size', '150%');
    previewTextSize(first, 'large');
    assert.equal(first.values.get(property), '1.25em');
    assert.equal(root.values.get('font-size'), '150%');
});

test('standard or unavailable preference leaves sizing to the surrounding document', () => {
    const content = style({'line-height': '1.6'});
    for (const preference of ['standard', undefined, 'unknown']) {
        previewTextSize(content, 'large');
        previewTextSize(content, preference);
        assert.equal(content.values.has(property), false);
        assert.deepEqual([...content.values], [['line-height', '1.6']]);
    }
});
