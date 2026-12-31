(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const head = page.querySelector('[data-module-head]'), body = page.querySelector('[data-module-body]');
  const loading = page.querySelector('[data-module-loading]'), empty = page.querySelector('[data-module-empty]');
  const wrap = page.querySelector('[data-module-table-wrap]'), feedback = page.querySelector('[data-module-feedback]');
  const dialog = document.querySelector('[data-module-dialog]'), form = document.querySelector('[data-module-form]');
  let users = [], editingUserId = null;
  async function request(url, options = {}) { const response = await fetch(url, { credentials: 'same-origin', headers: { Accept: 'application/json', ...(options.body ? { 'Content-Type': 'application/json' } : {}) }, ...options }); const result = await response.json().catch(() => null); if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`); return result?.data ?? result; }
  function notify(text, error = false) {
    if (window.showToast) {
      window.showToast(text, error ? "error" : "success");
    } else {
      feedback.textContent = text;
      feedback.classList.toggle('error', error);
      feedback.hidden = false;
    }
  }
  function renderUsers() {
    head.innerHTML = '<tr><th>Name</th><th>Email</th><th>Phone</th><th>Role</th><th>Status</th><th>Actions</th></tr>'; body.replaceChildren();
    users.forEach((user) => {
      const tr = document.createElement('tr'); [`${user.first_name ?? ''} ${user.last_name ?? ''}`.trim(), user.email, user.phone, user.role, user.is_active ? 'Active' : 'Inactive'].forEach((value) => { const td = document.createElement('td'); td.textContent = value || '—'; tr.append(td); });
      const actions = document.createElement('td');
      const edit = document.createElement('button'); window.EllifoPermissions.guard(edit, 'EDIT_USER'); edit.type = 'button'; edit.className = 'secondary-button'; edit.textContent = 'Edit'; edit.addEventListener('click', () => { editingUserId = user.id; form.reset(); for (const key of ['first_name', 'last_name', 'email', 'phone', 'role']) form.elements.namedItem(key).value = user[key] ?? ''; form.elements.namedItem('is_active').checked = Boolean(user.is_active); form.elements.namedItem('permissions').value = JSON.stringify(user.permissions ?? {}, null, 2); document.querySelector('[data-module-dialog-title]').textContent = 'Edit team member'; dialog.showModal(); });
      const reset = document.createElement('button'); reset.type = 'button'; reset.className = 'secondary-button'; reset.textContent = 'Reset permissions'; reset.addEventListener('click', async () => { if (!window.confirm('Reset this user to the default permissions for their role?')) return; reset.disabled = true; try { await request(`/api/users/${encodeURIComponent(user.id)}/permissions/reset`, { method: 'PUT' }); notify('User permissions reset.'); } catch (error) { notify(error.message, true); } finally { reset.disabled = false; } });
      const remove = document.createElement('button'); window.EllifoPermissions.guard(remove, 'DELETE_USER'); remove.type = 'button'; remove.className = 'secondary-button danger'; remove.textContent = 'Delete'; remove.addEventListener('click', async () => { if (!window.confirm(`Delete ${user.first_name ?? user.email}?`)) return; remove.disabled = true; try { await request(`/api/users/delete?id=${encodeURIComponent(user.id)}`, { method: 'DELETE' }); notify('Team member deleted.'); await loadUsers(); } catch (error) { notify(error.message, true); } finally { remove.disabled = false; } });
      actions.append(edit, reset, remove); tr.append(actions); body.append(tr);
    });
    const hasRows = users.length > 0; wrap.hidden = !hasRows; empty.hidden = hasRows; page.querySelector('[data-module-data-view]').hidden = false;
  }
  async function loadUsers() { loading.hidden = false; try { const rows = await request('/api/users/list'); users = Array.isArray(rows) ? rows : []; renderUsers(); } catch (error) { notify(error.message, true); wrap.hidden = true; empty.hidden = false; } finally { loading.hidden = true; } }
  form.addEventListener('submit', async (event) => { event.preventDefault(); const save = form.querySelector('[data-module-dialog-save]'); save.disabled = true; try { const values = Object.fromEntries(new FormData(form).entries()); let permissions = {}; if (values.permissions) { try { permissions = JSON.parse(values.permissions); } catch { throw new Error('Permissions must be valid JSON.'); } } const payload = { ...values, is_active: form.elements.namedItem('is_active').checked, permissions, ...(editingUserId == null ? {} : { id: editingUserId }) }; const editing = editingUserId != null; await request(editing ? '/api/users/update' : '/api/users/create', { method: 'POST', body: JSON.stringify(payload) }); dialog.close(); notify(editing ? 'Team member updated.' : 'Team member created.'); await loadUsers(); } catch (error) { const target = form.querySelector('[data-module-dialog-error]'); target.textContent = error.message; target.hidden = false; } finally { save.disabled = false; } });
  const add = page.querySelector('[data-module-add]'); add.hidden = false; add.textContent = 'Add team member'; add.addEventListener('click', () => { editingUserId = null; form.reset(); form.elements.namedItem('permissions').value = '{}'; document.querySelector('[data-module-dialog-title]').textContent = 'Add team member'; dialog.showModal(); });
  page.querySelector('[data-module-refresh]')?.addEventListener('click', loadUsers); document.querySelector('[data-module-dialog-close]')?.addEventListener('click', () => dialog.close()); document.querySelector('[data-module-dialog-cancel]')?.addEventListener('click', () => dialog.close()); loadUsers();
})();
