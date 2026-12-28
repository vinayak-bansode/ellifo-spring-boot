(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const loading = page.querySelector('[data-module-loading]'), empty = page.querySelector('[data-module-empty]');
  const head = page.querySelector('[data-module-head]'), body = page.querySelector('[data-module-body]'), wrap = page.querySelector('[data-module-table-wrap]');
  const feedback = page.querySelector('[data-module-feedback]');
  async function loadProfile() {
    loading.hidden = false;
    try {
      const response = await fetch('/api/users/me', { credentials: 'same-origin', headers: { Accept: 'application/json' } });
      const result = await response.json().catch(() => null);
      if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`);
      const user = result?.data ?? {};
      head.innerHTML = '<tr><th>Profile field</th><th>Value</th></tr>'; body.replaceChildren();
      Object.entries(user).filter(([key]) => !['password', 'password_hash', 'token'].includes(key.toLowerCase())).forEach(([key, value]) => { const tr = document.createElement('tr'); const label = document.createElement('td'); label.textContent = key.replace(/([A-Z])/g, ' $1').replace(/[_-]+/g, ' '); const cell = document.createElement('td'); cell.textContent = value == null ? '—' : typeof value === 'object' ? JSON.stringify(value) : String(value); tr.append(label, cell); body.append(tr); });
      const hasData = Object.keys(user).length > 0; wrap.hidden = !hasData; empty.hidden = hasData; page.querySelector('[data-module-data-view]').hidden = false;
    } catch (error) { feedback.textContent = error.message; feedback.classList.add('error'); feedback.hidden = false; wrap.hidden = true; empty.hidden = false; }
    finally { loading.hidden = true; }
  }
  page.querySelector('[data-module-refresh]')?.addEventListener('click', loadProfile);
  loadProfile();
})();
