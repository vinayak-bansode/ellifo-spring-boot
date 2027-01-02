const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

class Element {
  constructor() { this.dataset = {}; this.children = []; this.events = {}; this.value = ''; this.attributes = {}; }
  addEventListener(event, listener) { this.events[event] = listener; }
  setAttribute(key, value) { this.attributes[key] = value; }
  append(...children) { this.children.push(...children); }
  replaceChildren(...children) { this.children = children; }
}
const roster = [
  { id: 1, first_name: 'Alice', last_name: 'Student', roll_number: 'A1', enrolled: true },
  { id: 2, first_name: 'Bob', last_name: 'Student', roll_number: 'B2', enrolled: false },
];
const tick = () => new Promise(resolve => setImmediate(resolve));
async function fixture(handler) {
  const nodes = new Map();
  const node = selector => { if (!nodes.has(selector)) nodes.set(selector, new Element()); return nodes.get(selector); };
  const buttons = [new Element(), new Element()];
  buttons.forEach((button, i) => { button.dataset = { id: String(i + 10), name: `Subject ${i + 10}` }; });
  const root = { querySelector: node, querySelectorAll: () => buttons };
  const requests = [], unload = {}, messages = [];
  vm.runInNewContext(fs.readFileSync(path.join(__dirname, '../../main/app/classes/class-electives.js'), 'utf8'), {
    document: { querySelector: () => root, createElement: () => new Element() },
    window: { confirm: () => true, showToast: message => messages.push(message),
      addEventListener: (event, listener) => { unload[event] = listener; } },
    fetch: async (url, options) => {
      requests.push({ url, options });
      if (handler) {
        const response = await handler(url, options);
        if (response) return response;
      }
      return { ok: true, json: async () => ({ success: true, data: { students: roster } }) };
    },
  });
  await tick();
  return { node, buttons, requests, messages, unload };
}
const selector = name => `[data-class-elective-${name}]`;

test('loads the selected subject roster and saves selections while searching', async () => {
  const { node, requests, messages } = await fixture();
  assert.equal(node(selector('title')).textContent, 'Subject 10');
  assert.equal(node(selector('status')).textContent, '1 of 2 students selected');
  const search = node(selector('search')); search.value = 'B2'; search.events.input();
  const list = node(selector('list'));
  assert.equal(list.children.length, 1);
  const checkbox = list.children[0].children[0].children[0];
  checkbox.checked = true; checkbox.events.change();
  await node(selector('save')).events.click();
  const saved = requests.find(request => request.options.method === 'PUT');
  assert.deepEqual(JSON.parse(saved.options.body), { student_ids: [1, 2] });
  assert.equal(node(selector('save')).disabled, true);
  assert.equal(messages.length, 1);
});

test('select all operates only on the visible students', async () => {
  const { node, requests } = await fixture();
  const search = node(selector('search')); search.value = 'Alice'; search.events.input();
  const all = node(selector('all')); all.checked = false; all.events.change();
  await node(selector('save')).events.click();
  assert.deepEqual(JSON.parse(requests.at(-1).options.body), { student_ids: [] });
});

test('failed roster loads disable saving and can be retried', async () => {
  let fail = true;
  const { node, buttons } = await fixture(() => fail
    ? { ok: false, json: async () => ({ message: 'Roster unavailable' }) } : null);
  assert.equal(node(selector('save')).disabled, true);
  assert.equal(node(selector('error')).textContent, 'Roster unavailable');
  fail = false; await buttons[0].events.click();
  assert.equal(node(selector('status')).textContent, '1 of 2 students selected');
});

test('a late response from the previous subject cannot replace the new roster', async () => {
  let resolveFirst;
  const { node, buttons } = await fixture(url => url.includes('/10/')
    ? new Promise(resolve => { resolveFirst = resolve; })
    : { ok: true, json: async () => ({ data: { students: [] } }) });
  await buttons[1].events.click();
  resolveFirst({ ok: true, json: async () => ({ data: { students: roster } }) });
  await tick();
  assert.equal(node(selector('title')).textContent, 'Subject 11');
  assert.equal(node(selector('status')).textContent, '0 of 0 students selected');
});
