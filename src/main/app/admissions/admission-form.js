(() => {
  const root = document.querySelector('[data-admission-form-page]');
  const form = root?.querySelector('[data-admission-form]');
  if (!root || !form) return;
  const fieldsHost = form.querySelector('[data-admission-fields]');
  const error = form.querySelector('[data-form-error]');
  const save = form.querySelector('[data-form-save]');
  const classOptions = form.querySelector('[data-admission-class-options]');
  const id = root.dataset.admissionId || new URLSearchParams(location.search).get('id');
  const core = new Set(['first_name', 'last_name', 'phone', 'email', 'date_of_birth', 'gender', 'class_applied', 'status', 'notes', 'standard_id', 'source_enquiry_id']);
  let record = null;
  let fields = [];
  let standards = [];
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
    let control;
    if (String(field.type).toLowerCase() === 'select') {
      const defaultOptions = { gender: ['Female', 'Male', 'Other'], blood_group: ['A+', 'A-', 'B+', 'B-', 'AB+', 'AB-', 'O+', 'O-'], admission_type: ['Regular', 'RTE'], transport_mode: ['School bus', 'Private', 'Walking', 'Other'], social_category: ['General', 'SC', 'ST', 'OBC', 'Other'] };
      const options = Array.isArray(field.options) && field.options.length ? field.options : (defaultOptions[name] || []);
      control = `<select name="${esc(name)}" data-config-field="${esc(name)}" ${field.required ? 'required' : ''}><option value="">Select ${esc(field.label || 'option').toLowerCase()}</option>${options.map((option) => { const valueOf = typeof option === 'object' ? option.value : option; const text = typeof option === 'object' ? option.label || option.value : option; return `<option value="${esc(valueOf)}" ${String(valueOf) === String(value) ? 'selected' : ''}>${esc(text)}</option>`; }).join('')}</select>`;
    } else if (String(field.type).toLowerCase() === 'boolean') {
      control = `<select name="${esc(name)}" data-config-field="${esc(name)}" ${field.required ? 'required' : ''}><option value="">Choose</option><option value="true" ${String(value) === 'true' ? 'selected' : ''}>Yes</option><option value="false" ${String(value) === 'false' ? 'selected' : ''}>No</option></select>`;
    } else if (type === 'textarea') control = `<textarea name="${esc(name)}" data-config-field="${esc(name)}" rows="3" ${field.required ? 'required' : ''}>${esc(value)}</textarea>`;
    else control = `<input name="${esc(name)}" data-config-field="${esc(name)}" type="${type}" value="${esc(value)}" ${field.required ? 'required' : ''} />`;
    if (name === 'class_applied') control = `<input name="class_applied" data-config-field="class_applied" list="admission-classes" value="${esc(value)}" placeholder="Select or enter class" ${field.required ? 'required' : ''} />`;
    return `<label class="enrollment-field${wide}"><span>${esc(field.label || name)}${field.required ? ' <b>*</b>' : ''}</span>${control}</label>`;
  }
  async function init() {
    const [config, classes] = await Promise.all([request('/api/admissions/form-config'), request('/api/standards/list').catch(() => [])]);
    fields = (Array.isArray(config) ? config : []).sort((a, b) => Number(a.order || 0) - Number(b.order || 0));
    standards = Array.isArray(classes) ? classes : Array.isArray(classes?.data) ? classes.data : [];
    if (id) record = await request(`/api/admissions/${encodeURIComponent(id)}`);
    classOptions.replaceChildren(...standards.map((item) => new Option([item.class_name || item.className || `Class ${item.id}`, item.section, item.stream].filter(Boolean).join(' - '))));
    fieldsHost.innerHTML = fields.map((field) => renderField(field, record?.[field.name] ?? record?.form_data?.[field.name] ?? '')).join('');
    for (const name of ['first_name', 'last_name', 'phone', 'email', 'date_of_birth', 'gender', 'class_applied']) {
      const field = fields.find((item) => item.name === name);
      if (!field || field.enabled === false || form.elements.namedItem(name)) continue;
      fieldsHost.insertAdjacentHTML('beforeend', renderField({ ...field, enabled: true }, record?.[name] || '', true));
    }
    for (const key of ['status', 'notes', 'standard_id', 'source_enquiry_id']) { const input = form.elements.namedItem(key); if (input) input.value = record?.[key] ?? (key === 'status' ? 'PENDING' : ''); }
    const classInput = form.elements.namedItem('class_applied');
    if (record?.class_applied && classInput) classInput.value = record.class_applied;
    save.textContent = id ? 'Save changes' : 'Add admission';
  }
  form.addEventListener('change', (event) => {
    if (event.target.name !== 'class_applied') return;
    const match = standards.find((item) => [item.class_name || item.className, item.section, item.stream].filter(Boolean).join(' - ') === event.target.value);
    form.elements.namedItem('standard_id').value = match?.id || '';
  });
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
      for (const key of ['standard_id', 'source_enquiry_id']) values[key] = values[key] ? Number(values[key]) : null;
      values.status = values.status || 'PENDING';
      await request(id ? `/api/admissions/${encodeURIComponent(id)}` : '/api/admissions/create', { method: id ? 'PUT' : 'POST', body: JSON.stringify(values) });
      window.ellifoNavigate('/admissions?saved=1');
    } catch (err) { error.textContent = err.message; error.hidden = false; error.scrollIntoView({ behavior: 'smooth', block: 'center' }); }
    finally { save.disabled = false; }
  });
  init().catch((err) => { error.textContent = err.message; error.hidden = false; });
})();
