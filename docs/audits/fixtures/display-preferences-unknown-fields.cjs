/* SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors */
/* SPDX-License-Identifier: EUPL-1.2 */
'use strict';

// Standalone appearance fixture. Input and output are fictional JSON strings;
// the fixture never opens storage, reads browser state or accesses the network.
const choices = {
  theme: ['system', 'light', 'dark'],
  textSize: ['standard', 'large'],
  motion: ['system', 'reduced'],
};
const isRecord = x => x !== null && typeof x === 'object' && !Array.isArray(x);

function changeAppearance(raw, field, choice) {
  if (!Object.hasOwn(choices, field) || !choices[field].includes(choice)) {
    return {status: 'invalid-choice', raw};
  }
  if (typeof raw !== 'string') return {status: 'unreadable', raw};
  let record;
  try { record = JSON.parse(raw); } catch { return {status: 'unreadable', raw}; }
  if (!isRecord(record) || record.version !== 2 || !isRecord(record.preferences)) {
    return {status: 'unsupported-record', raw};
  }
  // A version alone does not guarantee that this reader knows every field.
  if (Object.keys(record).some(k => k !== 'version' && k !== 'preferences') ||
      Object.keys(record.preferences).some(k => !Object.hasOwn(choices, k))) {
    return {status: 'unknown-fields', raw};
  }
  if (record.preferences[field] === choice) return {status: 'unchanged', raw};
  return {
    status: 'updated',
    raw: JSON.stringify({version: 2, preferences: {...record.preferences, [field]: choice}}),
  };
}
module.exports = {changeAppearance};

if (require.main === module) {
  const assert = require('node:assert/strict');
  const {test} = require('node:test');

  test('same schema version with an unknown preference remains byte-for-byte unchanged', () => {
    const raw = '{ "version": 2, "preferences": {"theme": "light", "lineHeight": 1.25} }\n';
    assert.deepEqual(changeAppearance(raw, 'theme', 'dark'), {status: 'unknown-fields', raw});
  });

  test('an unfamiliar envelope field remains byte-for-byte unchanged', () => {
    const raw = '{ "version": 2, "profile": {"settings": 9007199254740993}, "preferences": {} }\n';
    assert.deepEqual(changeAppearance(raw, 'motion', 'reduced'), {status: 'unknown-fields', raw});
  });

  test('known fields remain intact when a supported value changes', () => {
    const result = changeAppearance('{"version":2,"preferences":{"textSize":"large","motion":"reduced"}}', 'theme', 'dark');
    assert.equal(result.status, 'updated');
    assert.deepEqual(JSON.parse(result.raw), {version: 2, preferences: {theme:'dark', textSize:'large', motion:'reduced'}});
  });

  test('no-op and invalid values preserve original JSON formatting', () => {
    const raw = '{ "version": 2, "preferences": {"theme":"dark"} }\n';
    assert.deepEqual(changeAppearance(raw, 'theme', 'dark'), {status: 'unchanged', raw});
    assert.deepEqual(changeAppearance(raw, 'theme', 'yellow'), {status: 'invalid-choice', raw});
  });

  test('unreadable, unsupported and absent records never become writable', () => {
    for (const raw of ['{', null]) {
      assert.deepEqual(changeAppearance(raw, 'textSize', 'large'), {status: 'unreadable', raw});
    }
    for (const raw of ['{"version":3,"preferences":{}}', '{"version":2,"preferences":[]}']) {
      assert.deepEqual(changeAppearance(raw, 'textSize', 'large'), {status: 'unsupported-record', raw});
    }
  });
}
