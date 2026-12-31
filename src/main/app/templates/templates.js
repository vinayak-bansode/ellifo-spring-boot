(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const head = page.querySelector('[data-module-head]'), body = page.querySelector('[data-module-body]');
  const loading = page.querySelector('[data-module-loading]'), empty = page.querySelector('[data-module-empty]');
  const wrap = page.querySelector('[data-module-table-wrap]'), feedback = page.querySelector('[data-module-feedback]');
  const dialog = document.querySelector('[data-module-dialog]'), form = document.querySelector('[data-module-form]');
  let templates = [], editingTemplateId = null;
  async function request(url, options = {}) { const response = await fetch(url, { credentials: 'same-origin', headers: { Accept: 'application/json', ...(options.body ? { 'Content-Type': 'application/json' } : {}) }, ...options }); const result = await response.json().catch(() => null); if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`); return result?.data ?? result; }
  function message(value, isError = false) { feedback.textContent = value; feedback.classList.toggle('error', isError); feedback.hidden = false; }
  function renderTemplates() {
    head.innerHTML = '<tr><th>Title</th><th>Type</th><th>Category</th><th>Status</th><th>Favorite</th><th>Actions</th></tr>'; body.replaceChildren();
    templates.forEach((item) => {
      const tr = document.createElement('tr'); [item.title, item.type, item.category, item.status, item.is_favorite ? 'Yes' : 'No'].forEach((value) => { const td = document.createElement('td'); td.textContent = value == null ? '—' : String(value); tr.append(td); });
      const actions = document.createElement('td');
      const edit = document.createElement('button'); window.EllifoPermissions.guard(edit, 'EDIT_DOC_TEMPLATE'); edit.type = 'button'; edit.className = 'secondary-button'; edit.textContent = 'Edit';
      edit.addEventListener('click', () => { editingTemplateId = item.id; form.reset(); for (const [key, value] of Object.entries({ ...item, tags: JSON.stringify(item.tags ?? []), schema_data: JSON.stringify(item.schema_data ?? {}) })) { const input = form.elements.namedItem(key); if (input) { if (input.type === 'checkbox') input.checked = Boolean(value); else input.value = value ?? ''; } } document.querySelector('[data-module-dialog-title]').textContent = 'Edit document template'; dialog.showModal(); });
      const favorite = document.createElement('button'); favorite.type = 'button'; favorite.className = 'secondary-button'; favorite.textContent = item.is_favorite ? 'Unfavorite' : 'Favorite';
      favorite.addEventListener('click', async () => { favorite.disabled = true; try { await request(`/api/templates/${encodeURIComponent(item.id)}/favorite`, { method: 'PATCH' }); message('Favorite updated.'); await loadTemplates(); } catch (error) { message(error.message, true); } finally { favorite.disabled = false; } });
      const remove = document.createElement('button'); window.EllifoPermissions.guard(remove, 'DELETE_DOC_TEMPLATE'); remove.type = 'button'; remove.className = 'secondary-button danger'; remove.textContent = 'Delete';
      remove.addEventListener('click', async () => { if (!window.confirm(`Delete template “${item.title}”?`)) return; remove.disabled = true; try { await request(`/api/templates/${encodeURIComponent(item.id)}`, { method: 'DELETE' }); message('Template deleted.'); await loadTemplates(); } catch (error) { message(error.message, true); } finally { remove.disabled = false; } });
      actions.append(edit, favorite, remove); tr.append(actions); body.append(tr);
    });
    const hasRows = templates.length > 0; wrap.hidden = !hasRows; empty.hidden = hasRows; page.querySelector('[data-module-data-view]').hidden = false;
  }
  async function loadTemplates() { loading.hidden = false; try { const result = await request('/api/templates/list'); templates = Array.isArray(result) ? result : []; renderTemplates(); } catch (error) { message(error.message, true); wrap.hidden = true; empty.hidden = false; } finally { loading.hidden = true; } }
  form.addEventListener('submit', async (event) => { event.preventDefault(); const save = form.querySelector('[data-module-dialog-save]'); save.disabled = true; try { const values = Object.fromEntries(new FormData(form).entries()); let tags, schemaData; try { tags = JSON.parse(values.tags || '[]'); schemaData = JSON.parse(values.schema_data || '{}'); } catch { throw new Error('Tags and schema must contain valid JSON.'); } const payload = { ...values, tags, schema_data: schemaData, is_favorite: form.elements.namedItem('is_favorite').checked, is_premium: form.elements.namedItem('is_premium').checked }; const editing = editingTemplateId != null; await request(editing ? `/api/templates/${encodeURIComponent(editingTemplateId)}` : '/api/templates/create', { method: editing ? 'PUT' : 'POST', body: JSON.stringify(payload) }); dialog.close(); message(editing ? 'Template updated.' : 'Template created.'); await loadTemplates(); } catch (error) { const target = form.querySelector('[data-module-dialog-error]'); target.textContent = error.message; target.hidden = false; } finally { save.disabled = false; } });
  const add = page.querySelector('[data-module-add]'); add.hidden = false; add.textContent = 'Add template'; add.addEventListener('click', () => { editingTemplateId = null; form.reset(); form.elements.namedItem('tags').value = '[]'; form.elements.namedItem('schema_data').value = '{}'; document.querySelector('[data-module-dialog-title]').textContent = 'Add document template'; dialog.showModal(); });
  page.querySelector('[data-module-refresh]')?.addEventListener('click', loadTemplates); document.querySelector('[data-module-dialog-close]')?.addEventListener('click', () => dialog.close()); document.querySelector('[data-module-dialog-cancel]')?.addEventListener('click', () => dialog.close()); loadTemplates();
})();
