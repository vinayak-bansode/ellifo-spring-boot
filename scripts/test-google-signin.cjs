const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const product = fs.readFileSync('src/main/app/static/assets/shared/product.js', 'utf8');
const loginScript = product.slice(product.indexOf('  const googleButton ='), product.indexOf('  const sidebar ='));
const callbackScript = fs.readFileSync('src/main/app/static/assets/auth/google-callback.js', 'utf8');

function login({ blocked = false, client = 'configured-client', origin = 'https://school.ellifo.com' } = {}) {
  const clicks = {}, listeners = {}, requests = [], sessions = [], alerts = [];
  const button = { addEventListener: (name, fn) => clicks[name] = fn };
  const popup = { close() {} };
  let opened;
  const context = {
    document: { querySelector(selector) {
      if (selector === '[data-google-signin]') return button;
      if (selector.includes('google-client-id')) return { content: client };
      if (selector.includes('google-redirect-uri')) return { content: 'https://app.ellifo.com/auth.html' };
    } },
    loginForm: { dataset: { googleApiUrl: '/api/auth/signinwithgoogle' }, elements: { organizationId: { value: '7' } } },
    location: { origin }, crypto: { randomUUID: () => 'random-nonce' }, URL, URLSearchParams,
    window: {
      open(url) { opened = new URL(url); return blocked ? null : popup; },
      addEventListener: (name, fn) => listeners[name] = fn,
      removeEventListener: name => delete listeners[name],
    },
    showAlert: (_, text) => alerts.push(text),
    requestJson: async (url, data) => { requests.push({ url, data }); return { token: 'session-fixture' }; },
    establishSession: async (...args) => sessions.push(args),
  };
  vm.runInNewContext(loginScript, context);
  clicks.click();
  return { listeners, popup, requests, sessions, alerts, opened };
}

test('OAuth uses configured client/redirect and binds state to the initiating origin', () => {
  const flow = login();
  assert.equal(flow.opened.searchParams.get('client_id'), 'configured-client');
  assert.equal(flow.opened.searchParams.get('redirect_uri'), 'https://app.ellifo.com/auth.html');
  assert.equal(JSON.parse(flow.opened.searchParams.get('state')).origin, 'https://school.ellifo.com');
});

test('valid callback exchanges matching token fields and establishes the school session', async () => {
  const flow = login();
  await flow.listeners.message({ origin: 'https://app.ellifo.com', source: flow.popup,
    data: { type: 'ellifo-google-auth', state: flow.opened.searchParams.get('state'), idToken: 'id-fixture', accessToken: 'access-fixture' } });
  assert.equal(flow.requests[0].url, '/api/auth/signinwithgoogle');
  assert.equal(flow.requests[0].data.idToken, 'id-fixture');
  assert.equal(flow.requests[0].data.accessToken, 'access-fixture');
  assert.equal(flow.requests[0].data.organization_id, 7);
  assert.equal(flow.sessions.length, 1);
});

test('spoofed origin and mismatched state never establish a session', async () => {
  const flow = login();
  await flow.listeners.message({ origin: 'https://evil.example', source: flow.popup,
    data: { type: 'ellifo-google-auth', state: flow.opened.searchParams.get('state') } });
  assert.equal(flow.sessions.length, 0);
  await flow.listeners.message({ origin: 'https://app.ellifo.com', source: flow.popup,
    data: { type: 'ellifo-google-auth', state: 'wrong-state' } });
  assert.equal(flow.sessions.length, 0);
  assert.match(flow.alerts[0], /could not be verified/);
});

test('blocked popups and missing configuration show actionable errors', () => {
  assert.match(login({ blocked: true }).alerts[0], /Allow pop-ups/);
  assert.match(login({ client: '' }).alerts[0], /not configured/);
});

test('provider cancellation shows an error without making a login request', async () => {
  const flow = login();
  await flow.listeners.message({ origin: 'https://app.ellifo.com', source: flow.popup,
    data: { type: 'ellifo-google-auth', state: flow.opened.searchParams.get('state'), error: 'access_denied' } });
  assert.match(flow.alerts[0], /cancelled/);
  assert.equal(flow.requests.length, 0);
});

function callback(origin) {
  const messages = [], cleared = [], status = {};
  const state = JSON.stringify({ nonce: 'nonce', origin });
  vm.runInNewContext(callbackScript, {
    URL, URLSearchParams,
    document: { querySelector: () => status },
    window: {
      location: { origin: 'https://app.ellifo.com', pathname: '/auth.html', search: '',
        hash: '#'+new URLSearchParams({ state, id_token: 'id-fixture', access_token: 'access-fixture' }) },
      opener: { postMessage: (message, target) => messages.push({ message, target }) },
      history: { replaceState: (...args) => cleared.push(args) }, close() {},
    },
  });
  return { messages, cleared, status, state };
}

test('callback normalizes Google fields and targets the exact school origin', () => {
  const result = callback('https://school.ellifo.com');
  assert.equal(result.messages[0].target, 'https://school.ellifo.com');
  assert.equal(result.messages[0].message.type, 'ellifo-google-auth');
  assert.equal(result.messages[0].message.idToken, 'id-fixture');
  assert.equal(result.messages[0].message.accessToken, 'access-fixture');
  assert.equal(result.messages[0].message.state, result.state);
  assert.equal(result.cleared[0][2], '/auth.html');
});

test('callback supports localhost and refuses to send tokens to unrelated origins', () => {
  assert.equal(callback('http://school.localhost:3001').messages[0].target, 'http://school.localhost:3001');
  for (const origin of ['https://ellifo.com.evil.example', 'http://school.ellifo.com']) {
    const result = callback(origin);
    assert.equal(result.messages.length, 0);
    assert.match(result.status.textContent, /Could not complete/);
  }
});
