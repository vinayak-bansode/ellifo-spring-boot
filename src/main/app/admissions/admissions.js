(() => {
  const page = document.querySelector('[data-api-path]'); if (!page) return;
  const head = page.querySelector('[data-module-head]'), body = page.querySelector('[data-module-body]');
  const loading = page.querySelector('[data-module-loading]'), empty = page.querySelector('[data-module-empty]');
  const wrap = page.querySelector('[data-module-table-wrap]'), feedback = page.querySelector('[data-module-feedback]');
  const detailsDialog = document.querySelector('[data-module-details-dialog]');
  const detailsTitle = detailsDialog.querySelector('[data-module-details-title]');
  const detailsBody = detailsDialog.querySelector('[data-module-details-body]');
  let rows = [], total = 0, pageNumber = 1, pageSize = 25, search = '', status = '', classApplied = '';
  const escapeHtml = (value) => String(value ?? '').replace(/[&<>"']/g, (char) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[char]);
  const readable = (value) => String(value ?? '—').replaceAll('_', ' ').toLowerCase().replace(/\b\w/g, (char) => char.toUpperCase());
  const dateLabel = (value) => { if (!value) return '—'; const date = new Date(value); return Number.isNaN(date.getTime()) ? value : new Intl.DateTimeFormat('en-US', { month: 'short', day: 'numeric', year: 'numeric' }).format(date); };
  async function requestRaw(url, options = {}) {
    const response = await fetch(url, { credentials: 'same-origin', headers: { Accept: 'application/json', ...(options.body ? { 'Content-Type': 'application/json' } : {}) }, ...options });
    const result = await response.json().catch(() => null);
    if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`);
    return result;
  }
  async function request(url, options = {}) { const result = await requestRaw(url, options); return result?.data ?? result; }
  function notify(message, error = false) { feedback.textContent = message; feedback.classList.toggle('error', error); feedback.hidden = false; }
  function badge(value) { const normalized = String(value || 'PENDING').toLowerCase().replaceAll('_', '-'); return `<span class="enrollment-status ${escapeHtml(normalized)}">${escapeHtml(readable(value || 'PENDING'))}</span>`; }
  function buildToolbar() {
    const toolbar = page.querySelector('.module-toolbar'); toolbar.className = 'module-toolbar enrollment-toolbar'; toolbar.replaceChildren();
    const searchWrap = document.createElement('label'); searchWrap.className = 'enrollment-search'; searchWrap.innerHTML = '<span class="sr-only">Search name or phone</span><i class="iconsax icon-search-normal-copy" aria-hidden="true"></i>';
    const input = document.createElement('input'); input.type = 'search'; input.placeholder = 'Search name or phone…'; input.value = search; input.setAttribute('aria-label', 'Search name or phone'); searchWrap.append(input);
    const statusSelect = document.createElement('select'); statusSelect.setAttribute('aria-label', 'Filter by status'); statusSelect.innerHTML = '<option value="">All statuses</option><option value="PENDING">Pending</option><option value="UNDER_REVIEW">Under review</option><option value="APPROVED">Approved</option><option value="REJECTED">Rejected</option><option value="CONVERTED">Converted</option>'; statusSelect.value = status;
    const classInput = document.createElement('input'); classInput.className = 'enrollment-class-filter'; classInput.placeholder = 'Class applied…'; classInput.setAttribute('aria-label', 'Filter by class applied'); classInput.value = classApplied;
    const rowsLabel = document.createElement('label'); rowsLabel.className = 'enrollment-page-size'; rowsLabel.innerHTML = '<span class="sr-only">Rows per page</span>'; const size = document.createElement('select'); size.setAttribute('aria-label', 'Rows per page'); [10, 25, 50, 100].forEach((n) => size.add(new Option(`${n} / page`, n))); size.value = String(pageSize); rowsLabel.append(size);
    const configure = document.createElement('button'); configure.type = 'button'; configure.className = 'enrollment-configure-button'; configure.innerHTML = '<i class="iconsax icon-setting-2-copy" aria-hidden="true"></i><span>Configure Form</span>';
    const add = document.createElement('button'); add.type = 'button'; add.className = 'enrollment-add-button'; add.innerHTML = '<i class="iconsax icon-add-copy" aria-hidden="true"></i><span>Add admission</span>';
    toolbar.append(searchWrap, statusSelect, classInput, rowsLabel, configure, add);
    let searchTimer; input.addEventListener('input', () => { window.clearTimeout(searchTimer); searchTimer = window.setTimeout(() => { search = input.value.trim(); pageNumber = 1; load(); }, 250); });
    statusSelect.addEventListener('change', () => { status = statusSelect.value; pageNumber = 1; load(); });
    let classTimer; classInput.addEventListener('input', () => { window.clearTimeout(classTimer); classTimer = window.setTimeout(() => { classApplied = classInput.value.trim(); pageNumber = 1; load(); }, 250); });
    size.addEventListener('change', () => { pageSize = Number(size.value); pageNumber = 1; load(); });
    configure.addEventListener('click', configureForm); add.addEventListener('click', () => editAdmission());
    page.querySelector('[data-module-refresh]')?.addEventListener('click', load, { once: true });
  }
  async function openDetails(row) {
    try { row = await request(`/api/admissions/${encodeURIComponent(row.id)}`); }
    catch (error) { notify(error.message, true); return; }
    detailsTitle.textContent = `${row.first_name || ''} ${row.last_name || ''}`.trim() || 'Admission details';
    const fields = [['Phone', row.phone], ['Email', row.email], ['Date of birth', dateLabel(row.date_of_birth)], ['Gender', row.gender], ['Class applied', row.class_applied], ['Status', readable(row.status)], ['Reviewed by', row.reviewed_by ? `User #${row.reviewed_by}` : '—'], ['Reviewed on', dateLabel(row.reviewed_at)], ['Submitted', dateLabel(row.submitted_at || row.created_at)], ['Notes', row.notes], ...Object.entries(row.form_data || {}).map(([name, value]) => [readable(name), typeof value === 'object' ? JSON.stringify(value) : value])];
    detailsBody.innerHTML = `<dl class="enrollment-details-grid">${fields.map(([name, value]) => `<div><dt>${escapeHtml(name)}</dt><dd>${escapeHtml(value || '—')}</dd></div>`).join('')}</dl>`;
    const footer = detailsDialog.querySelector('footer'); footer.innerHTML = '<button type="button" class="btn btn-outline-secondary secondary-button" data-enrollment-detail-close>Close</button>';
    footer.querySelector('[data-enrollment-detail-close]').addEventListener('click', () => detailsDialog.close());
    detailsDialog.showModal();
  }  function render() {
    head.innerHTML = '<tr><th class="enrollment-number">#</th><th>Name</th><th>Phone</th><th>Class applied</th><th>Status</th><th>Reviewed by</th><th>Submitted</th><th>Actions</th></tr>';
    body.replaceChildren();
    rows.forEach((row, index) => {
      const tr = document.createElement('tr');
      const cells = [pageSize * (pageNumber - 1) + index + 1, `${row.first_name || ''} ${row.last_name || ''}`.trim() || '—', row.phone || '—', row.class_applied || '—', row.status, row.reviewed_by ? `User #${row.reviewed_by}` : '—', dateLabel(row.submitted_at || row.created_at)];
      cells.forEach((value, cellIndex) => { const td = document.createElement('td'); if (cellIndex === 1) td.innerHTML = `<strong class="enrollment-name">${escapeHtml(value)}</strong>${row.email ? `<small>${escapeHtml(row.email)}</small>` : ''}`; else if (cellIndex === 4) td.innerHTML = badge(value); else td.textContent = cellIndex === 5 ? value : (value ?? '—'); tr.append(td); });
      const actions = document.createElement('td'); actions.className = 'enrollment-icon-actions';
      const view = document.createElement('button'); view.type = 'button'; view.className = 'enrollment-icon-button view'; view.title = 'View admission'; view.setAttribute('aria-label', `View ${cells[1]}`); view.innerHTML = '<i class="iconsax icon-eye-copy" aria-hidden="true"></i>'; view.addEventListener('click', () => openDetails(row));
      const edit = document.createElement('button'); edit.type = 'button'; edit.className = 'enrollment-icon-button'; edit.title = 'Edit admission'; edit.setAttribute('aria-label', `Edit ${cells[1]}`); edit.innerHTML = '<i class="iconsax icon-edit-copy" aria-hidden="true"></i>'; edit.addEventListener('click', () => editAdmission(row));
      const remove = document.createElement('button'); remove.type = 'button'; remove.className = 'enrollment-icon-button danger'; remove.title = 'Delete admission'; remove.setAttribute('aria-label', `Delete ${cells[1]}`); remove.innerHTML = '<i class="iconsax icon-trash-copy" aria-hidden="true"></i>'; remove.addEventListener('click', () => deleteAdmission(row));
      actions.append(view, edit, remove);
      if (String(row.status).toUpperCase() === 'APPROVED') { const convert = document.createElement('button'); convert.type = 'button'; convert.className = 'enrollment-convert-button'; convert.textContent = 'Convert'; convert.addEventListener('click', () => convertAdmission(row)); actions.append(convert); }
      tr.append(actions); body.append(tr);
    });
    wrap.hidden = rows.length === 0; empty.hidden = rows.length !== 0;
    const emptyTitle = empty.querySelector('[data-module-empty-title]'); const emptyCopy = empty.querySelector('[data-module-empty-copy]');
    if (emptyTitle) emptyTitle.textContent = 'No admissions found'; if (emptyCopy) emptyCopy.textContent = 'Change your filters or add a new admission to get started.';
    const summary = page.querySelector('[data-module-page-summary]'); const label = page.querySelector('[data-module-page-label]'); const pages = Math.max(1, Math.ceil(total / pageSize));
    if (summary) summary.textContent = total ? `Showing ${pageSize * (pageNumber - 1) + 1}–${Math.min(pageSize * pageNumber, total)} of ${total} admissions` : 'Showing 0 admissions';
    if (label) label.textContent = `Page ${pageNumber} of ${pages}`;
    page.querySelector('[data-module-previous]').disabled = pageNumber <= 1; page.querySelector('[data-module-next]').disabled = pageNumber >= pages;
    page.querySelector('[data-module-data-view]').hidden = false;
  }
  async function load() {
    loading.hidden = false; const params = new URLSearchParams({ offset: String((pageNumber - 1) * pageSize), limit: String(pageSize) });
    if (status) params.set('status', status); if (classApplied) params.set('class_applied', classApplied);
    if (search) { params.set('name', search); params.set('phone', search); }
    try { const result = await requestRaw(`/api/admissions/list?${params}`); rows = Array.isArray(result?.data) ? result.data : []; total = Number(result?.total ?? rows.length); render(); }
    catch (error) { notify(error.message, true); wrap.hidden = true; empty.hidden = false; }
    finally { loading.hidden = true; }
  }
  function editAdmission(row) {
    window.location.assign(`/admissions/form${row?.id ? `?id=${encodeURIComponent(row.id)}` : ''}`);
  }  async function deleteAdmission(row) { if (!window.confirm(`Delete admission for ${row.first_name || 'this person'}?`)) return; try { await request(`/api/admissions/${encodeURIComponent(row.id)}`, { method: 'DELETE' }); notify('Admission deleted.'); await load(); } catch (error) { notify(error.message, true); } }
  async function convertAdmission(row) { if (!window.confirm(`Convert ${row.first_name || 'this applicant'} to a student?`)) return; try { await request(`/api/admissions/${encodeURIComponent(row.id)}/convert-to-student`, { method: 'POST' }); notify('Admission converted to a student.'); await load(); } catch (error) { notify(error.message, true); } }
  async function configureForm() {
    try {
      const fields = await request('/api/admissions/form-config'); detailsTitle.textContent = 'Configure admission form';
      detailsBody.innerHTML = `<p class="enrollment-config-copy">Choose which fields appear on the admission form and which are required.</p><div class="enrollment-config-list">${fields.map((field, index) => `<div class="enrollment-config-row" data-config-index="${index}"><span><b>${escapeHtml(field.label || field.name)}</b><small>${escapeHtml(field.name)}</small></span><label><input type="checkbox" data-config-enabled ${field.enabled !== false ? 'checked' : ''} ${field.required ? 'disabled' : ''}> Enabled</label><label><input type="checkbox" data-config-required ${field.required ? 'checked' : ''}> Required</label></div>`).join('')}</div>`;
      const footer = detailsDialog.querySelector('footer'); footer.innerHTML = '<button type="button" class="btn btn-outline-secondary secondary-button" data-config-cancel>Cancel</button><button type="button" class="btn btn-primary primary-button" data-config-save>Save changes</button>';
      footer.querySelector('[data-config-cancel]').addEventListener('click', () => detailsDialog.close());
      footer.querySelector('[data-config-save]').addEventListener('click', async (event) => {
        const save = event.currentTarget; save.disabled = true;
        const next = fields.map((field, index) => { const row = detailsBody.querySelector(`[data-config-index="${index}"]`); return { ...field, enabled: row.querySelector('[data-config-enabled]').checked, required: row.querySelector('[data-config-required]').checked }; });
        try { await request('/api/admissions/form-config', { method: 'PUT', body: JSON.stringify({ fields: next }) }); detailsDialog.close(); notify('Admission form settings saved.'); }
        catch (error) { notify(error.message, true); }
        finally { save.disabled = false; }
      });
      detailsDialog.showModal();
    } catch (error) { notify(error.message, true); }
  }
  detailsDialog.querySelector('[data-module-details-close]')?.addEventListener('click', () => detailsDialog.close()); detailsDialog.querySelector('[data-module-details-dismiss]')?.addEventListener('click', () => detailsDialog.close());
  page.querySelector('[data-module-previous]').addEventListener('click', () => { pageNumber = Math.max(1, pageNumber - 1); load(); }); page.querySelector('[data-module-next]').addEventListener('click', () => { pageNumber += 1; load(); });
  buildToolbar(); load();
  if (new URLSearchParams(location.search).get('saved') === '1') { notify('Admission saved.'); history.replaceState({}, '', '/admissions'); }
})();
