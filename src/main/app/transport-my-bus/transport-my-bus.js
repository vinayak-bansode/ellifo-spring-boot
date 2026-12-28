(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const loading = page.querySelector('[data-module-loading]'), empty = page.querySelector('[data-module-empty]');
  const wrap = page.querySelector('[data-module-table-wrap]'), head = page.querySelector('[data-module-head]'), body = page.querySelector('[data-module-body]');
  const feedback = page.querySelector('[data-module-feedback]');
  async function loadMyTransport() {
    loading.hidden = false;
    try {
      const response = await fetch('/api/transport/my-transport', { credentials: 'same-origin', headers: { Accept: 'application/json' } });
      const result = await response.json().catch(() => null);
      if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`);
      const data = result?.data ?? {};
      const details = data?.route ?? data;
      const values = details && typeof details === 'object' ? Object.entries(details) : [];
      head.innerHTML = '<tr><th>Transport detail</th><th>Information</th></tr>'; body.replaceChildren();
      values.forEach(([key, value]) => { const tr = document.createElement('tr'); const label = document.createElement('td'); label.textContent = key.replace(/([A-Z])/g, ' $1').replace(/[_-]+/g, ' '); const content = document.createElement('td'); content.textContent = value == null ? '—' : typeof value === 'object' ? JSON.stringify(value) : String(value); tr.append(label, content); body.append(tr); });
      wrap.hidden = values.length === 0; empty.hidden = values.length > 0; page.querySelector('[data-module-data-view]').hidden = false;
    } catch (error) { feedback.textContent = error.message; feedback.classList.add('error'); feedback.hidden = false; wrap.hidden = true; empty.hidden = false; }
    finally { loading.hidden = true; }
  }
  page.querySelector('[data-module-refresh]')?.addEventListener('click', loadMyTransport);
  loadMyTransport();
})();
