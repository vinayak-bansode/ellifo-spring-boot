const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

async function fixture(type, token = 'school-token') {
  const nodes = new Map();
  const node = selector => {
    if (!nodes.has(selector)) nodes.set(selector, {
      hidden: true, disabled: true, value: '', events: {},
      addEventListener(event, listener) { this.events[event] = listener; },
      querySelectorAll: () => [], replaceChildren() {}, append() {},
    });
    return nodes.get(selector);
  };
  const page = { dataset: { configType: type }, querySelector: node };
  let copied;
  vm.runInNewContext(fs.readFileSync(path.join(__dirname,
    '../../main/app/enrollment/form-configuration.js'), 'utf8'), {
    URL,
    document: { querySelector: () => page, createElement: () => ({}) },
    window: { location: { origin: 'https://school.ellifo.com' } },
    navigator: { clipboard: { async writeText(value) { copied = value; } } },
    fetch: async url => ({ ok: true, json: async () => ({ success: true,
      data: url.endsWith('public-token') ? { public_token: token } : [] }) }),
  });
  await new Promise(resolve => setImmediate(resolve));
  return { node, copied: () => copied };
}

for (const [type, singular] of [['admissions', 'admission'], ['enquiries', 'enquiry']]) {
  test(`${type} configuration shows and copies the public form URL`, async () => {
    const { node, copied } = await fixture(type);
    const expected = `https://school.ellifo.com/public/${singular}/school-token/form`;
    assert.equal(node('[data-public-form-url]').value, expected);
    assert.equal(node('[data-public-form-open]').href, expected);
    assert.equal(node('[data-public-form-open]').hidden, false);
    assert.equal(node('[data-public-form-copy]').disabled, false);
    await node('[data-public-form-copy]').events.click();
    assert.equal(copied(), expected);
  });
}

test('missing token leaves sharing disabled and shows an error', async () => {
  const { node } = await fixture('enquiries', null);
  assert.equal(node('[data-public-form-open]').hidden, true);
  assert.equal(node('[data-public-form-copy]').disabled, true);
  assert.equal(node('[data-public-form-status]').textContent, 'Public form link is unavailable.');
});
