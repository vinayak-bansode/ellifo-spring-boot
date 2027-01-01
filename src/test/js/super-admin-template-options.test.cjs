const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const source = fs.readFileSync(path.join(__dirname,
  '../../main/resources/static/super-admin/panel/panel.js'), 'utf8');
const loader = source.slice(source.indexOf('async function loadTemplateOptions('),
  source.indexOf('\nasync function loadTemplates('));

function setup(response) {
  const elements = {};
  const messages = [];
  const context = vm.createContext({
    tplOptions: null,
    apiFetch: async () => response,
    esc: value => String(value),
    toast: message => messages.push(message),
    document: { getElementById: id => elements[id] ||= { value: '', innerHTML: '' } }
  });
  vm.runInContext(loader, context);
  return { context, elements, messages };
}

test('loads types, schools and files from the API data envelope', async () => {
  const options = {
    types: [{ type: 'REPORT_CARD', label: 'Report Card' }],
    organizations: [{ id: 5, name: 'Example School' }],
    files: { REPORT_CARD: ['design-one'] }
  };
  const { context, elements, messages } = setup({ success: true, data: options });
  assert.equal(await context.loadTemplateOptions(), options);
  assert.match(elements['tpl-type-filter'].innerHTML, /Report Card/);
  assert.match(elements['tpl-organization'].innerHTML, /Example School/);
  assert.equal(context.tplOptions.files.REPORT_CARD[0], 'design-one');
  assert.equal(messages.length, 0);
});

test('an invalid options response reports an error without caching it or throwing', async () => {
  for (const response of [null, { success: false, message: 'Unavailable' },
    { success: true, data: null }, { success: true, data: {} }]) {
    const { context, messages } = setup(response);
    assert.equal(await context.loadTemplateOptions(), null);
    assert.equal(context.tplOptions, null);
    assert.equal(messages.length, 1);
  }
});
