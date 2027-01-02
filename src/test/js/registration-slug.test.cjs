const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');

function registration() {
  const listeners = {};
  const slug = { value: '', dataset: {}, addEventListener(type, fn) { listeners.slug = fn; } };
  const name = { value: '', addEventListener(type, fn) { listeners.name = fn; } };
  const preview = { textContent: '' };
  const document = {
    querySelectorAll: () => [],
    querySelector(selector) {
      if (selector === 'input[name="organizationSlug"]') return slug;
      if (selector === 'input[name="organizationName"]') return name;
      if (selector === '[data-tenant-preview]') return preview;
      return null;
    },
    getElementById: () => null, addEventListener() {}, readyState: 'loading', body: {},
  };
  vm.runInNewContext(fs.readFileSync(path.join(__dirname,
    '../../main/app/static/assets/shared/product.js'), 'utf8'), {
    document, window: { location: { pathname: '/register' }, addEventListener() {} },
    MutationObserver: class { observe() {} },
  });
  return { slug, name, preview, listeners };
}

test('registration suggests short initials and ignores connecting words', () => {
  const form = registration();
  for (const [name, expected] of [
    ['Akshata public school and college', 'apsc'],
    ['Success coaching classes', 'scc'], ['Correo Argentino', 'ca'],
    ['Springfield Academy', 'sa'], ['Cotham', 'cotham'],
    ['Longschoolname', 'longsc'], ['The Academy', 'academ'],
    ['Alpha Beta Charlie Delta Echo Foxtrot Golf', 'abcdef'],
  ]) {
    form.name.value = name;
    form.listeners.name();
    assert.equal(form.slug.value, expected);
    assert.ok(form.slug.value.length >= 2 && form.slug.value.length <= 6);
    assert.equal(form.preview.textContent, `${expected}.localhost`);
  }
});

test('editing the institution name preserves a manually chosen code', () => {
  const form = registration();
  form.slug.value = 'aps2';
  form.listeners.slug();
  form.name.value = 'Changed School';
  form.listeners.name();
  assert.equal(form.slug.value, 'aps2');
});

test('registration input enforces the 2–6 character school code rule', () => {
  const html = fs.readFileSync(path.join(__dirname, '../../main/app/auth/register.html'), 'utf8');
  const input = html.match(/<input name="organizationSlug"[^>]+>/)[0];
  assert.match(input, /minlength="2"/);
  assert.match(input, /maxlength="6"/);
  const pattern = new RegExp(`^(?:${input.match(/pattern="([^"]+)"/)[1]})$`, 'v');
  for (const code of ['ca', 'apsc', 'abc123', 'ab-cd']) assert.ok(pattern.test(code), code);
  for (const code of ['', 'a', 'abcdefg', '-ab', 'ab-', 'a b', 'AB']) assert.ok(!pattern.test(code), code);
});
