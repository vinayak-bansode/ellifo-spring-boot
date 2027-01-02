const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

function fixture(search = '') {
  const nodes = new Map();
  const make = (dataset = {}) => {
    const classes = new Set();
    return { dataset, events: {}, attrs: {}, hidden: false,
      classList: { toggle(key, enabled) { if (enabled) classes.add(key); else classes.delete(key); },
        remove(key) { classes.delete(key); }, contains: key => classes.has(key) },
      addEventListener(event, callback) { this.events[event] = callback; },
      setAttribute(key, value) { this.attrs[key] = value; }, removeAttribute(key) { delete this.attrs[key]; },
      click() { this.events.click?.({ button: 0, preventDefault() {} }); },
      querySelector: () => null,
    };
  };
  const tabs = ['subjects', 'students', 'add-student'].map(tab => make({ classTab: tab }));
  const panels = tabs.map(tab => make({ classPanel: tab.dataset.classTab }));
  const sides = tabs.map(tab => make({ classSideTab: tab.dataset.classTab }));
  const workspace = make(), card = make();
  workspace.querySelectorAll = () => tabs;
  card.querySelectorAll = () => panels;
  card.closest = () => workspace;
  tabs.forEach(tab => { tab.closest = selector => selector === '.class-card' ? null : workspace; });
  const document = { addEventListener() {},
    querySelector(selector) {
      if (selector === '.class-detail-page') return workspace;
      if (selector === '.class-detail-card') return card;
      return nodes.get(selector) || null;
    },
    querySelectorAll(selector) {
      return selector === '.class-card' ? [card] : selector === '[data-class-tab]' ? tabs
        : selector === '[data-class-side-tab]' ? sides : [];
    },
  };
  const location = { href: `https://school.ellifo.com/classes/13${search}`, search };
  const history = { replaceState(_state, _unused, url) { location.href = String(url); } };
  vm.runInNewContext(fs.readFileSync(path.join(__dirname, '../../main/app/classes/classes.js'), 'utf8'), {
    document, window: { location, history, addEventListener() {} }, URL, URLSearchParams,
  });
  return { tabs, panels, sides, location };
}

test('page sidebar buttons outside the content card activate only their matching panel', () => {
  const { tabs, panels, sides, location } = fixture();
  tabs[1].click();
  assert.deepEqual(panels.map(panel => panel.hidden), [true, false, true]);
  assert.equal(tabs[1].attrs['aria-current'], 'page');
  assert.match(location.href, /tab=students/);
});

test('deep links and unknown tabs initialize a consistent active section', () => {
  const deep = fixture('?tab=students');
  assert.deepEqual(deep.panels.map(panel => panel.hidden), [true, false, true]);
  const fallback = fixture('?tab=unknown');
  assert.deepEqual(fallback.panels.map(panel => panel.hidden), [false, true, true]);
});
