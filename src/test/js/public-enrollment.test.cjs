const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
class Element {
  constructor(tag = 'div') { this.tag = tag; this.children = []; this.events = {}; this.dataset = {}; this.hidden = true; this.value = ''; this.attributes = {}; }
  append(...children) { this.children.push(...children); }
  replaceChildren(...children) { this.children = children; }
  addEventListener(event, callback) { this.events[event] = callback; }
  setAttribute(key, value) { this.attributes[key] = value; }
  focus() { this.focused = true; }
  reportValidity() { return true; }
}
const tick = () => new Promise(resolve => setImmediate(resolve));
async function fixture(fields, options = {}) {
  const nodes = new Map();
  const node = id => { if (!nodes.has(id)) nodes.set(id, new Element()); return nodes.get(id); };
  node('form-root').dataset = { formType: options.kind || 'enquiry', publicToken: 'school-token' };
  node('public-form-submit').textContent = 'Submit enquiry';
  const requests = [];
  const document = { getElementById: node, createElement: tag => new Element(tag) };
  vm.runInNewContext(fs.readFileSync(path.join(__dirname,
    '../../main/resources/static/assets/public/enrollment-form.js'), 'utf8'), {
    document, URL, window: { location: { origin: 'https://school.test' } },
    fetch: async (url, request = {}) => {
      requests.push({ url, request });
      if (request.method === 'POST' && options.post) return options.post();
      return { ok: true, json: async () => ({ success: true, data: {
        organization: { name: 'Example School', logo_url: '/api/organizations/assets/logo/school.png' }, fields,
      } }) };
    },
  });
  await tick();
  const all = el => [el, ...el.children.flatMap(all)];
  return { node, document, requests, controls: () => all(node('public-form-sections')).filter(el => el.name) };
}
const baseFields = [
  { name: 'first_name', label: 'First Name', required: true, type: 'text' },
  { name: 'phone', label: 'Phone', required: true, type: 'tel' },
];

test('brands the form and renders only enabled configured fields with correct controls', async () => {
  const f = await fixture([...baseFields,
    { name: 'gender', type: 'select', required: true },
    { name: 'date_of_birth', type: 'date' },
    { name: 'private_field', enabled: false },
  ], { kind: 'admission' });
  assert.equal(f.node('school-name').textContent, 'Example School');
  assert.equal(f.document.title, 'Admission form · Example School');
  assert.equal(f.node('school-logo').src, '/public/school/school-token/logo');
  f.node('school-logo').events.load();
  assert.equal(f.node('school-initial').hidden, true);
  assert.equal(f.node('public-form').hidden, false);
  const controls = f.controls();
  assert.equal(controls.some(control => control.name === 'private_field'), false);
  assert.equal(controls.find(control => control.name === 'date_of_birth').type, 'date');
  const gender = controls.find(control => control.name === 'gender');
  assert.equal(gender.tag, 'select');
  assert.deepEqual(gender.children.map(option => option.value), ['', 'MALE', 'FEMALE', 'OTHER']);
});

test('submits boolean and numeric values and prevents duplicate submissions', async () => {
  let finish;
  const f = await fixture([...baseFields, { name: 'rte_admission', type: 'boolean' }, { name: 'annual_family_income', type: 'number' }], {
    post: () => new Promise(resolve => { finish = resolve; }),
  });
  f.controls().forEach(control => { control.value = control.name === 'rte_admission' ? 'false' : control.name === 'annual_family_income' ? '12000' : 'Example'; });
  const event = { preventDefault() {} };
  const first = f.node('public-form').events.submit(event);
  await f.node('public-form').events.submit(event);
  assert.equal(f.requests.filter(request => request.request.method === 'POST').length, 1);
  const body = JSON.parse(f.requests.at(-1).request.body);
  assert.equal(body.rte_admission, false);
  assert.equal(body.annual_family_income, 12000);
  finish({ ok: true, json: async () => ({ success: true }) }); await first;
  assert.equal(f.node('public-form').hidden, true);
  assert.equal(f.node('public-form-success').hidden, false);
});

test('submission errors keep the form available for correction and retry', async () => {
  const f = await fixture(baseFields, { post: () => ({ ok: false, json: async () => ({ message: 'Phone is required.' }) }) });
  await f.node('public-form').events.submit({ preventDefault() {} });
  assert.equal(f.node('message').textContent, 'Phone is required.');
  assert.equal(f.node('public-form').hidden, false);
  assert.equal(f.node('public-form-submit').disabled, false);
});

test('does not reconstruct disabled fields when no configured fields are enabled', async () => {
  const f = await fixture([{ name: 'first_name', enabled: false }]);
  assert.equal(f.node('public-form').hidden, true);
  assert.match(f.node('message').textContent, /no available fields/);
  assert.equal(f.controls().length, 0);
});
