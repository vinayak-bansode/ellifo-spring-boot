const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');

function fixture(grants = {}) {
  const events = {};
  let mutation;
  const document = {
    head: { append() {} }, documentElement: {},
    createElement: () => ({}), querySelectorAll: () => [],
    addEventListener: (name, callback) => { events[name] = callback; },
  };
  const context = {
    document, window: { ellifoAccess: { grants, student: true, restricted: true } },
    MutationObserver: class {
      constructor(callback) { mutation = callback; }
      observe() {}
    },
  };
  vm.runInNewContext(fs.readFileSync(path.join(__dirname,
    '../../main/app/static/assets/shared/permissions.js'), 'utf8'), context);
  const node = () => {
    const classes = new Set();
    return {
      dataset: {}, disabled: false, attributes: {},
      classList: {
        contains: value => classes.has(value),
        toggle: (value, enabled) => enabled ? classes.add(value) : classes.delete(value),
      },
      matches() { return this.dataset.permission !== undefined; },
      closest() { return this.dataset.permission !== undefined ? this : null; },
      querySelectorAll: () => [],
      setAttribute(name, value) { this.attributes[name] = value; },
    };
  };
  return { permissions: context.window.EllifoPermissions, node, events,
    mutate: records => mutation(records) };
}

test('missing grants deny controls and explicit alternatives allow read/write variants', () => {
  const { permissions, node } = fixture({ ADD_HOMEWORK: true, SUBMIT_HOMEWORK: true });
  const edit = permissions.guard(node(), 'EDIT_HOMEWORK');
  assert.equal(edit.disabled, true);
  assert.equal(edit.classList.contains('permission-denied'), true);
  const create = permissions.guard(node(), 'ADD_HOMEWORK|EDIT_HOMEWORK');
  assert.equal(create.disabled, false);
  assert.equal(create.classList.contains('permission-denied'), false);
  assert.equal(permissions.guard(node(), 'SUBMIT_HOMEWORK').disabled, false);
});

test('new rows and page scripts replacing a button class cannot reveal denied actions', () => {
  const { node, mutate } = fixture();
  const edit = node(); edit.dataset.permission = 'EDIT_HOMEWORK';
  mutate([{ type: 'childList', addedNodes: [edit] }]);
  assert.equal(edit.classList.contains('permission-denied'), true);
  edit.classList.toggle('permission-denied', false);
  edit.disabled = false;
  mutate([{ type: 'attributes', target: edit }]);
  assert.equal(edit.classList.contains('permission-denied'), true);
  assert.equal(edit.disabled, true);
});

test('capture handlers block denied clicks and form submissions', () => {
  const { permissions, node, events } = fixture();
  const control = permissions.guard(node(), 'DELETE_HOMEWORK');
  for (const type of ['click', 'submit']) {
    let prevented = false, stopped = false;
    events[type]({ target: control, preventDefault() { prevented = true; },
      stopImmediatePropagation() { stopped = true; } });
    assert.equal(prevented, true);
    assert.equal(stopped, true);
  }
});
