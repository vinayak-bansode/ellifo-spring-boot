(() => {
  const page = document.querySelector('[data-api-path]'); if (!page) return;
  const head = page.querySelector('[data-module-head]'), body = page.querySelector('[data-module-body]');
  const loading = page.querySelector('[data-module-loading]'), empty = page.querySelector('[data-module-empty]');
  const wrap = page.querySelector('[data-module-table-wrap]'), feedback = page.querySelector('[data-module-feedback]');
  const detailsDialog = document.querySelector('[data-module-details-dialog]');
  const detailsTitle = detailsDialog.querySelector('[data-module-details-title]');
  const detailsBody = detailsDialog.querySelector('[data-module-details-body]');
  let rows = [], total = 0, pageNumber = 1, pageSize = 25, search = '', status = '', source = '';
  let menu = null;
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
  function setStatusBadge(value) { const normalized = String(value || 'NEW').toLowerCase().replaceAll('_', '-'); return `<span class="enrollment-status ${escapeHtml(normalized)}">${escapeHtml(readable(value || 'NEW'))}</span>`; }
  function buildToolbar() {
    const toolbar = page.querySelector('.module-toolbar'); toolbar.className = 'module-toolbar enrollment-toolbar'; toolbar.replaceChildren();
    const searchWrap = document.createElement('label'); searchWrap.className = 'enrollment-search'; searchWrap.innerHTML = '<span class="sr-only">Search name or phone</span><i class="iconsax icon-search-normal-copy" aria-hidden="true"></i>';
    const input = document.createElement('input'); input.type = 'search'; input.placeholder = 'Search name or phone…'; input.value = search; input.setAttribute('aria-label', 'Search name or phone'); input.dataset.enrollmentSearch = 'true'; searchWrap.append(input);
    const statusSelect = document.createElement('select'); statusSelect.setAttribute('aria-label', 'Filter by status'); statusSelect.innerHTML = '<option value="">All statuses</option><option value="NEW">New</option><option value="CONTACTED">Contacted</option><option value="CONVERTED">Converted</option><option value="DROPPED">Dropped</option>'; statusSelect.value = status; statusSelect.dataset.enrollmentStatus = 'true';
    const sourceSelect = document.createElement('select'); sourceSelect.setAttribute('aria-label', 'Filter by source'); sourceSelect.innerHTML = '<option value="">All sources</option><option value="ONLINE">Online</option><option value="WALK_IN">Walk in</option><option value="PHONE">Phone</option><option value="REFERRAL">Referral</option><option value="OTHER">Other</option>'; sourceSelect.value = source; sourceSelect.dataset.enrollmentSource = 'true';
    const rowsLabel = document.createElement('label'); rowsLabel.className = 'enrollment-page-size'; rowsLabel.innerHTML = '<span class="sr-only">Rows per page</span>'; const size = document.createElement('select'); size.setAttribute('aria-label', 'Rows per page'); [10, 25, 50, 100].forEach((n) => size.add(new Option(`${n} / page`, n))); size.value = String(pageSize); rowsLabel.append(size);
    const configure = document.createElement('button'); configure.type = 'button'; configure.className = 'enrollment-configure-icon'; configure.title = 'Configure enquiry form'; configure.setAttribute('aria-label', 'Configure enquiry form'); configure.innerHTML = '<i class="iconsax icon-setting-2-copy" aria-hidden="true"></i>';
    const add = document.createElement('button'); add.type = 'button'; add.className = 'enrollment-add-button'; add.innerHTML = '<i class="iconsax icon-add-copy" aria-hidden="true"></i><span>Add enquiry</span>';
    toolbar.append(searchWrap, statusSelect, sourceSelect, rowsLabel, configure, add);
    let timer; input.addEventListener('input', () => { window.clearTimeout(timer); timer = window.setTimeout(() => { search = input.value.trim(); pageNumber = 1; load(); }, 250); });
    statusSelect.addEventListener('change', () => { status = statusSelect.value; pageNumber = 1; load(); });
    sourceSelect.addEventListener('change', () => { source = sourceSelect.value; pageNumber = 1; load(); });
    size.addEventListener('change', () => { pageSize = Number(size.value); pageNumber = 1; load(); });
    configure.addEventListener('click', configureForm);
    add.addEventListener('click', () => editEnquiry());
    page.querySelector('[data-module-refresh]')?.addEventListener('click', load, { once: true });
  }
  function closeMenu() { menu?.remove(); menu = null; document.querySelectorAll('[data-enquiry-actions][aria-expanded="true"]').forEach((button) => button.setAttribute('aria-expanded', 'false')); }
  function openMenu(trigger, actions) {
    closeMenu(); menu = document.createElement('div'); menu.className = 'enrollment-row-menu'; menu.setAttribute('role', 'menu');
    actions.forEach(([label, handler, danger = false]) => { const button = document.createElement('button'); button.type = 'button'; button.setAttribute('role', 'menuitem'); button.className = danger ? 'danger' : ''; button.textContent = label; button.addEventListener('click', () => { closeMenu(); handler(); }); menu.append(button); });
    document.body.append(menu); trigger.setAttribute('aria-expanded', 'true');
    const rect = trigger.getBoundingClientRect(); const width = menu.offsetWidth; const height = menu.offsetHeight;
    const left = Math.max(8, Math.min(window.innerWidth - width - 8, rect.right - width));
    const top = rect.bottom + height + 8 <= window.innerHeight ? rect.bottom + 5 : Math.max(8, rect.top - height - 5);
    menu.style.left = `${left}px`; menu.style.top = `${top}px`;
  }
  document.addEventListener('pointerdown', (event) => { if (menu && !event.target.closest('.enrollment-row-menu') && !event.target.closest('[data-enquiry-actions]')) closeMenu(); });
  document.addEventListener('keydown', (event) => { if (event.key === 'Escape') closeMenu(); });
  window.addEventListener('scroll', closeMenu, true);
  async function openDetails(row) {
    try { row = await request(`/api/enquiries/${encodeURIComponent(row.id)}`); }
    catch (error) { notify(error.message, true); return; }
    detailsTitle.textContent = `${row.first_name || ''} ${row.last_name || ''}`.trim() || 'Enquiry details';
    const fields = [['Phone', row.phone], ['Email', row.email], ['Student', row.student_name], ['Class', row.enquiry_for_class], ['Source', readable(row.source)], ['Status', readable(row.status)], ['Submitted', dateLabel(row.submitted_at || row.created_at)], ['Notes', row.notes], ...Object.entries(row.form_data || {}).map(([name, value]) => [readable(name), typeof value === 'object' ? JSON.stringify(value) : value])];
    detailsBody.innerHTML = `<dl class="enrollment-details-grid">${fields.map(([name, value]) => `<div><dt>${escapeHtml(name)}</dt><dd>${escapeHtml(value || '—')}</dd></div>`).join('')}</dl>`;
    const footer = detailsDialog.querySelector('footer'); footer.innerHTML = '<button type="button" class="btn btn-outline-secondary secondary-button" data-enrollment-detail-close>Close</button>';
    footer.querySelector('[data-enrollment-detail-close]').addEventListener('click', () => detailsDialog.close());
    detailsDialog.showModal();
  }  function render() {
    head.innerHTML = '<tr><th class="enrollment-number">#</th><th>Name</th><th>Phone</th><th>Email</th><th>Class</th><th>Source</th><th>Status</th><th>Submitted</th><th>Actions</th></tr>';
    body.replaceChildren();
    rows.forEach((row, index) => {
      const tr = document.createElement('tr');
      const cells = [pageSize * (pageNumber - 1) + index + 1, `${row.first_name || ''} ${row.last_name || ''}`.trim() || '—', row.phone || '—', row.email || '—', row.enquiry_for_class || '—', readable(row.source), readable(row.status), dateLabel(row.submitted_at || row.created_at)];
      cells.forEach((value, cellIndex) => { const td = document.createElement('td'); if (cellIndex === 1) { td.innerHTML = `<strong class="enrollment-name">${escapeHtml(value)}</strong>${row.student_name ? `<small>${escapeHtml(row.student_name)}</small>` : ''}`; } else if (cellIndex === 5) td.innerHTML = `<span class="enrollment-source">${escapeHtml(value)}</span>`; else if (cellIndex === 6) td.innerHTML = setStatusBadge(row.status); else td.textContent = value; tr.append(td); });
      const actions = document.createElement('td'); actions.className = 'enrollment-actions'; const more = document.createElement('button'); more.type = 'button'; more.className = 'enrollment-more'; more.textContent = '⋮'; more.title = 'Enquiry actions'; more.setAttribute('aria-label', `Actions for ${cells[1]}`); more.setAttribute('aria-haspopup', 'menu'); more.setAttribute('aria-expanded', 'false'); more.dataset.enquiryActions = 'true';
      more.addEventListener('click', () => openMenu(more, [['View details', () => openDetails(row)], ['Edit enquiry', () => editEnquiry(row)], ['Convert to admission', () => convertEnquiry(row)], ['Delete enquiry', () => deleteEnquiry(row), true]]));
      actions.append(more); tr.append(actions); body.append(tr);
    });
    wrap.hidden = rows.length === 0; empty.hidden = rows.length !== 0;
    const emptyTitle = empty.querySelector('[data-module-empty-title]'); const emptyCopy = empty.querySelector('[data-module-empty-copy]');
    if (emptyTitle) emptyTitle.textContent = 'No enquiries found'; if (emptyCopy) emptyCopy.textContent = 'Change your filters or add a new enquiry to get started.';
    const summary = page.querySelector('[data-module-page-summary]'); const label = page.querySelector('[data-module-page-label]');
    const pages = Math.max(1, Math.ceil(total / pageSize));
    if (summary) summary.textContent = total ? `Showing ${pageSize * (pageNumber - 1) + 1}–${Math.min(pageSize * pageNumber, total)} of ${total} enquiries` : 'Showing 0 enquiries';
    if (label) label.textContent = `Page ${pageNumber} of ${pages}`;
    page.querySelector('[data-module-previous]').disabled = pageNumber <= 1;
    page.querySelector('[data-module-next]').disabled = pageNumber >= pages;
    page.querySelector('[data-module-data-view]').hidden = false;
  }
  async function load() {
    loading.hidden = false; const params = new URLSearchParams({ offset: String((pageNumber - 1) * pageSize), limit: String(pageSize) });
    if (status) params.set('status', status); if (source) params.set('source', source);
    if (search) { if (/^[+\d\s()-]+$/.test(search)) params.set('phone', search); else params.set('name', search); }
    try { const result = await requestRaw(`/api/enquiries/list?${params}`); rows = Array.isArray(result?.data) ? result.data : []; total = Number(result?.total ?? rows.length); render(); }
    catch (error) { notify(error.message, true); wrap.hidden = true; empty.hidden = false; }
    finally { loading.hidden = true; }
  }
  function editEnquiry(row) {
    window.location.assign(`/enquiries/form${row?.id ? `?id=${encodeURIComponent(row.id)}` : ''}`);
  }  async function convertEnquiry(row) { if (!window.confirm(`Convert ${row.first_name || 'this enquiry'} to an admission?`)) return; try { const result = await request(`/api/enquiries/${encodeURIComponent(row.id)}/convert-to-admission`, { method: 'POST' }); notify(`Enquiry converted to admission${result?.admission_id ? ` #${result.admission_id}` : ''}.`); await load(); } catch (error) { notify(error.message, true); } }
  async function deleteEnquiry(row) { if (!window.confirm(`Delete enquiry for ${row.first_name || 'this person'}?`)) return; try { await request(`/api/enquiries/${encodeURIComponent(row.id)}`, { method: 'DELETE' }); notify('Enquiry deleted.'); await load(); } catch (error) { notify(error.message, true); } }
  async function configureForm() {
    try {
      const fields = await request('/api/enquiries/form-config');
      detailsTitle.textContent = 'Configure enquiry form';
      detailsBody.innerHTML = `<p class="enrollment-config-copy">Choose which fields appear on the enquiry form and which are required.</p><div class="enrollment-config-list">${fields.map((field, index) => `<div class="enrollment-config-row" data-config-index="${index}"><span><b>${escapeHtml(field.label || field.name)}</b><small>${escapeHtml(field.name)}</small></span><label><input type="checkbox" data-config-enabled ${field.enabled !== false ? 'checked' : ''} ${field.required ? 'disabled' : ''}> Enabled</label><label><input type="checkbox" data-config-required ${field.required ? 'checked' : ''}> Required</label></div>`).join('')}</div>`;
      const footer = detailsDialog.querySelector('footer'); footer.innerHTML = '<button type="button" class="btn btn-outline-secondary secondary-button" data-config-cancel>Cancel</button><button type="button" class="btn btn-primary primary-button" data-config-save>Save changes</button>';
      footer.querySelector('[data-config-cancel]').addEventListener('click', () => detailsDialog.close());
      footer.querySelector('[data-config-save]').addEventListener('click', async (event) => {
        const save = event.currentTarget; save.disabled = true;
        const next = fields.map((field, index) => { const row = detailsBody.querySelector(`[data-config-index="${index}"]`); return { ...field, enabled: row.querySelector('[data-config-enabled]').checked, required: row.querySelector('[data-config-required]').checked }; });
        try { await request('/api/enquiries/form-config', { method: 'PUT', body: JSON.stringify({ fields: next }) }); detailsDialog.close(); notify('Enquiry form settings saved.'); }
        catch (error) { notify(error.message, true); }
        finally { save.disabled = false; }
      });
      detailsDialog.showModal();
    } catch (error) { notify(error.message, true); }
  }
  detailsDialog.querySelector('[data-module-details-close]')?.addEventListener('click', () => detailsDialog.close()); detailsDialog.querySelector('[data-module-details-dismiss]')?.addEventListener('click', () => detailsDialog.close());
  page.querySelector('[data-module-previous]').addEventListener('click', () => { pageNumber = Math.max(1, pageNumber - 1); load(); });
  page.querySelector('[data-module-next]').addEventListener('click', () => { pageNumber += 1; load(); });
  buildToolbar(); load();
  if (new URLSearchParams(location.search).get('saved') === '1') { notify('Enquiry saved.'); history.replaceState({}, '', '/enquiries'); }
})();
