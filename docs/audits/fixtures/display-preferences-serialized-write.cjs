/* SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors */
/* SPDX-License-Identifier: EUPL-1.2 */
'use strict';

// Standalone model: a mock adapter receives ordinary appearance preferences.
// No actual storage, DOM, application integration or background retry.
function createAppearanceQueue(write) {
  const allowed = {
    theme: ['system', 'light', 'dark'],
    textSize: ['standard', 'large'],
    motion: ['system', 'reduced'],
  };
  let current = {theme: 'system', textSize: 'standard', motion: 'system'};
  let version = 0, saved = 0, inFlight = null;

  function change(field, value) {
    if (!Object.hasOwn(allowed, field) || !allowed[field].includes(value)) return false;
    if (current[field] === value) return false;
    current = {...current, [field]: value};
    version++;
    return true;
  }

  function save() {
    if (inFlight !== null) return inFlight;
    inFlight = Promise.resolve().then(async () => {
      try {
        while (saved !== version) {
          const attempt = version;
          await write({...current});
          saved = attempt;
        }
        return true;
      } catch {
        return false;
      } finally {
        inFlight = null;
      }
    });
    return inFlight;
  }

  return {change, save, state: () => ({preferences: {...current}, pending: saved !== version})};
}

module.exports = {createAppearanceQueue};

if (require.main === module) {
  const assert = require('node:assert/strict');
  const test = require('node:test');
  const round = () => new Promise(resolve => setImmediate(resolve));

  function adapter() {
    const calls = [];
    let active = 0, peak = 0;
    const write = value => new Promise((resolve, reject) => {
      peak = Math.max(peak, ++active);
      calls.push({value, finish(ok = true) {
        active--;
        if (ok) resolve(); else reject(new Error('fixture'));
      }});
    });
    return {calls, write, peak: () => peak};
  }

  test('an outstanding save finishes before the latest combined settings are written', async () => {
    const a = adapter(), model = createAppearanceQueue(a.write);
    model.change('theme', 'dark');
    const first = model.save();
    await round();
    model.change('textSize', 'large');
    model.change('motion', 'reduced');
    assert.equal(model.save(), first);
    assert.equal(a.calls.length, 1);
    assert.equal(a.calls[0].value.textSize, 'standard');
    a.calls[0].finish();
    await round();
    assert.equal(model.state().pending, true);
    assert.deepEqual(a.calls[1].value, {theme:'dark', textSize:'large', motion:'reduced'});
    a.calls[1].finish();
    assert.equal(await first, true);
    assert.equal(model.state().pending, false);
    assert.equal(a.peak(), 1);
  });

  test('failure leaves the latest selection pending until the next explicit save', async () => {
    const a = adapter(), model = createAppearanceQueue(a.write);
    model.change('theme', 'dark');
    const first = model.save();
    await round();
    model.change('theme', 'light');
    a.calls[0].finish(false);
    assert.equal(await first, false);
    await round();
    assert.equal(a.calls.length, 1);
    assert.equal(model.state().pending, true);
    const retry = model.save();
    await round();
    assert.equal(a.calls[1].value.theme, 'light');
    a.calls[1].finish();
    assert.equal(await retry, true);
    assert.equal(model.state().pending, false);
  });

  test('no writes occur for the default state or an unchanged or unknown setting', async () => {
    const a = adapter(), model = createAppearanceQueue(a.write);
    assert.equal(model.change('theme', 'system'), false);
    assert.equal(model.change('fontFamily', 'other'), false);
    assert.equal(await model.save(), true);
    assert.equal(a.calls.length, 0);
  });
}
