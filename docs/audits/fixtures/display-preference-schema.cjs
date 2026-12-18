/* SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors */
/* SPDX-License-Identifier: EUPL-1.2 */
'use strict';

// Standalone, read-only fixture. Callers must not overwrite unknown versions.
const defaults = Object.freeze({theme:'system', textSize:'standard', motion:'system'});
const allowed = Object.freeze({
  theme:['system','light','dark'], textSize:['standard','large'], motion:['system','reduced'],
});
const object = value => value !== null && typeof value === 'object' && !Array.isArray(value);

function inspectPreferences(raw) {
  let value;
  try { value = JSON.parse(raw); } catch { return {state:'unreadable', preferences:{...defaults}}; }
  if (!object(value) || !Number.isInteger(value.version)) {
    return {state:'unreadable', preferences:{...defaults}};
  }
  if (value.version !== 1 && value.version !== 2) {
    return {state:'unsupported', preferences:{...defaults}};
  }
  const input = value.version === 1 ? value : value.preferences;
  if (!object(input)) return {state:'unreadable', preferences:{...defaults}};
  const preferences = {...defaults};
  for (const key of Object.keys(defaults)) {
    if (Object.hasOwn(input,key) && allowed[key].includes(input[key])) preferences[key] = input[key];
  }
  return {state:value.version === 1 ? 'legacy' : 'current', preferences};
}

module.exports = {inspectPreferences};

if (require.main === module) {
  const assert = require('node:assert/strict');
  const {test} = require('node:test');

  test('read the known older flat schema using current field defaults', () => {
    assert.deepEqual(inspectPreferences('{"version":1,"theme":"dark","motion":false}'),
      {state:'legacy',preferences:{...defaults,theme:'dark'}});
  });
  test('refuse to interpret a newer schema even when familiar fields are present', () => {
    assert.deepEqual(inspectPreferences('{"version":3,"preferences":{"theme":"dark"}}'),
      {state:'unsupported',preferences:defaults});
  });
  test('read only valid fields from the current envelope', () => {
    assert.deepEqual(inspectPreferences('{"version":2,"preferences":{"theme":false,"textSize":"large","extra":1}}'),
      {state:'current',preferences:{...defaults,textSize:'large'}});
  });
  test('distinguish broken input from an unsupported integer version', () => {
    for (const raw of ['{','[]','{"version":"2"}','{"version":2,"preferences":[]}']) {
      assert.deepEqual(inspectPreferences(raw),{state:'unreadable',preferences:defaults});
    }
  });
}
