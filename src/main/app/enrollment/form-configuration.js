(() => {
  const page = document.querySelector('[data-enrollment-config-page]');
  if (!page) return;
  const type = page.dataset.configType;
  const label = type === 'admissions' ? 'Admission' : 'Enquiry';
  const api = `/api/${type}/form-config`;
  const list = page.querySelector('[data-config-list]');
  const search = page.querySelector('[data-config-search]');
  const selectAll = page.querySelector('[data-config-select-all]');
  const count = page.querySelector('[data-config-count]');
  const error = page.querySelector('[data-config-error]');
  const save = page.querySelector('[data-config-save]');
  let fields = [];
  let query = '';
  const escapeHtml = (value) => String(value ?? '').replace(/[&<>"']/g, (char) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[char]);
  async function request(url, options = {}) {
    const response = await fetch(url, { credentials: 'same-origin', headers: { Accept: 'application/json', ...(options.body ? { 'Content-Type': 'application/json' } : {}) }, ...options });
    const result = await response.json().catch(() => null);
    if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`);
    return result?.data ?? result;
  }
  const publicUrl = page.querySelector('[data-public-form-url]');
  const openForm = page.querySelector('[data-public-form-open]');
  const copyLink = page.querySelector('[data-public-form-copy]');
  const linkStatus = page.querySelector('[data-public-form-status]');
  request('/api/organizations/public-token').then((result) => {
    if (!result?.public_token) throw new Error('Public form link is unavailable.');
    const formType = type === 'admissions' ? 'admission' : 'enquiry';
    publicUrl.value = new URL(`/public/${formType}/${encodeURIComponent(result.public_token)}/form`, window.location.origin).href;
    openForm.href = publicUrl.value;
    openForm.hidden = false;
    copyLink.disabled = false;
  }).catch((failure) => {
    publicUrl.placeholder = 'Public link unavailable';
    linkStatus.textContent = failure.message;
  });
  copyLink.addEventListener('click', async () => {
    try {
      await navigator.clipboard.writeText(publicUrl.value);
      linkStatus.textContent = 'Link copied.';
    } catch (_) {
      publicUrl.focus();
      publicUrl.select();
      linkStatus.textContent = 'Select and copy the URL to share it.';
    }
  });
  function visibleFields() {
    const normalized = query.trim().toLowerCase();
    return fields.map((field, index) => ({ field, index })).filter(({ field }) => !normalized || `${field.label || ''} ${field.name || ''} ${field.type || ''}`.toLowerCase().includes(normalized));
  }
  function updateSelectAll() {
    const controls = [...list.querySelectorAll('[data-config-enabled]')];
    selectAll.checked = controls.length > 0 && controls.every((control) => control.checked);
    selectAll.indeterminate = controls.some((control) => control.checked) && !selectAll.checked;
    selectAll.disabled = controls.length === 0;
  }
  function render() {
    const visible = visibleFields();
    list.replaceChildren();
    count.textContent = `${fields.length} field${fields.length === 1 ? '' : 's'} · ${fields.filter((field) => field.enabled !== false).length} enabled`;
    if (!visible.length) {
      const empty = document.createElement('div'); empty.className = 'enrollment-config-empty'; empty.textContent = query ? 'No fields match your search.' : 'No configurable fields are available.'; list.append(empty); updateSelectAll(); return;
    }
    visible.forEach(({ field, index }) => {
      const row = document.createElement('article'); row.className = 'enrollment-config-row'; row.dataset.configIndex = String(index);
      row.innerHTML = `<span class="enrollment-config-field-name"><b>${escapeHtml(field.label || field.name || `Field ${index + 1}`)}</b><small>${escapeHtml(field.name || '')}</small></span><label class="enrollment-config-toggle"><input type="checkbox" data-config-enabled ${field.enabled !== false ? 'checked' : ''} aria-label="Enable ${escapeHtml(field.label || field.name)}"><span></span></label><label class="enrollment-config-required"><input type="checkbox" data-config-required ${field.required ? 'checked' : ''} ${field.enabled === false ? 'disabled' : ''} aria-label="Require ${escapeHtml(field.label || field.name)}"><span>Required</span></label>`;
      const enabled = row.querySelector('[data-config-enabled]'); const required = row.querySelector('[data-config-required]');
      enabled.addEventListener('change', () => { field.enabled = enabled.checked; if (!enabled.checked) { field.required = false; required.checked = false; required.disabled = true; } else required.disabled = false; updateSelectAll(); });
      required.addEventListener('change', () => { field.required = required.checked; });
      list.append(row);
    });
    updateSelectAll();
  }
  search.addEventListener('input', () => { query = search.value; render(); });
  selectAll.addEventListener('change', () => {
    visibleFields().forEach(({ field }) => { field.enabled = selectAll.checked; if (!field.enabled) field.required = false; });
    render();
  });
  save.addEventListener('click', async () => {
    save.disabled = true; error.hidden = true;
    try { await request(api, { method: 'PUT', body: JSON.stringify({ fields }) }); window.ellifoNavigate(`${type === 'admissions' ? '/admissions' : '/enquiries'}?configured=1`); }
    catch (failure) { error.textContent = failure.message; error.hidden = false; save.disabled = false; }
  });
  request(api).then((result) => { fields = Array.isArray(result) ? result : result?.fields || []; render(); })
    .catch((failure) => { error.textContent = failure.message; error.hidden = false; list.replaceChildren(); });
})();
