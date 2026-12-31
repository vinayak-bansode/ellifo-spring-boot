/* Run with node --test scripts/test-online-tests.cjs.
   Exercises the real page script with successful API responses and DOM controls. */
const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');

class Element {
  constructor(text = '', value = '') {
    this.textContent = text;
    this.value = value;
    this.children = [];
    this.style = {};
    this.dataset = {};
    this.listeners = {};
    this.hidden = false;
    this.classList = { add() {}, toggle() {} };
  }
  append(...children) { this.children.push(...children); }
  prepend(...children) { this.children.unshift(...children); }
  replaceChildren(...children) { this.children = children; }
  add(child) { this.append(child); }
  setAttribute() {}
  addEventListener(name, handler) { this.listeners[name] = handler; }
  querySelector() { return new Element(); }
  querySelectorAll() { return []; }
  get innerHTML() { return this.html || ''; }
  set innerHTML(value) { this.html = value; this.children = []; }
}

const records = [
  { id: 1, title: 'English Revision', standard_id: 10, subject_id: 20,
    status: 'ACTIVE', duration_minutes: 30, total_marks: 10, question_count: 2,
    submitted_count: 3, total_students: 12, public_token: 'test-token' },
  { id: 2, title: 'Maths Practice', standard_id: 11, subject_id: 21,
    status: 'DRAFT', OnlineTestQuestions: [{ marks: 5 }], question_count: 1 },
];

async function loadPage(data = records) {
  const source = fs.readFileSync('src/main/app/online-tests/online-tests.js', 'utf8');
  const controls = new Map();
  const control = selector => {
    if (!controls.has(selector)) controls.set(selector, new Element());
    return controls.get(selector);
  };
  control('[data-module-page-size]').value = '10';
  control('[data-test-status-filter]').value = 'all';
  const page = new Element(); page.querySelector = control;
  const results = new Element();
  const apiCalls = [];
  const document = {
    querySelector: selector => selector.startsWith('[data-page-path=') ? page
      : selector === '[data-test-results-dialog]' ? results : null,
    querySelectorAll: () => [],
    createElement: () => new Element(),
    addEventListener() {},
    documentElement: new Element(),
  };
  vm.runInNewContext(source, {
    document, Option: Element,
    window: { EllifoPermissions: { can: () => true, guard() {} },
      addEventListener() {}, setTimeout() {} },
    fetch: async url => {
      apiCalls.push(url);
      const response = url === '/api/standards/list'
        ? [{ id: 10, class_name: '10', section: 'A' }, { id: 11, class_name: '11', section: 'B' }]
        : url === '/api/subjects/list'
          ? [{ id: 20, standard_id: 10, name: 'English' }, { id: 21, standard_id: 11, name: 'Maths' }]
          : data;
      return { ok: true, json: async () => ({ success: true, data: response }) };
    },
  }, { filename: 'online-tests.js' });
  await new Promise(resolve => setImmediate(resolve));
  return { control, apiCalls };
}

test('successful API response renders tests and summary without an error', async () => {
  const { control, apiCalls } = await loadPage();
  assert.ok(apiCalls.includes('/api/online-tests/list'));
  assert.equal(control('[data-module-body]').children.length, 2);
  assert.equal(control('[data-online-test-summary]').children.length, 4);
  assert.equal(control('[data-module-loading]').hidden, true);
  assert.equal(control('[data-module-data-view]').hidden, false);
  assert.equal(control('[data-module-feedback]').textContent, '');
});

test('search, class, subject and status filters use the returned records', async () => {
  for (const [selector, value, event] of [
    ['[data-module-search]', 'English', 'input'],
    ['[data-test-class-filter]', '10', 'change'],
    ['[data-test-subject-filter]', '20', 'input'],
    ['[data-test-status-filter]', 'ACTIVE', 'input'],
  ]) {
    const { control } = await loadPage();
    control(selector).value = value;
    control(selector).listeners[event]();
    assert.equal(control('[data-module-body]').children.length, 1, selector);
    assert.equal(control('[data-module-page-label]').textContent, 'Page 1 of 1');
  }
});

test('empty API response shows the empty state and hides pagination', async () => {
  const { control } = await loadPage([]);
  assert.equal(control('[data-module-body]').children.length, 0);
  assert.equal(control('[data-module-empty]').hidden, false);
  assert.equal(control('[data-module-pagination]').hidden, true);
  assert.equal(control('[data-module-loading]').hidden, true);
  assert.equal(control('[data-module-feedback]').textContent, '');
});
