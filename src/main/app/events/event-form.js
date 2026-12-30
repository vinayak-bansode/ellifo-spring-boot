(() => {
  const root = document.querySelector('[data-event-form-page]');
  if (!root) return;
  const id = root.dataset.eventId || '';
  const form = root.querySelector('[data-event-form]');
  const audience = form.elements.namedItem('target_audience');
  form.elements.namedItem('color_code').value = window.EllifoTheme.color('primary-600');
  const filesInput = root.querySelector('[data-event-files]');
  const attachmentList = root.querySelector('[data-event-attachments]');
  const error = root.querySelector('[data-event-form-error]');
  const save = root.querySelector('[data-event-save]');
  const editorField = form.querySelector('#event-message');
  let attachments = [];
  let pendingFiles = [];
  save.textContent = id ? 'Save changes' : 'Publish';
  save.disabled = true;

  async function request(path, options = {}) {
    const headers = new Headers(options.headers || {});
    headers.set('Accept', 'application/json');
    if (options.body && !(options.body instanceof FormData)) headers.set('Content-Type', 'application/json');
    const response = await fetch(path.startsWith('/api/') ? path : `/api${path}`, {
      credentials: 'same-origin', ...options, headers,
    });
    const payload = await response.json().catch(() => ({}));
    if (!response.ok || payload.success === false) throw new Error(payload.message || `Request failed (${response.status}).`);
    return payload.data ?? payload;
  }

  function rowsFrom(value) {
    if (Array.isArray(value)) return value;
    if (!value || typeof value !== 'object') return [];
    for (const key of ['data', 'items', 'content', 'results', 'rows']) {
      const rows = rowsFrom(value[key]);
      if (rows.length) return rows;
    }
    return [];
  }

  function dateInput(value) {
    return String(value ?? '').slice(0, 10);
  }

  function sanitizeHtml(html) {
    const doc = new DOMParser().parseFromString(String(html ?? ''), 'text/html');
    doc.querySelectorAll('script,style,iframe,object,embed,form,svg,math').forEach((node) => node.remove());
    const allowed = new Set(['P','BR','DIV','SPAN','STRONG','B','EM','I','U','S','UL','OL','LI','BLOCKQUOTE','H1','H2','H3','H4','H5','H6','A','IMG','HR','TABLE','THEAD','TBODY','TR','TD','TH','SUB','SUP']);
    [...doc.body.querySelectorAll('*')].forEach((node) => {
      if (!allowed.has(node.tagName)) {
        node.replaceWith(...Array.from(node.childNodes));
        return;
      }
      [...node.attributes].forEach((attribute) => {
        const key = attribute.name.toLowerCase();
        if (key.startsWith('on') || key === 'srcdoc') node.removeAttribute(attribute.name);
        else if (key === 'href' && node.tagName === 'A' && !/^(https?:|mailto:|\/|#)/i.test(attribute.value.trim())) node.removeAttribute('href');
        else if (key === 'src' && node.tagName === 'IMG' && !/^(https?:|\/|data:image\/(png|jpe?g|gif|webp);base64,)/i.test(attribute.value.trim())) node.removeAttribute('src');
        else if (key === 'style') {
          const safe = attribute.value.split(';').filter((part) => {
            const [property, ...rest] = part.split(':');
            return ['color','background-color','text-align','font-weight','font-style','text-decoration','font-size'].includes(property?.trim().toLowerCase())
              && /^[#(),.%\w\s-]+$/.test(rest.join(':').trim());
          });
          if (safe.length) node.setAttribute('style', safe.join(';'));
          else node.removeAttribute('style');
        } else if (!['alt','title','width','height','style'].includes(key)) node.removeAttribute(attribute.name);
      });
      if (node.tagName === 'A' && node.hasAttribute('href')) node.setAttribute('rel', 'noopener noreferrer');
    });
    return doc.body.innerHTML;
  }

  function renderAttachments() {
    attachmentList.replaceChildren();
    const items = [
      ...attachments.map((file, index) => ({ file, source: 'saved', index })),
      ...pendingFiles.map((file, index) => ({ file: { name: file.name }, source: 'pending', index })),
    ];
    if (!items.length) {
      const note = document.createElement('p');
      note.className = 'event-attachments-empty';
      note.textContent = 'No attachments added.';
      attachmentList.append(note);
      return;
    }
    items.forEach(({ file, source, index }) => {
      const row = document.createElement('div');
      row.className = 'event-attachment-row';
      const name = document.createElement(file.url ? 'a' : 'span');
      name.textContent = file.original_name || file.file_name || file.name || file.filename || 'Attachment';
      if (file.url) {
        name.href = file.url;
        name.target = '_blank';
        name.rel = 'noopener noreferrer';
      }
      const remove = document.createElement('button'); window.EllifoPermissions.guard(remove, 'ADD_EVENT|EDIT_EVENT');
      remove.type = 'button';
      remove.textContent = 'Remove';
      remove.addEventListener('click', () => {
        if (source === 'saved') attachments.splice(index, 1);
        else {
          pendingFiles.splice(index, 1);
          filesInput.value = '';
        }
        renderAttachments();
      });
      row.append(name, remove);
      attachmentList.append(row);
    });
  }

  const audienceDropdown = root.querySelector('[data-audience-dropdown]');
  const audienceSummary = root.querySelector('[data-audience-summary]');
  const audienceOptions = root.querySelector('[data-audience-options]');
  const audienceSearch = root.querySelector('[data-audience-search]');
  let audienceStandards = [];
  function classLabel(standard) {
    const name = String(standard.class_name || standard.className || standard.id);
    return /^class\s/i.test(name) ? name : `Class ${name}`;
  }
  function sectionLabel(standard) { return [standard.section, standard.stream].filter(Boolean).join(' · ') || 'All students'; }
  function selectedAudienceIds() { return new Set([...audience.selectedOptions].map(option => option.value)); }
  function setAudienceIds(ids) {
    [...audience.options].forEach(option => { option.selected = ids.has(option.value); });
    syncAudience();
  }
  function syncAudience() {
    const ids = selectedAudienceIds();
    const labels = [...new Set(audienceStandards.filter(row => ids.has(String(row.id))).map(classLabel))];
    audienceSummary.textContent = !ids.size ? 'Whole School' : labels.length <= 2 ? labels.join(', ') : `${labels.length} classes selected`;
    audienceSummary.title = !ids.size ? 'Whole School' : audienceStandards.filter(row => ids.has(String(row.id))).map(row => `${classLabel(row)} · ${sectionLabel(row)}`).join(', ');
    audienceOptions.querySelectorAll('[data-audience-id]').forEach(input => { input.checked = ids.has(input.dataset.audienceId); });
    audienceOptions.querySelectorAll('[data-audience-group]').forEach(input => {
      const groupIds = JSON.parse(input.dataset.audienceGroup);
      const count = groupIds.filter(id => ids.has(id)).length;
      input.checked = count === groupIds.length;
      input.indeterminate = count > 0 && count < groupIds.length;
    });
    const whole = audienceOptions.querySelector('[data-audience-whole]');
    if (whole) whole.checked = !ids.size;
  }
  function audienceCheckbox(label, onChange) {
    const row = document.createElement('label'); row.className = 'event-audience-option';
    const input = document.createElement('input'); input.type = 'checkbox';
    input.addEventListener('change', () => onChange(input));
    const text = document.createElement('span'); text.textContent = label;
    row.append(input, text); return { row, input };
  }
  function renderAudience() {
    audienceOptions.replaceChildren();
    const whole = audienceCheckbox('Whole School', () => setAudienceIds(new Set()));
    whole.input.dataset.audienceWhole = ''; audienceOptions.append(whole.row);
    const query = audienceSearch.value.trim().toLocaleLowerCase();
    const groups = new Map();
    audienceStandards.forEach(row => { const label = classLabel(row); if (!groups.has(label)) groups.set(label, []); groups.get(label).push(row); });
    let matches = 0;
    [...groups].sort(([a], [b]) => a.localeCompare(b, undefined, { numeric: true })).forEach(([label, rows]) => {
      if (query && !rows.some(row => `${label} ${sectionLabel(row)}`.toLocaleLowerCase().includes(query))) return;
      matches++;
      const fieldset = document.createElement('fieldset'); fieldset.className = 'event-audience-group';
      const legend = document.createElement('legend');
      const groupIds = rows.map(row => String(row.id));
      const group = audienceCheckbox(`${label} · ${rows.length} section${rows.length === 1 ? '' : 's'}`, input => {
        const ids = selectedAudienceIds(); groupIds.forEach(id => input.checked ? ids.add(id) : ids.delete(id)); setAudienceIds(ids);
      });
      group.input.dataset.audienceGroup = JSON.stringify(groupIds); legend.append(group.row); fieldset.append(legend);
      if (rows.length > 1 || rows[0].section || rows[0].stream) {
        const sections = document.createElement('div'); sections.className = 'event-audience-sections';
        [...rows].sort((a, b) => sectionLabel(a).localeCompare(sectionLabel(b))).forEach(standard => {
          const item = audienceCheckbox(sectionLabel(standard), input => {
            const ids = selectedAudienceIds(); input.checked ? ids.add(String(standard.id)) : ids.delete(String(standard.id)); setAudienceIds(ids);
          });
          item.input.dataset.audienceId = String(standard.id); sections.append(item.row);
        });
        fieldset.append(sections);
      }
      audienceOptions.append(fieldset);
    });
    if (!matches) { const empty = document.createElement('p'); empty.textContent = query ? 'No matching classes or sections.' : 'No classes are available.'; audienceOptions.append(empty); }
    syncAudience();
  }
  audienceSearch.addEventListener('input', renderAudience);
  root.querySelector('[data-audience-reset]').addEventListener('click', () => setAudienceIds(new Set()));
  root.querySelector('[data-audience-done]').addEventListener('click', () => { audienceDropdown.open = false; audienceDropdown.querySelector('summary').focus(); });
  audienceDropdown.addEventListener('keydown', event => {
    if (event.key === 'Escape') { event.preventDefault(); audienceDropdown.open = false; audienceDropdown.querySelector('summary').focus(); }
    if (event.key === 'Enter' && event.target === audienceSearch) event.preventDefault();
  });
  document.addEventListener('click', event => { if (!audienceDropdown.contains(event.target)) audienceDropdown.open = false; });
  async function loadAudience(selected = []) {
    const data = rowsFrom(await request('/api/standards/list'));
    const ids = new Set(selected.map(String));
    audienceStandards = [...new Map(data.map(row => [String(row.id), row])).values()];
    // Preserve saved recipients even if a class is no longer in the current list.
    ids.forEach(id => { if (!audienceStandards.some(row => String(row.id) === id)) audienceStandards.push({ id, class_name: `${id} (saved audience)` }); });
    audience.replaceChildren(...audienceStandards.map(standard => {
      const option = document.createElement('option'); option.value = String(standard.id);
      option.textContent = `${classLabel(standard)} · ${sectionLabel(standard)}`;
      option.selected = ids.has(option.value); return option;
    }));
    renderAudience();
  }

  const editorReady = window.tinymce ? window.tinymce.init({
    selector: '#event-message',
    height: 420,
    min_height: 320,
    menubar: 'edit insert view format table',
    plugins: 'advlist autolink charmap code directionality fullscreen image link lists preview searchreplace table wordcount',
    toolbar: 'undo redo | blocks fontsize | bold italic underline strikethrough | forecolor backcolor | alignleft aligncenter alignright alignjustify | bullist numlist outdent indent | link image table | removeformat | code preview fullscreen',
    browser_spellcheck: true,
    branding: false,
    promotion: false,
    content_style: '@import url("/product/assets/shared/theme-colors.css"); body { font-family: Inter, Arial, sans-serif; font-size: 14px; line-height: 1.6; color: var(--color-text); } img { max-width: 100%; height: auto; }',
  }).then((editors) => editors[0]).catch((editorError) => {
    error.textContent = `The rich text editor could not load: ${editorError.message || 'check its local assets.'}`;
    error.hidden = false;
    return null;
  }) : Promise.resolve(null);

  async function loadRecord() {
    if (!id) return;
    save.disabled = true;
    try {
      const [record] = await Promise.all([
        request(`/api/academic-planner/${encodeURIComponent(id)}`),
        editorReady,
      ]);
      for (const key of ['type', 'title', 'location', 'priority', 'status', 'color_code']) {
        if (form.elements.namedItem(key)) form.elements.namedItem(key).value = record[key] ?? '';
      }
      form.elements.namedItem('start_date').value = dateInput(record.start_date);
      form.elements.namedItem('end_date').value = dateInput(record.end_date);
      attachments = Array.isArray(record.attachments) ? [...record.attachments] : [];
      await loadAudience(record.target_audience || []);
      const editor = window.tinymce?.get('event-message');
      if (editor) editor.setContent(sanitizeHtml(record.body || ''));
      else editorField.value = record.body || '';
      renderAttachments();
      root.querySelector('[data-event-form-heading]').textContent = `Edit ${record.type?.toLowerCase() || 'event or announcement'}`;
      save.textContent = 'Save changes';
      save.disabled = false;
    } catch (loadError) {
      error.textContent = loadError.message || 'Could not load this event or announcement.';
      error.hidden = false;
    }
  }

  async function uploadSelectedFiles() {
    const selected = pendingFiles;
    if (!selected.length) return [];
    if (selected.length + attachments.length > 10) throw new Error('You can attach up to 10 files.');
    const formData = new FormData();
    selected.forEach((file) => formData.append('files', file));
    const uploaded = rowsFrom(await request('/api/academic-planner/attachments/upload', { method: 'POST', body: formData }));
    return uploaded;
  }

  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    error.hidden = true;
    const title = form.elements.namedItem('title').value.trim();
    const start = form.elements.namedItem('start_date').value;
    const end = form.elements.namedItem('end_date').value;
    if (!title) {
      error.textContent = 'Enter a title for this event or announcement.';
      error.hidden = false;
      return;
    }
    if (start && end && end < start) {
      error.textContent = 'End date must be on or after the start date.';
      error.hidden = false;
      return;
    }
    save.disabled = true;
    save.textContent = 'Saving…';
    try {
      const uploaded = await uploadSelectedFiles();
      attachments = [...attachments, ...uploaded];
      pendingFiles = [];
      filesInput.value = '';
      renderAttachments();
      const currentAttachments = [...attachments];
      const editor = window.tinymce?.get('event-message');
      const values = {
        type: form.elements.namedItem('type').value,
        title,
        body: sanitizeHtml(editor ? editor.getContent() : editorField.value),
        start_date: start || null,
        end_date: end || null,
        location: form.elements.namedItem('location').value.trim() || null,
        priority: form.elements.namedItem('priority').value || null,
        status: form.elements.namedItem('status').value,
        color_code: form.elements.namedItem('color_code').value || null,
        target_audience: [...audience.selectedOptions].map((option) => Number(option.value)),
        is_recurring: false,
        attachments: currentAttachments,
      };
      const saved = await request(id ? `/api/academic-planner/${encodeURIComponent(id)}` : '/api/academic-planner/create', {
        method: id ? 'PUT' : 'POST',
        body: JSON.stringify(values),
      });
      if (typeof window.showToast === 'function') window.showToast(id ? 'Changes saved.' : 'Event or announcement created.', 'success');
      window.location.assign(`/events/${encodeURIComponent(saved.id || id)}`);
    } catch (saveError) {
      error.textContent = saveError.message || 'Could not save this event or announcement.';
      error.hidden = false;
      save.disabled = false;
      save.textContent = id ? 'Save changes' : 'Publish';
    }
  });

  filesInput.addEventListener('change', () => {
    const files = [...filesInput.files];
    if (files.length + attachments.length > 10) {
      error.textContent = 'You can attach up to 10 files.';
      error.hidden = false;
      filesInput.value = '';
      return;
    }
    error.hidden = true;
    pendingFiles = files;
    renderAttachments();
  });

  renderAttachments();
  if (id) loadRecord();
  else Promise.all([editorReady, loadAudience()]).then(() => { save.disabled = false; }).catch(loadError => {
    error.textContent = loadError.message || 'Could not load the audience. Reload this page before saving.';
    error.hidden = false; save.disabled = true;
  });
})();
