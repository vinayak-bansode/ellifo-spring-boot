(() => {
  const root = document.querySelector('[data-enquiry-form-page]');
  const form = root?.querySelector('[data-enquiry-form]');
  if (!root || !form) return;
  const fieldsHost = form.querySelector('[data-enquiry-fields]');
  const error = form.querySelector('[data-form-error]');
  const save = form.querySelector('[data-form-save]');
  const id = root.dataset.enquiryId || new URLSearchParams(location.search).get('id');
  const core = new Set(['first_name', 'last_name', 'phone', 'email', 'student_name', 'enquiry_for_class', 'source', 'status', 'notes']);
  let record = null;
  let fields = [];
  const esc = (value) => String(value ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]);
  async function request(path, options = {}) {
    const response = await fetch(path, { credentials: 'same-origin', headers: { Accept: 'application/json', ...(options.body ? { 'Content-Type': 'application/json' } : {}) }, ...options });
    const result = await response.json().catch(() => ({}));
    if (!response.ok || result.success === false) throw new Error(result.message || `Request failed (${response.status}).`);
    return result.data ?? result;
  }
  function renderField(field, value = '', includeCore = false) {
    const name = String(field.name || '');
    if (!name || (core.has(name) && !includeCore) || field.enabled === false) return '';
    const type = ['text', 'email', 'tel', 'date', 'number', 'url'].includes(field.type) ? field.type : field.type === 'textarea' ? 'textarea' : 'text';
    const wide = type === 'textarea' ? ' enrollment-field-wide' : '';
    const control = type === 'textarea' ? `<textarea name="${esc(name)}" data-config-field="${esc(name)}" rows="3" ${field.required ? 'required' : ''}>${esc(value)}</textarea>` : `<input name="${esc(name)}" data-config-field="${esc(name)}" type="${type}" value="${esc(value)}" ${field.required ? 'required' : ''} />`;
    return `<label class="enrollment-field${wide}"><span>${esc(field.label || name)}${field.required ? ' <b>*</b>' : ''}</span>${control}</label>`;
  }
  async function init() {
    const configured = await request('/api/enquiries/form-config');
    fields = (Array.isArray(configured) ? configured : []).sort((a, b) => Number(a.order || 0) - Number(b.order || 0));
    if (id) record = await request(`/api/enquiries/${encodeURIComponent(id)}`);
    fieldsHost.innerHTML = fields.map((field) => renderField(field, record?.[field.name] ?? record?.form_data?.[field.name] ?? '')).join('');
    for (const name of ['first_name', 'last_name', 'phone', 'email', 'student_name', 'enquiry_for_class']) {
      const field = fields.find((item) => item.name === name);
      if (!field || field.enabled === false) continue;
      if (form.elements.namedItem(name)) continue;
      fieldsHost.insertAdjacentHTML('beforeend', renderField({ ...field, enabled: true }, record?.[name] || '', true));
    }
    if (record) for (const key of ['source', 'status', 'notes']) { const input = form.elements.namedItem(key); if (input) input.value = record[key] ?? input.value; }
    form.querySelector('[name="status"]').value = record?.status || 'NEW';
    save.textContent = id ? 'Save changes' : 'Add enquiry';
  }
  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    error.hidden = true;
    if (!form.reportValidity()) return;
    save.disabled = true;
    try {
      const values = Object.fromEntries(new FormData(form).entries());
      const data = { ...(record?.form_data || {}) };
      for (const field of fields) if (!core.has(field.name) && form.elements.namedItem(field.name)) data[field.name] = form.elements.namedItem(field.name).value;
      values.form_data = data;
      await request(id ? `/api/enquiries/${encodeURIComponent(id)}` : '/api/enquiries/create', { method: id ? 'PUT' : 'POST', body: JSON.stringify(values) });
      window.ellifoNavigate('/enquiries?saved=1');
    } catch (err) { error.textContent = err.message; error.hidden = false; error.scrollIntoView({ behavior: 'smooth', block: 'center' }); }
    finally { save.disabled = false; }
  });
  init().catch((err) => { error.textContent = err.message; error.hidden = false; });
})();
