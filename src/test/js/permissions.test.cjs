const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');

function fixture(grants = {}, navigation = []) {
  const events = {}, listeners = {};
  let mutation;
  const document = {
    head: { append() {} }, documentElement: {},
    createElement: () => ({}), querySelectorAll: () => [],
    addEventListener: (name, callback) => {
      (listeners[name] ||= []).push(callback);
      events[name] = event => { for (const listener of listeners[name]) listener(event); };
    },
  };
  const context = {
    document, URL, window: { ellifoAccess: { grants, navigation, student: true, restricted: true },
      location: { href: 'https://school.test/students', origin: 'https://school.test',
        pathname: '/students', search: '', assign() {} } },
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
      closest(selector) { return selector === '[data-permission]' && this.dataset.permission !== undefined ? this : null; },
      querySelectorAll: () => [],
      setAttribute(name, value) { this.attributes[name] = value; },
    };
  };
  return { permissions: context.window.EllifoPermissions, window: context.window, node, events,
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

test('denied tab clicks stay on the page and show an error toast, including nested targets', () => {
  const { window, events } = fixture();
  const messages = [];
  window.showToast = (...args) => messages.push(args);
  const link = { dataset: { navigationDenied: 'true' } };
  for (const type of ['click', 'auxclick']) {
    let prevented = false, stopped = false;
    events[type]({
      target: { closest: selector => selector === 'a[data-navigation-denied="true"]' ? link : null },
      preventDefault() { prevented = true; },
      stopImmediatePropagation() { stopped = true; },
    });
    assert.equal(prevented, true);
    assert.equal(stopped, true);
  }
  assert.deepEqual(messages, [
    ['You do not have access to this page.', 'error'],
    ['You do not have access to this page.', 'error'],
  ]);
});

test('allowed navigation continues without a toast', () => {
  const { window, events } = fixture();
  window.showToast = () => assert.fail('Allowed links must not show an error');
  events.click({
    target: { closest: () => null },
    preventDefault() { assert.fail('Allowed links must navigate'); },
    stopImmediatePropagation() { assert.fail('Allowed clicks must propagate'); },
  });
});

test('local navigation rules keep the current page on a permission failure', async () => {
  const { window } = fixture({}, [{
    pattern: '^/lesson-plans/form$',
    denial: null,
    editDenial: 'You do not have permission to change these records.',
  }]);
  const messages = [];
  window.showToast = (...args) => messages.push(args);
  window.location.assign = () => assert.fail('A denied page must not open');
  window.fetch = () => assert.fail('Local permission decisions must not fetch');
  assert.equal(await window.ellifoNavigate('/lesson-plans/form?id=7'), false);
  assert.deepEqual(messages, [['You do not have permission to change these records.', 'error']]);
});

test('allowed scripted navigation opens the requested page without a fetch', async () => {
  const { window } = fixture({}, [{
    pattern: '^/transport/routes/form$',
    denial: null,
    editDenial: null,
  }]);
  const locations = [];
  window.fetch = () => assert.fail('Allowed local navigation must not fetch');
  window.location.assign = href => locations.push(href);
  assert.equal(await window.ellifoNavigate('/transport/routes/form?id=3'), true);
  assert.deepEqual(locations, ['https://school.test/transport/routes/form?id=3']);
});

test('normal denied rules use the access toast and unknown routes remain server-authoritative', async () => {
  const { window } = fixture({}, [{
    pattern: '^/students$',
    denial: 'You do not have access to this page.',
    editDenial: 'You do not have access to this page.',
  }]);
  const messages = [], locations = [];
  window.showToast = (...args) => messages.push(args);
  window.location.assign = href => locations.push(href);
  assert.equal(await window.ellifoNavigate('/students'), false);
  assert.deepEqual(messages, [['You do not have access to this page.', 'error']]);
  assert.equal(await window.ellifoNavigate('/unknown-page'), true);
  assert.deepEqual(locations, ['https://school.test/unknown-page']);
});

test('delegated navigation guards links added by any module', async () => {
  const { window, events } = fixture();
  const locations = [];
  window.fetch = () => assert.fail('Delegated navigation must not fetch');
  window.location.assign = href => locations.push(href);
  const link = { hasAttribute: () => false, getAttribute: () => '/fee/assign', target: '' };
  let prevented = false;
  events.click({ button: 0,
    target: { closest: selector => selector === 'a[href]' ? link : null },
    preventDefault() { prevented = true; },
  });
  assert.equal(prevented, true);
  await new Promise(resolve => setImmediate(resolve));
  assert.deepEqual(locations, ['https://school.test/fee/assign']);
});

test('download and external URLs bypass the page permission check', async () => {
  const { window } = fixture();
  const locations = [];
  window.fetch = () => assert.fail('Downloads and external URLs must not be checked as pages');
  window.location.assign = href => locations.push(href);
  for (const href of ['/api/fee/export', '/reports/download/attendance?class=2', 'https://example.com/']) {
    assert.equal(await window.ellifoNavigate(href), true);
  }
  assert.equal(locations.length, 3);
});
