(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const loading = page.querySelector('[data-module-loading]');
  const empty = page.querySelector('[data-module-empty]');
  const title = page.querySelector('[data-module-empty-title]');
  const copy = page.querySelector('[data-module-empty-copy]');
  const reason = page.dataset.unavailableReason;
  loading.hidden = true;
  empty.hidden = false;
  title.textContent = 'Billing is not connected';
  copy.textContent = reason || 'No billing provider is configured for this school.';
  page.querySelector('[data-module-data-view]').hidden = true;
})();
