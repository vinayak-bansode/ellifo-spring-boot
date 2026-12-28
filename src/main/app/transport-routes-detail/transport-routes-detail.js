(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const head = page.querySelector('[data-module-head]'), body = page.querySelector('[data-module-body]');
  const loading = page.querySelector('[data-module-loading]'), empty = page.querySelector('[data-module-empty]');
  const wrap = page.querySelector('[data-module-table-wrap]'), feedback = page.querySelector('[data-module-feedback]');
  async function loadRoute() {
    loading.hidden = false;
    try {
      const id = page.dataset.recordId;
      if (!id) throw new Error('A route ID is required to show route details.');
      const response = await fetch(`/api/transport/routes/${encodeURIComponent(id)}`, { credentials: 'same-origin', headers: { Accept: 'application/json' } });
      const result = await response.json().catch(() => null);
      if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`);
      const trip = result?.data ?? {}; head.innerHTML = '<tr><th>Route detail</th><th>Value</th></tr>'; body.replaceChildren();
      Object.entries(trip).forEach(([key, value]) => { const tr = document.createElement('tr'); const label = document.createElement('td'); label.textContent = key.replace(/([A-Z])/g, ' $1').replace(/[_-]+/g, ' '); const cell = document.createElement('td'); cell.textContent = value == null ? '—' : typeof value === 'object' ? JSON.stringify(value) : String(value); tr.append(label, cell); body.append(tr); });
      const hasData = Object.keys(trip).length > 0; wrap.hidden = !hasData; empty.hidden = hasData; page.querySelector('[data-module-data-view]').hidden = false;
    } catch (error) { feedback.textContent = error.message; feedback.classList.add('error'); feedback.hidden = false; wrap.hidden = true; empty.hidden = false; }
    finally { loading.hidden = true; }
  }
  page.querySelector('[data-module-refresh]')?.addEventListener('click', loadRoute); loadRoute();
})();
