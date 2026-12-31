(() => {
  const page = document.querySelector('[data-page-path="/study-materials"]');
  if (!page) return;

  const $ = (selector, scope = page) => scope.querySelector(selector);
  const head = $('[data-module-head]');
  const body = $('[data-module-body]');
  const loading = $('[data-module-loading]');
  const empty = $('[data-module-empty]');
  const wrap = $('[data-module-table-wrap]');
  const feedback = $('[data-module-feedback]');
  const dataView = $('[data-module-data-view]');
  const dialog = document.querySelector('[data-module-dialog]');
  const form = dialog?.querySelector('[data-module-form]');
  const classSelect = form?.querySelector('[data-material-class]');
  const subjectSelect = form?.querySelector('[data-material-subject]');
  const typeSelect = form?.querySelector('[data-material-type]');
  const fileInput = form?.querySelector('[data-material-file]');
  const fileHint = form?.querySelector('[data-material-file-hint]');
  const previewDialog = document.querySelector('[data-material-preview]');
  const previewContent = previewDialog?.querySelector('[data-preview-content]');
  const previewTitle = previewDialog?.querySelector('[data-preview-title]');
  const previewType = previewDialog?.querySelector('[data-preview-type]');
  const previewDownload = previewDialog?.querySelector('[data-preview-download]');
  const search = $('[data-module-search]');
  const classFilter = $('[data-material-class-filter]');
  const subjectFilter = $('[data-material-subject-filter]');
  const pageSize = $('[data-module-page-size]');
  const pagination = $('[data-module-pagination]');
  const pageSummary = $('[data-module-page-summary]');
  const pageLabel = $('[data-module-page-label]');
  const previous = $('[data-module-previous]');
  const next = $('[data-module-next]');
  const exportButton = $('[data-module-export]');
  const pageSizeLabel = pageSize?.closest('.module-page-size');
  let materials = [];
  let editingId = null;
  let currentPage = 1;
  let standards = [];
  let subjects = [];

  async function request(url, options = {}) {
    const isFormData = options.body instanceof FormData;
    const response = await fetch(url, {
      credentials: 'same-origin',
      headers: {
        Accept: 'application/json',
        ...(options.body && !isFormData ? { 'Content-Type': 'application/json' } : {}),
      },
      ...options,
    });
    const result = await response.json().catch(() => null);
    if (!response.ok || result?.success === false) {
      throw new Error(result?.message || `Request failed (${response.status}).`);
    }
    return result?.data ?? result;
  }

  function notify(message, isError = false) {
    if (typeof window.showToast === 'function') {
      window.showToast(message, isError ? 'error' : 'success');
      return;
    }
    feedback.textContent = message;
    feedback.classList.toggle('error', isError);
    feedback.hidden = false;
  }

  function visibleMaterials() {
    const query = search.value.trim().toLocaleLowerCase();
    return materials.filter((item) => [
      item.title, item.description, item.standard_name, item.standard_id,
      item.subject_name, item.subject_id, item.material_type, item.file_name,
    ].some((value) => String(value ?? '').toLocaleLowerCase().includes(query))
      && (!classFilter.value || String(item.standard_id) === classFilter.value)
      && (!subjectFilter.value || String(item.subject_id) === subjectFilter.value));
  }

  function materialLabel(item, kind) {
    const id = kind === 'class' ? item.standard_id : item.subject_id;
    const direct = kind === 'class' ? item.standard_name : item.subject_name;
    if (direct) return direct;
    const option = (kind === 'class' ? standards : subjects).find((entry) => String(entry.id) === String(id));
    if (!option) return id ?? '—';
    if (kind === 'class') return [option.class_name || option.className || `Class ${option.id}`, option.section, option.stream].filter(Boolean).join(' - ');
    return option.name || option.subject_name || id;
  }

  function editMaterial(item = null) {
    if (!dialog || !form) return;
    editingId = item?.id ?? null;
    form.reset();
    form.querySelector('[data-module-dialog-error]').hidden = true;
    fileInput.value = '';
    if (item) {
      for (const key of ['title', 'description', 'link_url', 'file_url', 'file_name', 'file_type', 'file_size']) {
        const input = form.elements.namedItem(key);
        if (input) input.value = item[key] ?? '';
      }
      classSelect.value = String(item.standard_id ?? '');
      updateSubjects(String(item.subject_id ?? ''));
      typeSelect.value = normalizeType(item.material_type);
      fileHint.textContent = item.file_name ? `Current file: ${item.file_name}. Choose a replacement if needed.` : 'Choose a file to upload.';
    } else {
      classSelect.value = '';
      updateSubjects();
      typeSelect.value = 'FILE';
      fileHint.textContent = 'Choose a file to upload.';
    }
    syncTypeFields();
    dialog.querySelector('[data-module-dialog-eyebrow]').textContent = 'STUDY MATERIAL';
    dialog.querySelector('[data-module-dialog-title]').textContent = item ? 'Edit study material' : 'Add study material';
    dialog.querySelector('[data-module-dialog-save]').textContent = item ? 'Save changes' : 'Save material';
    dialog.showModal();
  }

  function normalizeType(value) {
    const type = String(value ?? '').toUpperCase();
    if (type === '0') return 'YOUTUBE';
    if (type === '1' || type === '3') return 'LINK';
    return ['FILE', 'PDF', 'VIDEO', 'YOUTUBE', 'LINK'].includes(type) ? type : 'FILE';
  }

  function displayType(item) {
    const type = normalizeType(item.material_type);
    const resource = item.file_url || item.link_url || '';
    if (type === 'FILE' && (/\.pdf(?:[?#]|$)/i.test(resource) || /application\/pdf/i.test(item.file_type || ''))) return 'PDF';
    if (type === 'FILE' && (/\.(mp4|webm|mov)(?:[?#]|$)/i.test(resource) || /^video\//i.test(item.file_type || ''))) return 'VIDEO';
    return type;
  }

  function typeLabel(type) {
    return ({ YOUTUBE: 'YouTube', PDF: 'PDF', VIDEO: 'Video', LINK: 'Web link', FILE: 'File' })[type] || 'File';
  }

  function typeIcon(type) {
    const ns = 'http://www.w3.org/2000/svg';
    const svg = document.createElementNS(ns, 'svg');
    svg.setAttribute('viewBox', '0 0 24 24');
    svg.setAttribute('aria-hidden', 'true');
    svg.setAttribute('focusable', 'false');
    const add = (tag, attrs) => {
      const node = document.createElementNS(ns, tag);
      Object.entries(attrs).forEach(([key, value]) => node.setAttribute(key, value));
      svg.append(node);
    };
    if (type === 'YOUTUBE') {
      add('rect', { x: '2', y: '4.5', width: '20', height: '15', rx: '4', fill: 'currentColor' });
      add('path', { d: 'M10 8.5 16 12l-6 3.5z', fill: 'var(--color-white)' });
    } else if (type === 'PDF') {
      add('path', { d: 'M6 2.5h8l5 5v13.8H6z', fill: 'none', stroke: 'currentColor', 'stroke-width': '1.8', 'stroke-linejoin': 'round' });
      add('path', { d: 'M14 2.8v5h4.8M8.2 15.2h7.6M8.2 18h5.2', fill: 'none', stroke: 'currentColor', 'stroke-width': '1.5', 'stroke-linecap': 'round' });
    } else if (type === 'VIDEO') {
      add('circle', { cx: '12', cy: '12', r: '9', fill: 'none', stroke: 'currentColor', 'stroke-width': '1.8' });
      add('path', { d: 'm10 8.5 6 3.5-6 3.5z', fill: 'currentColor' });
    } else if (type === 'LINK') {
      add('path', { d: 'M10 13.8 8.6 15.2a3.2 3.2 0 0 1-4.5-4.5l3.3-3.3a3.2 3.2 0 0 1 4.5 0M14 10.2l1.4-1.4a3.2 3.2 0 0 1 4.5 4.5l-3.3 3.3a3.2 3.2 0 0 1-4.5 0M8.8 15.2l6.4-6.4', fill: 'none', stroke: 'currentColor', 'stroke-width': '1.8', 'stroke-linecap': 'round', 'stroke-linejoin': 'round' });
    } else {
      add('path', { d: 'M6 2.5h8l5 5v13.8H6z', fill: 'none', stroke: 'currentColor', 'stroke-width': '1.8', 'stroke-linejoin': 'round' });
      add('path', { d: 'M14 2.8v5h4.8M8.5 12h7M8.5 15h7M8.5 18h4', fill: 'none', stroke: 'currentColor', 'stroke-width': '1.5', 'stroke-linecap': 'round' });
    }
    return svg;
  }

  function updateSubjects(selectedId = '') {
    const standardId = Number(classSelect.value);
    const available = subjects.filter((item) => Number(item.standard_id) === standardId);
    subjectSelect.replaceChildren(new Option(standardId ? 'Select subject' : 'Select a class first', ''));
    available.forEach((subject) => subjectSelect.add(new Option(subject.name, String(subject.id))));
    subjectSelect.disabled = !standardId;
    if (selectedId && available.some((subject) => String(subject.id) === selectedId)) subjectSelect.value = selectedId;
  }

  function syncTypeFields() {
    const type = typeSelect.value;
    const isLink = type === 'YOUTUBE' || type === 'LINK';
    form.querySelector('.material-link-field').hidden = !isLink;
    form.querySelector('.material-upload-field').hidden = isLink;
    form.elements.namedItem('link_url').required = type === 'YOUTUBE' || type === 'LINK';
    form.querySelectorAll('[data-material-kind]').forEach((button) => {
      const active = button.dataset.materialKind === type || (type === 'PDF' && button.dataset.materialKind === 'FILE');
      button.classList.toggle('active', active);
      button.setAttribute('aria-pressed', String(active));
    });
  }

  async function loadOptions() {
    const [standardData, subjectData] = await Promise.all([
      request('/api/standards/list'),
      request('/api/subjects/list'),
    ]);
    standards = Array.isArray(standardData) ? standardData : [];
    subjects = Array.isArray(subjectData) ? subjectData : [];
    classFilter.replaceChildren(new Option('Filter Class', ''));
    standards.forEach((standard) => classFilter.add(new Option(
      [standard.class_name || standard.className || `Class ${standard.id}`, standard.section, standard.stream].filter(Boolean).join(' - '), String(standard.id))));
    subjectFilter.replaceChildren(new Option('Filter Subject', ''));
    subjects.forEach((subject) => subjectFilter.add(new Option(subject.name, String(subject.id))));
    classSelect.replaceChildren(new Option('Select class', ''));
    standards.forEach((standard) => classSelect.add(new Option(
      [standard.class_name || standard.className || `Class ${standard.id}`, standard.section, standard.stream].filter(Boolean).join(' - '),
      String(standard.id),
    )));
  }

  function youtubeId(value) {
    try {
      const url = new URL(value);
      const host = url.hostname.replace(/^www\./, '').toLowerCase();
      if (host === 'youtu.be') return url.pathname.split('/').filter(Boolean)[0] || '';
      if (host === 'youtube.com' || host === 'm.youtube.com' || host === 'youtube-nocookie.com') {
        if (url.pathname === '/watch') return url.searchParams.get('v') || '';
        const parts = url.pathname.split('/').filter(Boolean);
        if (['embed', 'shorts', 'live'].includes(parts[0])) return parts[1] || '';
      }
    } catch (_) { /* Invalid URL is handled by form validation. */ }
    return '';
  }

  function openPreview(item) {
    const type = normalizeType(item.material_type);
    const resource = item.file_url || item.link_url || '';
    previewTitle.textContent = item.title || 'Study material';
    previewType.textContent = typeLabel(displayType(item));
    previewContent.replaceChildren();
    if (resource && !/^(https?:\/\/|\/)/i.test(resource)) {
      notify('This resource URL is not supported.', true);
      return;
    }
    previewDownload.removeAttribute('download');
    previewDownload.textContent = type === 'LINK' ? 'Open link' : 'Download';
    previewDownload.target = type === 'LINK' ? '_blank' : '_self';
    let viewUrl = resource;
    if (type === 'YOUTUBE') {
      const id = youtubeId(item.link_url || item.file_url || '');
      if (!id) return notify('This YouTube URL is not valid.', true);
      viewUrl = `https://www.youtube-nocookie.com/embed/${encodeURIComponent(id)}`;
      const frame = document.createElement('iframe');
      frame.src = viewUrl;
      frame.title = item.title || 'YouTube study video';
      frame.allow = 'accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share';
      frame.allowFullscreen = true;
      frame.referrerPolicy = 'strict-origin-when-cross-origin';
      previewContent.append(frame);
    } else if (type === 'VIDEO' || /^video\//i.test(item.file_type || '') || /\.(mp4|webm|mov)(\?|#|$)/i.test(resource)) {
      const video = document.createElement('video');
      video.controls = true;
      video.preload = 'metadata';
      video.src = resource;
      previewContent.append(video);
    } else if (type === 'PDF' || /\.pdf(\?|#|$)/i.test(resource) || /application\/pdf/i.test(item.file_type || '')) {
      const frame = document.createElement('iframe');
      frame.src = `${resource}#toolbar=1&navpanes=0`;
      frame.title = item.title || 'PDF study material';
      previewContent.append(frame);
    } else if (/^image\//i.test(item.file_type || '') || /\.(png|jpe?g|gif|webp)(\?|#|$)/i.test(resource)) {
      const image = document.createElement('img');
      image.src = resource;
      image.alt = item.title || 'Study material image';
      previewContent.append(image);
    } else if (type === 'LINK') {
      const message = document.createElement('p');
      message.textContent = 'Open this web resource in a new tab.';
      previewContent.append(message);
    } else {
      previewContent.innerHTML = '<p>This file cannot be previewed in the browser. Use Download to open it in a compatible app.</p>';
    }
    previewDownload.href = resource || '#';
    if (type !== 'LINK' && item.file_name) previewDownload.download = item.file_name;
    previewDownload.hidden = !resource || type === 'YOUTUBE';
    previewDialog.showModal();
  }

  async function deleteMaterial(item, button) {
    if (!window.confirm(`Delete material “${item.title}”?`)) return;
    button.disabled = true;
    try {
      await request(`/api/study-materials/${encodeURIComponent(item.id)}`, { method: 'DELETE' });
      notify('Study material deleted.');
      await loadMaterials();
    } catch (error) {
      notify(error.message, true);
    } finally {
      button.disabled = false;
    }
  }

  function renderMaterials() {
    const items = visibleMaterials();
    const perPage = Math.max(1, Number(pageSize.value) || 10);
    const pageCount = Math.max(1, Math.ceil(items.length / perPage));
    currentPage = Math.min(currentPage, pageCount);
    const start = (currentPage - 1) * perPage;
    const visible = items.slice(start, start + perPage);
    head.innerHTML = '<tr><th>#</th><th>Title &amp; Details</th><th>Class &amp; Subject</th><th>Material / Link</th><th>Uploaded By</th><th>Actions</th></tr>';
    body.replaceChildren();
    visible.forEach((item, index) => {
      const row = document.createElement('tr');
      const number = document.createElement('td'); number.className = 'study-material-row-number'; number.textContent = String(start + index + 1); row.append(number);
      const title = document.createElement('td');
      title.className = 'study-material-title';
      const name = document.createElement('strong');
      name.textContent = item.title || 'Untitled material';
      const type = displayType(item);
      const badge = document.createElement('span');
      badge.className = `study-material-type-badge type-${type.toLowerCase()}`;
      badge.append(typeIcon(type), document.createTextNode(typeLabel(type)));
      title.append(name);
      title.append(badge);
      if (item.description) {
        const description = document.createElement('small');
        description.textContent = item.description;
        title.append(description);
      }
      row.append(title);
      const classSubject = document.createElement('td'); classSubject.className = 'study-material-class-subject';
      const subjectName = subjects.find((subject) => String(subject.id) === String(item.subject_id))?.name || materialLabel(item, 'subject');
      const subject = document.createElement('strong'); subject.textContent = subjectName || '—';
      const standard = document.createElement('small'); standard.textContent = materialLabel(item, 'class') || '—';
      classSubject.append(subject, standard); row.append(classSubject);
      const resourceCell = document.createElement('td');
      const resourceUrl = item.file_url || item.link_url;
      if (resourceUrl) {
        const preview = document.createElement('button');
        preview.type = 'button';
        preview.className = `study-material-preview-button type-${type.toLowerCase()}`;
        const resourceCopy = document.createElement('span'); resourceCopy.className = 'study-material-resource-copy';
        const resourceName = document.createElement('strong');
        try { resourceName.textContent = new URL(resourceUrl, window.location.origin).hostname.replace(/^www\./, ''); } catch (_) { resourceName.textContent = item.file_name || typeLabel(type); }
        const resourceHint = document.createElement('small'); resourceHint.textContent = type === 'YOUTUBE' || type === 'VIDEO' ? 'Open video' : type === 'PDF' ? 'Read document' : type === 'LINK' ? 'Open link' : 'Open file';
        const openIcon = document.createElement('i'); openIcon.className = 'iconsax icon-export-3'; openIcon.setAttribute('aria-hidden', 'true');
        preview.append(typeIcon(type), resourceCopy); resourceCopy.append(resourceName, resourceHint); preview.append(openIcon);
        preview.addEventListener('click', () => openPreview(item));
        resourceCell.append(preview);
      } else {
        resourceCell.textContent = '—';
      }
      row.append(resourceCell);
      const uploader = document.createElement('td'); uploader.className = 'study-material-uploader';
      const creatorName = [item.Creator?.first_name, item.Creator?.last_name].filter(Boolean).join(' ');
      uploader.textContent = item.uploaded_by_name || item.teacher_name || item.created_by_name || item.uploader_name || creatorName || '—'; row.append(uploader);
      const actionCell = document.createElement('td');
      actionCell.className = 'study-material-action-cell';
      const actionGroup = document.createElement('div');
      actionGroup.className = 'study-material-actions';
      actionCell.append(actionGroup);
      const play = document.createElement('button'); play.type = 'button'; play.className = 'study-material-play'; play.setAttribute('aria-label', `Open ${item.title || 'study material'}`); play.innerHTML = '<i class="iconsax icon-play" aria-hidden="true"></i>'; play.addEventListener('click', () => openPreview(item));
      const edit = document.createElement('button'); window.EllifoPermissions.guard(edit, 'EDIT_STUDY_MATERIAL');
      edit.type = 'button';
      edit.className = 'secondary-button study-material-edit';
      edit.setAttribute('aria-label', `Edit ${item.title || 'study material'}`); edit.innerHTML = '<i class="iconsax icon-edit-2" aria-hidden="true"></i>';
      edit.addEventListener('click', () => editMaterial(item));
      const remove = document.createElement('button'); window.EllifoPermissions.guard(remove, 'DELETE_STUDY_MATERIAL');
      remove.type = 'button';
      remove.className = 'secondary-button danger study-material-delete';
      remove.setAttribute('aria-label', `Delete ${item.title || 'study material'}`); remove.innerHTML = '<i class="iconsax icon-trash" aria-hidden="true"></i>';
      remove.addEventListener('click', () => deleteMaterial(item, remove));
      actionGroup.append(play, edit, remove);
      row.append(actionCell);
      body.append(row);
    });
    const hasRows = visible.length > 0;
    wrap.hidden = !hasRows;
    empty.hidden = items.length > 0;
    empty.querySelector('[data-module-empty-title]').textContent = materials.length
      ? 'No study materials match your search'
      : 'No study materials yet';
    empty.querySelector('[data-module-empty-copy]').textContent = materials.length
      ? 'Try a different search term.'
      : 'Add a learning resource to share it with students.';
    pagination.hidden = items.length === 0;
    pageSummary.textContent = items.length
      ? `Showing ${start + 1}–${Math.min(start + perPage, items.length)} of ${items.length} materials`
      : 'No matching materials';
    pageLabel.textContent = `Page ${currentPage} of ${pageCount}`;
    previous.disabled = currentPage <= 1;
    next.disabled = currentPage >= pageCount;
    dataView.hidden = false;
  }

  async function loadMaterials() {
    loading.hidden = false;
    feedback.hidden = true;
    try {
      const result = await request('/api/study-materials/list');
      materials = Array.isArray(result) ? result : Array.isArray(result?.content) ? result.content : [];
      currentPage = 1;
      renderMaterials();
    } catch (error) {
      notify(error.message, true);
      wrap.hidden = true;
      empty.hidden = false;
      empty.querySelector('[data-module-empty-title]').textContent = 'Could not load study materials';
      empty.querySelector('[data-module-empty-copy]').textContent = error.message;
      dataView.hidden = false;
    } finally {
      loading.hidden = true;
    }
  }

  function exportMaterials() {
    const columns = ['Title', 'Class', 'Subject', 'Type', 'Description', 'File name', 'File URL', 'Link URL'];
    const quote = (value) => `"${String(value ?? '').replaceAll('"', '""')}"`;
    const rows = [columns, ...visibleMaterials().map((item) => [
      item.title, item.standard_name ?? item.standard_id, item.subject_name ?? item.subject_id,
      item.material_type, item.description, item.file_name, item.file_url, item.link_url,
    ])];
    const blob = new Blob([`\ufeff${rows.map((row) => row.map(quote).join(',')).join('\r\n')}`], { type: 'text/csv;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = 'study-materials.csv';
    document.body.append(link);
    link.click();
    link.remove();
    URL.revokeObjectURL(url);
  }

  form?.addEventListener('submit', async (event) => {
    event.preventDefault();
    const save = form.querySelector('[data-module-dialog-save]');
    const errorBox = form.querySelector('[data-module-dialog-error]');
    save.disabled = true;
    errorBox.hidden = true;
    try {
      const values = Object.fromEntries(new FormData(form).entries());
      delete values.material_file;
      values.standard_id = Number(values.standard_id);
      values.subject_id = Number(values.subject_id);
      if (!values.standard_id || !values.subject_id || !values.title?.trim()) {
        throw new Error('Choose a class and subject, and enter a title.');
      }
      values.material_type = normalizeType(values.material_type);
      const isLink = values.material_type === 'YOUTUBE' || values.material_type === 'LINK';
      if (isLink && !values.link_url?.trim()) throw new Error('Enter the resource URL.');
      if (!isLink && fileInput.files?.[0]) {
        const upload = await request('/api/study-materials/upload', {
          method: 'POST',
          body: (() => { const data = new FormData(); data.append('file', fileInput.files[0]); return data; })(),
        });
        Object.assign(values, upload);
      }
      if (!isLink && !values.file_url) throw new Error('Choose a file to upload.');
      if (isLink) {
        values.file_url = '';
        values.file_name = '';
        values.file_type = '';
        values.file_size = '';
      } else values.link_url = '';
      const editing = editingId != null;
      await request(editing ? `/api/study-materials/${encodeURIComponent(editingId)}` : '/api/study-materials/create', {
        method: editing ? 'PUT' : 'POST',
        body: JSON.stringify(values),
      });
      dialog.close();
      notify(editing ? 'Study material updated.' : 'Study material created.');
      await loadMaterials();
    } catch (error) {
      errorBox.textContent = error.message;
      errorBox.hidden = false;
    } finally {
      save.disabled = false;
    }
  });

  const add = $('[data-module-add]');
  add.hidden = false;
  add.textContent = 'Add Study Material';
  add.addEventListener('click', () => editMaterial());
  document.querySelector('[data-module-refresh]')?.addEventListener('click', loadMaterials);
  dialog?.querySelector('[data-module-dialog-close]')?.addEventListener('click', () => dialog.close());
  dialog?.querySelector('[data-module-dialog-cancel]')?.addEventListener('click', () => dialog.close());
  classSelect?.addEventListener('change', () => updateSubjects());
  typeSelect?.addEventListener('change', syncTypeFields);
  form?.querySelectorAll('[data-material-kind]').forEach((button) => button.addEventListener('click', () => {
    typeSelect.value = button.dataset.materialKind; syncTypeFields();
  }));
  fileInput?.addEventListener('change', () => {
    if (fileInput.files?.[0]) fileHint.textContent = `Selected: ${fileInput.files[0].name}`;
    else fileHint.textContent = 'Choose a file to upload, or keep the existing one.';
  });
  previewDialog?.querySelectorAll('[data-preview-close]').forEach((button) => button.addEventListener('click', () => {
    previewContent.replaceChildren();
    previewDialog.close();
  }));
  previewDialog?.addEventListener('close', () => previewContent.replaceChildren());
  search.addEventListener('input', () => { currentPage = 1; renderMaterials(); });
  classFilter.addEventListener('change', () => { subjectFilter.replaceChildren(new Option('Filter Subject', '')); subjects.filter((subject) => !classFilter.value || String(subject.standard_id) === classFilter.value).forEach((subject) => subjectFilter.add(new Option(subject.name, String(subject.id)))); currentPage = 1; renderMaterials(); });
  subjectFilter.addEventListener('change', () => { currentPage = 1; renderMaterials(); });
  pageSize.addEventListener('change', () => { currentPage = 1; renderMaterials(); });
  previous.addEventListener('click', () => { currentPage = Math.max(1, currentPage - 1); renderMaterials(); });
  next.addEventListener('click', () => { currentPage += 1; renderMaterials(); });
  exportButton.addEventListener('click', exportMaterials);
  loadOptions().then(loadMaterials).catch((error) => {
    notify(`Could not load class and subject options: ${error.message}`, true);
    loadMaterials();
  });
})();
