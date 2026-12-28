(() => {
  const page = document.querySelector('[data-lesson-plan-form-page]');
  const form = page?.querySelector('[data-plan-form]');
  if (!page || !form) return;

  const classSelect = form.querySelector('[data-form-class]');
  const subjectSelect = form.querySelector('[data-form-subject]');
  const teacherSelect = form.querySelector('[data-form-teacher]');
  const topicsInput = form.querySelector('[data-form-topics]');
  const notesInput = form.querySelector('[data-form-notes]');
  const referenceTitleInput = form.querySelector('[data-form-reference-title]');
  const referenceUrlInput = form.querySelector('[data-form-reference-url]');
  const attachmentInput = form.querySelector('[data-form-attachment]');
  const attachmentHint = form.querySelector('[data-form-attachment-hint]');
  const existingFiles = form.querySelector('[data-form-existing-files]');
  const errorBox = form.querySelector('[data-form-error]');
  const params = new URLSearchParams(window.location.search);
  const planId = page.dataset.planId || params.get('id');
  let plan = null;
  let standards = [];
  let subjects = [];
  let teachers = [];
  let originalTopics = '';
  let originalNotes = '';
  let originalReferenceUrl = '';
  let originalReferenceTitle = '';

  const rows = (value) => Array.isArray(value) ? value : Array.isArray(value?.items) ? value.items : Array.isArray(value?.content) ? value.content : [];
  const escapeHtml = (value) => String(value ?? '').replace(/[&<>"']/g, (char) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[char]);
  async function request(url, options = {}) {
    const isFormData = options.body instanceof FormData;
    const response = await fetch(url, { credentials: 'same-origin', headers: { Accept: 'application/json', ...(options.body && !isFormData ? { 'Content-Type': 'application/json' } : {}) }, ...options });
    const result = await response.json().catch(() => null);
    if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`);
    return result?.data ?? result;
  }
  function updateSubjects(selected = '') {
    const options = subjects.filter((subject) => !classSelect.value || String(subject.standard_id) === String(classSelect.value));
    subjectSelect.replaceChildren(new Option('Select subject', ''));
    options.forEach((subject) => subjectSelect.add(new Option(subject.name || `Subject ${subject.id}`, String(subject.id))));
    if (selected && options.some((subject) => String(subject.id) === String(selected))) subjectSelect.value = String(selected);
  }
  function setField(name, value) {
    const field = form.elements.namedItem(name);
    if (field && value != null) field.value = value;
  }
  function renderExistingFiles(items = []) {
    existingFiles.innerHTML = items.length ? items.map((item) => `<div class="lesson-existing-file"><i class="iconsax icon-document-text-copy" aria-hidden="true"></i>${item.url ? `<a href="${escapeHtml(item.url)}" target="_blank" rel="noopener">${escapeHtml(item.file_name || item.title || 'Attachment')}</a>` : `<span>${escapeHtml(item.file_name || item.title || 'Attachment')}</span>`}</div>`).join('') : '';
  }
  async function loadOptions() {
    const [classResult, subjectResult, teacherResult] = await Promise.all([
      request('/api/standards/list'), request('/api/subjects/list'), request('/api/teachers/list'),
    ]);
    standards = rows(classResult);
    subjects = rows(subjectResult);
    teachers = rows(teacherResult).filter((teacher) => !teacher.role || String(teacher.role).toUpperCase() === 'TEACHER');
    classSelect.replaceChildren(new Option('Select class', ''));
    standards.forEach((item) => classSelect.add(new Option([item.class_name || item.className || `Class ${item.id}`, item.section].filter(Boolean).join(' - '), String(item.id))));
    updateSubjects();
    teacherSelect.replaceChildren(new Option('Select teacher', ''));
    teachers.forEach((item) => teacherSelect.add(new Option([item.first_name, item.last_name].filter(Boolean).join(' ') || item.name || item.email || `Teacher ${item.id}`, String(item.id))));
  }
  async function loadPlan() {
    if (!planId) {
      setField('planned_date', params.get('date') || new Date().toLocaleDateString('en-CA'));
      const classId = params.get('standard_id');
      if (classId) classSelect.value = classId;
      updateSubjects(params.get('subject_id') || '');
      if (params.get('teacher_id')) teacherSelect.value = params.get('teacher_id');
      for (const [key, name] of [['timetable_id', 'timetable_id'], ['start_time', 'start_time'], ['end_time', 'end_time'], ['planned_duration_minutes', 'planned_duration_minutes']]) setField(key, params.get(name));
      return;
    }
    plan = await request(`/api/lesson-plans/${encodeURIComponent(planId)}`);
    ['standard_id', 'subject_id', 'teacher_id', 'title', 'description', 'learning_objectives', 'learning_outcomes', 'planned_date', 'start_time', 'end_time', 'planned_duration_minutes', 'section_id', 'timetable_id'].forEach((key) => setField(key, plan[key]));
    classSelect.value = String(plan.standard_id ?? '');
    updateSubjects(plan.subject_id);
    teacherSelect.value = String(plan.teacher_id ?? '');
    originalTopics = (plan.items || []).map((item) => item.title || '').filter(Boolean).join('\n');
    originalNotes = (plan.notes || []).map((note) => note.content || '').filter(Boolean).join('\n');
    originalReferenceUrl = plan.references?.[0]?.url || '';
    originalReferenceTitle = plan.references?.[0]?.title || '';
    topicsInput.value = originalTopics;
    notesInput.value = originalNotes;
    referenceTitleInput.value = plan.references?.[0]?.title || '';
    referenceUrlInput.value = originalReferenceUrl;
    attachmentHint.textContent = plan.attachments?.length ? `${plan.attachments.length} existing attachment(s) will be kept. Choose another file to add one.` : 'PDF, Word, PowerPoint, image, or text file. Up to 25 MB.';
    renderExistingFiles(plan.attachments || []);
  }
  function normalizedReference(item, index) {
    return { reference_type: item.reference_type || 'OTHER', title: item.title || 'Reference', description: item.description, url: item.url, book_title: item.book_title, author: item.author, edition: item.edition, chapter_or_page_range: item.chapter_or_page_range, syllabus_mapping_id: item.syllabus_mapping_id, syllabus_item_id: item.syllabus_item_id, sort_order: item.sort_order ?? index + 1, visibility: item.visibility || 'EVERYONE' };
  }
  function preserveItems() {
    return (plan?.items || []).map((item, index) => ({ source_type: item.source_type || 'CUSTOM', syllabus_mapping_id: item.syllabus_mapping_id ?? null, syllabus_item_id: item.syllabus_item_id ?? null, parent_id: item.parent_id ?? null, item_type: item.item_type || 'TOPIC', title: item.title, description: item.description, body_html: item.body_html, learning_objectives: item.learning_objectives, learning_outcomes: item.learning_outcomes, planned_minutes: item.planned_minutes, sort_order: item.sort_order ?? index + 1, teacher_notes: item.teacher_notes }));
  }
  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    errorBox.hidden = true;
    if (!form.reportValidity()) return;
    const save = form.querySelector('[data-form-save]');
    save.disabled = true;
    try {
      const values = Object.fromEntries(new FormData(form).entries());
      const topicText = topicsInput.value.trim();
      const noteText = notesInput.value.trim();
      const referenceUrl = referenceUrlInput.value.trim();
      const referenceTitle = referenceTitleInput.value.trim();
      for (const key of ['standard_id', 'section_id', 'subject_id', 'teacher_id', 'planned_duration_minutes', 'timetable_id']) values[key] = values[key] ? Number(values[key]) : null;
      delete values.plan_topics; delete values.plan_notes; delete values.reference_title; delete values.reference_url; delete values.material_file;
      values.items = topicText === originalTopics && plan ? preserveItems() : topicText.split(/\r?\n/).map((title) => title.trim()).filter(Boolean).map((title, index) => ({ source_type: 'CUSTOM', item_type: 'TOPIC', title, sort_order: index + 1 }));
      const oldReferences = plan?.references || [];
      values.references = plan && referenceUrl === originalReferenceUrl && referenceTitle === originalReferenceTitle ? oldReferences.map(normalizedReference) : (referenceTitle || referenceUrl) ? [{ reference_type: 'OTHER', title: referenceTitle || 'Reference', url: referenceUrl || null, sort_order: 1 }, ...oldReferences.slice(1).map(normalizedReference)] : oldReferences.slice(originalReferenceUrl || originalReferenceTitle ? 1 : 0).map(normalizedReference);
      values.notes = noteText === originalNotes && plan ? (plan.notes || []).map((note) => ({ content: note.content, visibility: note.visibility || 'TEACHER_ONLY' })) : noteText ? [{ content: noteText, visibility: 'TEACHER_ONLY' }] : [];
      values.attachments = (plan?.attachments || []).map((item, index) => ({ attachment_type: item.attachment_type || 'ATTACHMENT', purpose: item.purpose || 'ATTACHMENT', title: item.title || item.file_name, description: item.description, url: item.url, file_key: item.file_key, file_name: item.file_name, file_type: item.file_type, file_size: item.file_size, video_id: item.video_id, visibility: item.visibility || 'EVERYONE', sort_order: item.sort_order ?? index + 1 }));
      if (attachmentInput.files?.[0]) {
        const upload = new FormData(); upload.append('file', attachmentInput.files[0]);
        const item = await request('/api/lesson-plans/attachments', { method: 'POST', body: upload });
        values.attachments.push({ attachment_type: 'ATTACHMENT', purpose: 'ATTACHMENT', title: item.file_name, file_key: item.file_key, file_name: item.file_name, file_type: item.file_type, file_size: Number(item.file_size) || null, visibility: 'EVERYONE', sort_order: values.attachments.length + 1 });
      }
      await request(planId ? `/api/lesson-plans/${encodeURIComponent(planId)}` : '/api/lesson-plans/create', { method: planId ? 'PUT' : 'POST', body: JSON.stringify(values) });
      window.location.assign('/lesson-plans?saved=1');
    } catch (error) {
      errorBox.textContent = error.message;
      errorBox.hidden = false;
      errorBox.scrollIntoView({ behavior: 'smooth', block: 'center' });
    } finally { save.disabled = false; }
  });
  classSelect.addEventListener('change', () => updateSubjects());
  loadOptions().then(loadPlan).catch((error) => { errorBox.textContent = error.message; errorBox.hidden = false; });
})();
