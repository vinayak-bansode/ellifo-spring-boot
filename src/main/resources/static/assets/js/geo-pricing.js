/*
 * Shows USD prices to visitors outside India.
 *
 * Pages keep the INR prices in their HTML (what Indian visitors and search
 * engines see). Every element with a data-usd attribute gets that text instead
 * when the visitor is abroad. The country comes from Cloudflare
 * (/cdn-cgi/trace on this domain); when that fails, the browser time zone is
 * used. ?currency=usd or ?currency=inr in the URL forces one (for testing).
 */
(function () {
  var STORAGE_KEY = 'ellifo_visitor_country';

  function showUsd() {
    var elements = document.querySelectorAll('[data-usd]');
    for (var i = 0; i < elements.length; i++) {
      elements[i].textContent = elements[i].getAttribute('data-usd');
    }
    document.documentElement.setAttribute('data-currency', 'USD');
  }

  function apply(country) {
    if (country && country !== 'IN') showUsd();
  }

  function indiaTimeZone() {
    try {
      var zone = Intl.DateTimeFormat().resolvedOptions().timeZone;
      return zone === 'Asia/Kolkata' || zone === 'Asia/Calcutta';
    } catch (e) {
      return true;
    }
  }

  function remember(country) {
    try { sessionStorage.setItem(STORAGE_KEY, country); } catch (e) { /* storage blocked */ }
  }

  var forced = (/[?&]currency=(usd|inr)\b/i.exec(window.location.search) || [])[1];
  if (forced) {
    apply(forced.toLowerCase() === 'usd' ? 'US' : 'IN');
    return;
  }

  // Already known from an earlier page in this visit: switch without waiting
  var saved = null;
  try { saved = sessionStorage.getItem(STORAGE_KEY); } catch (e) { /* storage blocked */ }
  if (saved) {
    apply(saved);
    return;
  }

  function fallback() {
    var country = indiaTimeZone() ? 'IN' : 'ZZ';
    remember(country);
    apply(country);
  }

  if (!window.fetch) {
    fallback();
    return;
  }

  fetch('/cdn-cgi/trace', { cache: 'no-store' })
    .then(function (response) {
      if (!response.ok) throw new Error('trace unavailable');
      return response.text();
    })
    .then(function (text) {
      var match = /^loc=([A-Z0-9]{2})$/m.exec(text);
      if (!match) throw new Error('no country');
      remember(match[1]);
      apply(match[1]);
    })
    .catch(fallback);
})();
