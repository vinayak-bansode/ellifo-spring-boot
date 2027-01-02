(() => {
  const root = document.getElementById('form-root');
  if (!root) return;
  const kind = root.dataset.formType;
  const token = encodeURIComponent(root.dataset.publicToken);
  const endpoint = `/public/${kind}/${token}`;
  const form = document.getElementById('public-form');
  const host = document.getElementById('public-form-sections');
  const status = document.getElementById('message');
  const submit = document.getElementById('public-form-submit');
  const loading = document.getElementById('form-loading');
  const controls = [];
  let ready = false, sending = false;
  const defaultOptions = {
    gender: ['MALE', 'FEMALE', 'OTHER'],
    blood_group: ['A+', 'A-', 'B+', 'B-', 'AB+', 'AB-', 'O+', 'O-'],
    source: ['ONLINE', 'WALK_IN', 'PHONE', 'REFERRAL', 'OTHER'],
    admission_type: ['NEW', 'TRANSFER', 'READMISSION'],
    transport_mode: ['SCHOOL_BUS', 'PRIVATE', 'PUBLIC', 'WALKING', 'OTHER'],
    social_category: ['GENERAL', 'SC', 'ST', 'OBC', 'OTHER'],
  };
  const node = (tag, text, className) => {
    const el = document.createElement(tag);
    if (text != null) el.textContent = text;
    if (className) el.className = className;
    return el;
  };
  function showError(message) {
    status.textContent = message; status.hidden = false; status.setAttribute('role', 'alert'); status.focus();
  }
  async function request(options = {}) {
    const response = await fetch(endpoint, { headers: { Accept: 'application/json', ...(options.body ? { 'Content-Type': 'application/json' } : {}) }, ...options });
    const payload = await response.json().catch(() => ({}));
    if (!response.ok || payload.success !== true) throw new Error(payload.message || 'This form is unavailable. Please try again.');
    return payload.data;
  }
  function brandSchool(school = {}) {
    const name = school.name || 'Your school';
    document.getElementById('school-name').textContent = name;
    document.title = `${kind === 'admission' ? 'Admission' : 'Enquiry'} form · ${name}`;
    const initial = document.getElementById('school-initial'); initial.textContent = name.trim().charAt(0).toUpperCase() || 'S';
    if (!school.logo_url) return;
    const image = document.getElementById('school-logo');
    try {
      const url = new URL(school.logo_url, window.location.origin);
      if (!['http:', 'https:'].includes(url.protocol)) return;
      const storedLogo = url.origin === window.location.origin && /^\/(?:api\/)?organizations\/assets\/logo\//.test(url.pathname);
      image.addEventListener('load', () => { image.hidden = false; initial.hidden = true; });
      image.addEventListener('error', () => { image.hidden = true; initial.hidden = false; });
      image.alt = `${name} logo`;
      image.src = storedLogo ? `/public/school/${token}/logo` : url.href;
    } catch (_) { /* Keep the school's initial when its logo is unavailable. */ }
  }
  function groupFor(name) {
    if (/^(parent_|father_|mother_)/.test(name)) return 'guardian';
    if (['phone', 'email', 'address', 'city', 'state', 'postal_code', 'country', 'alternate_phone'].includes(name)) return 'contact';
    if (['notes', 'remarks', 'message', 'disability_description'].includes(name)) return 'additional';
    if (['first_name', 'middle_name', 'last_name', 'student_name', 'date_of_birth', 'gender', 'blood_group'].includes(name)) return 'personal';
    return 'application';
  }
  function renderField(field, index) {
    const name = String(field.name || field.key);
    const type = String(field.type || 'text').toLowerCase();
    const label = node('label', field.label || name.replaceAll('_', ' '));
    const id = `public-field-${index}`;
    label.htmlFor = id;
    if (field.required) { const mark = node('b', ' *'); mark.setAttribute('aria-hidden', 'true'); label.append(mark); }
    let control;
    const options = Array.isArray(field.options) && field.options.length ? field.options : defaultOptions[name] || [];
    if (type === 'boolean' || type === 'checkbox') {
      control = node('select');
      [['', 'Choose an option'], ['true', 'Yes'], ['false', 'No']].forEach(([value, text]) => { const option = node('option', text); option.value = value; control.append(option); });
    } else if ((type === 'select' || type === 'dropdown') && (options.length || name === 'class_applied')) {
      control = node('select'); const placeholder = node('option', name === 'class_applied' ? (options.length ? 'Select a class' : 'No classes available') : 'Select an option'); placeholder.value = ''; control.append(placeholder);
      options.forEach(item => {
        const value = typeof item === 'object' && item !== null ? item.value ?? item.label : item;
        const text = typeof item === 'object' && item !== null ? item.label ?? item.value : String(item).replaceAll('_', ' ');
        const option = node('option', text); option.value = value; control.append(option);
      });
    } else if (type === 'textarea') {
      control = node('textarea'); control.rows = 3; label.className = 'public-field-wide';
    } else {
      control = node('input'); control.type = ['email', 'tel', 'date', 'number', 'url'].includes(type) ? type : 'text';
      if (control.type === 'number') control.step = 'any';
      control.placeholder = field.placeholder || `Enter ${String(field.label || name.replaceAll('_', ' ')).toLowerCase()}`;
    }
    control.id = id; control.name = name; control.required = field.required === true;
    const autocomplete = { first_name: 'given-name', middle_name: 'additional-name', last_name: 'family-name', phone: 'tel', email: 'email', address: 'street-address', city: 'address-level2', state: 'address-level1', postal_code: 'postal-code', country: 'country-name' }[name];
    if (autocomplete) control.autocomplete = autocomplete;
    label.append(control); controls.push({ control, type }); return label;
  }
  function renderFields(fields) {
    const enabled = fields.filter(field => field && field.enabled !== false && (field.name || field.key))
      .sort((a, b) => Number(a.order || 0) - Number(b.order || 0));
    if (!enabled.length) throw new Error('This form has no available fields. Please contact the school.');
    const groups = [
      ['personal', kind === 'admission' ? 'Student information' : 'Personal information', 'Basic details to help us know you better.'],
      ['contact', 'Contact information', 'How the school can reach you.'],
      ['guardian', 'Parent / guardian information', 'Contact details for the student’s family.'],
      ['application', kind === 'admission' ? 'Application information' : 'Enquiry details', 'Class preferences and other school information.'],
      ['additional', 'Additional information', 'Anything else you would like the school to know.'],
    ];
    host.replaceChildren(); let sectionNumber = 0;
    groups.forEach(([key, title, description]) => {
      const items = enabled.map((field, index) => ({ field, index })).filter(({ field }) => groupFor(String(field.name || field.key)) === key);
      if (!items.length) return;
      const section = node('section', null, 'record-form-section');
      const heading = node('div', null, 'record-section-heading');
      const copy = node('div'); copy.append(node('h2', title), node('p', description));
      heading.append(node('span', String(++sectionNumber).padStart(2, '0')), copy);
      const content = node('div', null, 'record-section-content'); const grid = node('div', null, 'record-fields');
      items.forEach(({ field, index }) => grid.append(renderField(field, index)));
      content.append(grid); section.append(heading, content); host.append(section);
    });
  }
  request().then(data => {
    brandSchool(data?.organization); renderFields(Array.isArray(data?.fields) ? data.fields : []);
    ready = true; form.hidden = false;
    controls.forEach(({ control }) => {
      if (control.tagName === 'SELECT') window.EllifoDropdowns?.enhance(control);
    });
  }).catch(error => showError(error.message)).finally(() => { loading.hidden = true; });
  form.addEventListener('submit', async event => {
    event.preventDefault(); if (!ready || sending || !form.reportValidity()) return;
    const values = controls.map(({ control, type }) => {
      let value = control.value;
      if (value !== '' && (type === 'boolean' || type === 'checkbox')) value = value === 'true';
      if (value !== '' && type === 'number') value = Number(value);
      return [control.name, value];
    });
    sending = true; submit.disabled = true; const originalText = submit.textContent; submit.textContent = 'Submitting…'; status.hidden = true;
    try {
      await request({ method: 'POST', body: JSON.stringify(Object.fromEntries(values)) });
      form.hidden = true;
      document.getElementById('public-success-message').textContent = kind === 'admission' ? 'Your admission application has been submitted.' : 'Your enquiry has been submitted.';
      const success = document.getElementById('public-form-success'); success.hidden = false; success.focus();
    } catch (error) { showError(error.message); }
    finally { sending = false; submit.disabled = false; submit.textContent = originalText; }
  });
})();
