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
      const remove = document.createElement('button');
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

  async function loadAudience(selected = []) {
    try {
      const data = rowsFrom(await request('/api/standards/list'));
      audience.replaceChildren(...data.map((standard) => {
      const option = document.createElement('option');
      option.value = String(standard.id);
      option.textContent = [standard.class_name || standard.className || `Class ${standard.id}`, standard.section]
        .filter(Boolean).join(' - ');
      option.selected = selected.map(String).includes(option.value);
      return option;
      }));
    } catch (_) {
      audience.replaceChildren();
    }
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
    } catch (loadError) {
      error.textContent = loadError.message || 'Could not load this event or announcement.';
      error.hidden = false;
    } finally {
      save.disabled = false;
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
  Promise.resolve(editorReady).then(() => {
    if (!id) save.disabled = false;
  });
  if (id) loadRecord();
  else loadAudience();
})();
