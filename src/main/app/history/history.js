(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const loading = page.querySelector('[data-module-loading]');
  const empty = page.querySelector('[data-module-empty]');
  loading.hidden = true;
  empty.hidden = false;
  page.querySelector('[data-module-empty-title]').textContent = 'Activity history is not available';
  page.querySelector('[data-module-empty-copy]').textContent = page.dataset.unavailableReason || 'The activity history API is not configured.';
  page.querySelector('[data-module-data-view]').hidden = true;
})();
