const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');

function selectSchool(href, slug, suffix) {
  let change, destination;
  const select = {
    dataset: { tenantDomainSuffix: suffix },
    selectedOptions: [{ dataset: { schoolSlug: slug } }],
    addEventListener(event, callback) { if (event === 'change') change = callback; },
  };
  const document = {
    querySelectorAll: selector => selector === '[data-school-selector]' ? [select] : [],
    querySelector: () => null, getElementById: () => null,
    addEventListener() {}, readyState: 'loading', body: {},
  };
  vm.runInNewContext(fs.readFileSync(path.join(__dirname,
    '../../main/app/static/assets/shared/product.js'), 'utf8'), {
    document, URL,
    window: { location: { href, pathname: '/login', assign(url) { destination = url; } },
      addEventListener() {} },
    MutationObserver: class { observe() {} },
  });
  change();
  return destination;
}

test('school selection opens the school login on the production domain', () => {
  assert.equal(selectSchool('https://app.ellifo.com/login?old=1#form', 'model-school', 'ellifo.com'),
    'https://model-school.ellifo.com/login');
});

test('school selection preserves the local protocol and port', () => {
  assert.equal(selectSchool('http://app.localhost:8080/product/login', 'model-school', 'localhost'),
    'http://model-school.localhost:8080/login');
});

test('placeholder and missing or invalid slugs do not navigate', () => {
  for (const slug of [undefined, '', 'school.other', 'https://other.test']) {
    assert.equal(selectSchool('https://app.ellifo.com/login', slug, 'ellifo.com'), undefined);
  }
});
