(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const head = page.querySelector('[data-module-head]');
  const body = page.querySelector('[data-module-body]');
  const loading = page.querySelector('[data-module-loading]');
  const empty = page.querySelector('[data-module-empty]');
  const wrap = page.querySelector('[data-module-table-wrap]');
  const feedback = page.querySelector('[data-module-feedback]');

  async function loadPermissionStructure() {
    loading.hidden = false;
    try {
      const response = await fetch('/api/users/permissions/structure', { credentials: 'same-origin', headers: { Accept: 'application/json' } });
      const result = await response.json().catch(() => null);
      if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`);
      const permissions = result?.data ?? [];
      head.innerHTML = '<tr><th>Permission</th><th>Description</th><th>Roles</th></tr>';
      body.replaceChildren();
      permissions.forEach((permission) => {
        const tr = document.createElement('tr');
        const roles = Array.isArray(permission.roles) ? permission.roles.join(', ') : permission.roles ?? permission.role ?? '—';
        [permission.permission ?? permission.name ?? permission.key, permission.description, roles].forEach((value) => {
          const td = document.createElement('td'); td.textContent = value == null || value === '' ? '—' : String(value); tr.append(td);
        });
        body.append(tr);
      });
      wrap.hidden = permissions.length === 0;
      empty.hidden = permissions.length > 0;
      page.querySelector('[data-module-data-view]').hidden = false;
    } catch (error) {
      feedback.textContent = error.message; feedback.classList.add('error'); feedback.hidden = false;
      empty.hidden = false; wrap.hidden = true;
    } finally { loading.hidden = true; }
  }

  page.querySelector('[data-module-refresh]')?.addEventListener('click', loadPermissionStructure);
  loadPermissionStructure();
})();
