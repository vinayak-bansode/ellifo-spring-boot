const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

function fixture(classId = '13') {
  const events = {}, fields = {};
  for (const name of ['id', 'standardId', 'name', 'code', 'description']) fields[name] = { value: '', dispatchEvent() {} };
  const elective = { checked: false }, active = { value: 'true' }, submit = { textContent: 'Create Subject' };
  const title = {}, requests = [];
  let opened = false, reloaded = false;
  const form = {
    elements: fields, reset() { Object.values(fields).forEach(field => { field.value = ''; }); },
    addEventListener(event, callback) { events[event] = callback; },
    querySelector(selector) { return selector === '[data-elective-toggle]' ? elective : selector === '[data-active-value]' ? active : submit; },
  };
  const dialog = { dataset: { defaultClassId: classId }, querySelectorAll: () => [],
    querySelector: selector => selector === '[data-dialog-title]' ? title : submit,
    showModal() { opened = true; }, close() { opened = false; },
  };
  const button = { addEventListener(event, callback) { this[event] = callback; } };
  vm.runInNewContext(fs.readFileSync(path.join(__dirname, '../../main/app/static/assets/shared/subject-dialog.js'), 'utf8'), {
    document: {
      querySelector: selector => selector === '[data-subject-dialog]' ? dialog : form,
      querySelectorAll: selector => selector === '[data-open-subject-form]' ? [button] : [],
    },
    window: { showToast() {}, location: { reload() { reloaded = true; } } }, Event: class {},
    fetch: async (url, options) => { requests.push({ url, options }); return { ok: true, json: async () => ({ success: true }) }; },
  });
  return { button, fields, elective, events, requests, opened: () => opened, reloaded: () => reloaded };
}

test('shared Add Subject dialog preselects the current class', () => {
  const f = fixture(); f.button.click();
  assert.equal(f.opened(), true);
  assert.equal(f.fields.standardId.value, '13');
  assert.equal(f.fields.id.value, '');
});

test('shared dialog creates a subject with its full fields and current class', async () => {
  const f = fixture(); f.button.click();
  f.fields.name.value = ' Art '; f.fields.code.value = 'ART';
  f.fields.description.value = 'Drawing'; f.elective.checked = true;
  await f.events.submit({ preventDefault() {} });
  assert.equal(f.requests[0].url, '/subjects/create');
  assert.equal(f.requests[0].options.method, 'POST');
  assert.deepEqual(JSON.parse(f.requests[0].options.body), {
    standard_id: 13, name: 'Art', code: 'ART', description: 'Drawing', is_elective: true, is_active: true,
  });
  assert.equal(f.opened(), false);
  assert.equal(f.reloaded(), true);
});
