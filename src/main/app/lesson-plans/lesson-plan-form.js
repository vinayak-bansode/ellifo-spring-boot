(() => {
  const page = document.querySelector('[data-lesson-plan-form-page]');
  const form = page?.querySelector('[data-plan-form]');
  if (!page || !form) return;

  const classSelect = form.querySelector('[data-form-class]');
  const subjectSelect = form.querySelector('[data-form-subject]');
  const teacherSelect = form.querySelector('[data-form-teacher]');
  const customTopicInput = form.querySelector('[data-form-custom-topic]');
  const chapterInput = form.querySelector('[data-form-chapter]');
  const lectureNoteInput = form.querySelector('[data-form-lecture-note]');
  const notesInput = form.querySelector('[data-form-notes]');
  const referenceTitleInput = form.querySelector('[data-form-reference-title]');
  const referenceUrlInput = form.querySelector('[data-form-reference-url]');
  const attachmentInput = form.querySelector('[data-form-attachment]');
  const attachmentHint = form.querySelector('[data-form-attachment-hint]');
  const existingFiles = form.querySelector('[data-form-existing-files]');
  const errorBox = form.querySelector('[data-form-error]');
  const libraryDialog = document.querySelector('[data-form-library-dialog]');
  const libraryMapping = libraryDialog.querySelector('[data-form-library-mapping]');
  const libraryTree = libraryDialog.querySelector('[data-form-library-tree]');
  const selectedTopicsEl = form.querySelector('[data-form-selected-topics]');
  const timetableLabel = form.querySelector('[data-form-timetable-label]');
  const timetableCopy = form.querySelector('[data-form-timetable-copy]');
  const timetableFields = ['planned_date', 'start_time', 'end_time', 'planned_duration_minutes'].map((name) => form.elements.namedItem(name));
  const formTabs = [...form.querySelectorAll('[data-form-tab]')];
  const formPanes = [...form.querySelectorAll('[data-form-tab-pane]')];
  const params = new URLSearchParams(window.location.search);
  const embedded = page.dataset.embedded === 'true';
  const planId = page.dataset.planId || params.get('id');
  let plan = null;
  let standards = [];
  let subjects = [];
  let teachers = [];
  let originalNotes = '';
  let originalReferenceUrl = '';
  let originalReferenceTitle = '';
  let syllabusMappings = [];
  let selectedSyllabusItems = [];
  let selectedCustomTopics = [];
  let lectureEditor = null;
  let lectureEditorStarting = false;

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
  function setTimetableAttached(id, label = '') {
    const attached=Boolean(id);timetableLabel.hidden=!attached;classSelect.disabled=attached;subjectSelect.disabled=attached;
    timetableFields.forEach((field)=>{if(field)field.readOnly=attached;});
    if(attached){const pieces=[label,standards.find((row)=>String(row.id)===String(classSelect.value))?.class_name,subjects.find((row)=>String(row.id)===String(subjectSelect.value))?.name,teacherSelect.selectedOptions[0]?.textContent,form.elements.namedItem('start_time').value&&form.elements.namedItem('end_time').value?`${form.elements.namedItem('start_time').value}–${form.elements.namedItem('end_time').value}`:''].filter(Boolean);timetableCopy.textContent=`Timetable period attached${pieces.length?` · ${pieces.join(' · ')}`:''}. Class, subject, and schedule are linked to this timetable slot.`;}
  }
  function setField(name, value) {
    const field = form.elements.namedItem(name);
    if (field && value != null) field.value = value;
  }
  function renderExistingFiles(items = []) {
    existingFiles.innerHTML = items.length ? items.map((item) => `<div class="lesson-existing-file"><i class="iconsax icon-document-text-copy" aria-hidden="true"></i>${item.url ? `<a href="${escapeHtml(item.url)}" target="_blank" rel="noopener">${escapeHtml(item.file_name || item.title || 'Attachment')}</a>` : `<span>${escapeHtml(item.file_name || item.title || 'Attachment')}</span>`}</div>`).join('') : '';
  }
  function setFormTab(name) {
    formTabs.forEach((button) => { const active = button.dataset.formTab === name; button.classList.toggle('active', active); button.setAttribute('aria-selected', String(active)); });
    formPanes.forEach((pane) => { pane.hidden = pane.dataset.formTabPane !== name; });
  }
  async function ensureLectureEditor() {
    if(lectureEditor||lectureEditorStarting||!window.tinymce)return lectureEditor;
    lectureEditorStarting=true;
    try{const editors=await window.tinymce.init({target:lectureNoteInput,height:340,min_height:260,menubar:'edit insert view format table',plugins:'advlist autolink charmap code directionality fullscreen image link lists preview searchreplace table wordcount',toolbar:'undo redo | blocks fontsize fontfamily | bold italic underline strikethrough | forecolor backcolor | alignleft aligncenter alignright alignjustify | bullist numlist outdent indent | link image table | removeformat | code preview fullscreen',browser_spellcheck:true,branding:false,promotion:false,base_url:'/product/assets/vendor/tinymce',content_style:'@import url("/product/assets/shared/theme-colors.css"); body { font-family: Inter, Arial, sans-serif; font-size: 14px; line-height: 1.6; color: var(--color-text); } img { max-width: 100%; height: auto; }'});lectureEditor=editors[0];}catch(error){errorBox.textContent=`The lecture note editor could not load: ${error.message}`;errorBox.hidden=false;}finally{lectureEditorStarting=false;}return lectureEditor;
  }
  function topicLabel(item) { return item.display_title || item.title || `Topic ${item.id}`; }
  function renderSelectedTopics() {
    selectedTopicsEl.replaceChildren();
    if (!selectedSyllabusItems.length && !selectedCustomTopics.length) { const empty = document.createElement('span'); empty.className = 'lesson-topic-empty'; empty.textContent = 'No topics added yet. Type a topic above or pick from the Syllabus Library.'; selectedTopicsEl.append(empty); return; }
    [...selectedSyllabusItems.map((item) => ({ item, source: 'syllabus' })), ...selectedCustomTopics.map((item) => ({ item, source: 'custom' }))].forEach(({item, source}) => {
      const itemName=source==='custom'?item:topicLabel(item);const chip = document.createElement('span'); chip.className = 'lesson-topic-chip'; chip.textContent = itemName;
      const remove = document.createElement('button'); window.EllifoPermissions.guard(remove, 'ADD_LESSON_PLAN|EDIT_LESSON_PLAN'); remove.type = 'button'; remove.setAttribute('aria-label', `Remove ${itemName}`); remove.textContent = '×';
      remove.addEventListener('click', () => { if(source==='custom') selectedCustomTopics=selectedCustomTopics.filter((current)=>current!==item); else selectedSyllabusItems = selectedSyllabusItems.filter((current) => current !== item); renderSelectedTopics(); });
      chip.append(remove); selectedTopicsEl.append(chip);
    });
  }
  function addCustomTopic() {
    const value=customTopicInput.value.trim();if(!value)return;
    if(selectedCustomTopics.includes(value)){customTopicInput.setCustomValidity('Topic already added');customTopicInput.reportValidity();return;}
    customTopicInput.setCustomValidity('');selectedCustomTopics.push(value);customTopicInput.value='';renderSelectedTopics();
  }
  function currentMappings() {
    return syllabusMappings.filter((mapping) => (!classSelect.value || String(mapping.standard_id ?? mapping.standard?.id) === String(classSelect.value)) && (!subjectSelect.value || String(mapping.subject_id ?? mapping.subject?.id) === String(subjectSelect.value)));
  }
  function refreshLibraryMappings() {
    const mappings = currentMappings(); libraryMapping.replaceChildren(new Option(mappings.length ? 'Select assigned syllabus' : 'No syllabus assigned for this class and subject', ''));
    libraryMapping.closest('label').hidden = mappings.length <= 1;
    mappings.forEach((mapping) => {
      const classLabel = mapping.standard?.display_name || mapping.standard?.class_name || standards.find((row) => String(row.id) === String(mapping.standard_id))?.class_name || `Class ${mapping.standard_id}`;
      const subjectLabel = mapping.subject?.name || subjects.find((row) => String(row.id) === String(mapping.subject_id))?.name || `Subject ${mapping.subject_id}`;
      libraryMapping.add(new Option(`${classLabel} · ${subjectLabel} · ${mapping.syllabus?.title || mapping.syllabus_title || 'Syllabus'}`, String(mapping.id)));
    });
    const className = standards.find((row) => String(row.id) === String(classSelect.value));
    const subjectName = subjects.find((row) => String(row.id) === String(subjectSelect.value));
    libraryDialog.querySelector('[data-form-library-subtitle]').textContent = `${[className?.class_name || className?.className, subjectName?.name].filter(Boolean).join(' · ')} · Select topics to add to this lesson plan.`;
    libraryTree.innerHTML = mappings.length ? '<p>Select an assigned syllabus to browse its units, chapters, and topics.</p>' : '<p>Choose a class and subject with an assigned syllabus to use the repository.</p>';
  }
  function renderLibraryTree(nodes, mapping, parentTitles = []) {
    libraryTree.replaceChildren();
    const selected = new Map();
    const append = (node, depth, ancestors) => {
      const row = document.createElement('label'); row.className = 'lesson-library-node'; row.style.setProperty('--depth', depth);
      const checkbox = document.createElement('input'); checkbox.type = 'checkbox'; checkbox.value = String(node.id);
      const title = document.createElement('span'); title.textContent = `${node.title || 'Untitled'}${node.children?.length ? ` (${node.children.length})` : ''}`;
      checkbox.addEventListener('change', () => checkbox.checked ? selected.set(String(node.id), { ...node, mappingId: mapping.syllabus_id ?? mapping.syllabus?.id, chapterTitle: [...ancestors, ...(String(node.item_type || node.itemType).toUpperCase() === 'CHAPTER' ? [node.title] : [])].filter(Boolean).at(-1) }) : selected.delete(String(node.id)));
      row.append(checkbox, title); libraryTree.append(row);
      (node.children || []).forEach((child) => append(child, depth + 1, [...ancestors, ...(String(node.item_type || node.itemType).toUpperCase() === 'CHAPTER' ? [node.title] : [])]));
    };
    nodes.forEach((node) => append(node, 0, parentTitles));
    return selected;
  }
  let librarySelection = new Map();
  async function loadLibraryTree() {
    const mapping = currentMappings().find((row) => String(row.id) === libraryMapping.value);
    if (!mapping) { refreshLibraryMappings(); return; }
    libraryTree.innerHTML = '<p>Loading syllabus…</p>';
    const syllabusId = mapping.syllabus_id ?? mapping.syllabus?.id;
    const result = await request(`/api/syllabi/${encodeURIComponent(syllabusId)}/tree?mapping_id=${encodeURIComponent(mapping.id)}`);
    const data = result?.data ?? result;
    librarySelection = renderLibraryTree(data.items || [], mapping);
  }
  async function addSelectedSyllabusTopics() {
    const mapping = currentMappings().find((row) => String(row.id) === libraryMapping.value);
    if (!mapping) return;
    const imported = [...librarySelection.values()].filter((item) => !selectedSyllabusItems.some((existing) => String(existing.syllabus_item_id ?? existing.syllabusItemId) === String(item.id) && String(existing.syllabus_mapping_id ?? existing.syllabusMappingId) === String(mapping.id)));
    for (const item of imported) {
      let blocks = [];
      try { const result = await request(`/api/syllabi/${encodeURIComponent(mapping.syllabus_id ?? mapping.syllabus?.id)}/items/${encodeURIComponent(item.id)}/blocks?mapping_id=${encodeURIComponent(mapping.id)}`); blocks = result?.blocks || []; } catch (_) {}
      const displayTitle = item.chapterTitle ? `${item.title} (${item.chapterTitle})` : item.title;
      selectedSyllabusItems.push({ source_type: 'SYLLABUS', syllabus_mapping_id: Number(mapping.id), syllabus_item_id: Number(item.id), item_type: item.item_type || item.itemType || 'TOPIC', title: displayTitle, description: item.description, learning_objectives: item.learning_objectives || item.learningObjectives, learning_outcomes: item.learning_outcomes || item.learningOutcomes, sort_order: selectedSyllabusItems.length + 1, _blocks: blocks });
    }
    renderSelectedTopics(); libraryDialog.close();
  }
  async function loadOptions() {
    const [classResult, subjectResult, teacherResult, mappingResult] = await Promise.all([
      request('/api/standards/list'), request('/api/subjects/list'), request('/api/teachers/list'), request('/api/syllabi/viewer/mappings').catch(() => []),
    ]);
    standards = rows(classResult);
    subjects = rows(subjectResult);
    teachers = rows(teacherResult).filter((teacher) => !teacher.role || String(teacher.role).toUpperCase() === 'TEACHER');
    syllabusMappings = rows(mappingResult);
    classSelect.replaceChildren(new Option('Select class', ''));
    standards.forEach((item) => classSelect.add(new Option([item.class_name || item.className || `Class ${item.id}`, item.section, item.stream].filter(Boolean).join(' - '), String(item.id))));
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
      setTimetableAttached(params.get('timetable_id'),params.get('period_name')||'');
      renderSelectedTopics();
      return;
    }
    plan = await request(`/api/lesson-plans/${encodeURIComponent(planId)}`);
    ['standard_id', 'subject_id', 'teacher_id', 'title', 'description', 'learning_objectives', 'learning_outcomes', 'planned_date', 'start_time', 'end_time', 'planned_duration_minutes', 'section_id', 'timetable_id'].forEach((key) => setField(key, plan[key]));
    classSelect.value = String(plan.standard_id ?? '');
    updateSubjects(plan.subject_id);
    teacherSelect.value = String(plan.teacher_id ?? '');
    setTimetableAttached(plan.timetable_id,plan.timetable?.period_name||plan.period_name||'');
      const customItems=(plan.items||[]).filter((item)=>String(item.source_type||'').toUpperCase()!=='SYLLABUS');
      selectedCustomTopics=customItems.filter((item)=>String(item.item_type||'').toUpperCase()!=='CHAPTER').map((item)=>item.title||'').filter(Boolean);
      chapterInput.value=customItems.find((item)=>String(item.item_type||'').toUpperCase()==='CHAPTER')?.title||'';
    selectedSyllabusItems = (plan.items || []).filter((item) => String(item.source_type || '').toUpperCase() === 'SYLLABUS').map((item) => ({ ...item }));
    renderSelectedTopics();
    originalNotes = (plan.notes || []).map((note) => note.content || '').filter(Boolean).join('\n');
    originalReferenceUrl = plan.references?.[0]?.url || '';
    originalReferenceTitle = plan.references?.[0]?.title || '';
    notesInput.value = originalNotes;
    referenceTitleInput.value = plan.references?.[0]?.title || '';
    referenceUrlInput.value = originalReferenceUrl;
    attachmentHint.textContent = plan.attachments?.length ? `${plan.attachments.length} existing attachment(s) will be kept. Choose another file to add one.` : 'PDF, Word, PowerPoint, image, or text file. Up to 25 MB.';
    renderExistingFiles(plan.attachments || []);
  }
  function normalizedReference(item, index) {
    return { reference_type: item.reference_type || 'OTHER', title: item.title || 'Reference', description: item.description, url: item.url, book_title: item.book_title, author: item.author, edition: item.edition, chapter_or_page_range: item.chapter_or_page_range, syllabus_mapping_id: item.syllabus_mapping_id, syllabus_item_id: item.syllabus_item_id, sort_order: item.sort_order ?? index + 1, visibility: item.visibility || 'EVERYONE' };
  }
  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    errorBox.hidden = true;
    if (!form.checkValidity()) { setFormTab('details'); form.reportValidity(); return; }
    const save = form.querySelector('[data-form-save]');
    save.disabled = true;
    try {
      const values = Object.fromEntries(new FormData(form).entries());
      values.description=lectureEditor?lectureEditor.getContent().trim():lectureNoteInput.value.trim();
      const noteText = notesInput.value.trim();
      const referenceUrl = referenceUrlInput.value.trim();
      const referenceTitle = referenceTitleInput.value.trim();
      for (const key of ['standard_id', 'section_id', 'subject_id', 'teacher_id', 'planned_duration_minutes', 'timetable_id']) values[key] = values[key] ? Number(values[key]) : null;
      values.standard_id=Number(classSelect.value)||null;values.subject_id=Number(subjectSelect.value)||null;values.teacher_id=Number(teacherSelect.value)||null;
      delete values.plan_notes; delete values.reference_title; delete values.reference_url; delete values.material_file;
      const customItems = selectedCustomTopics.map((title,index)=>({source_type:'CUSTOM',item_type:'TOPIC',title,sort_order:index+1}));
      if(chapterInput.value.trim()&&!selectedSyllabusItems.length&&!customItems.length)customItems.push({source_type:'CUSTOM',item_type:'CHAPTER',title:chapterInput.value.trim(),sort_order:1});
      values.items = [...selectedSyllabusItems.map(({ _blocks, ...item }, index) => ({ ...item, sort_order: index + 1 })), ...customItems.map((item, index) => ({ ...item, sort_order: selectedSyllabusItems.length + index + 1 }))];
      const oldReferences = plan?.references || [];
      values.references = plan && referenceUrl === originalReferenceUrl && referenceTitle === originalReferenceTitle ? oldReferences.map(normalizedReference) : (referenceTitle || referenceUrl) ? [{ reference_type: 'OTHER', title: referenceTitle || 'Reference', url: referenceUrl || null, sort_order: 1 }, ...oldReferences.slice(1).map(normalizedReference)] : oldReferences.slice(originalReferenceUrl || originalReferenceTitle ? 1 : 0).map(normalizedReference);
      values.notes = noteText === originalNotes && plan ? (plan.notes || []).map((note) => ({ content: note.content, visibility: note.visibility || 'TEACHER_ONLY' })) : noteText ? [{ content: noteText, visibility: 'TEACHER_ONLY' }] : [];
      values.attachments = (plan?.attachments || []).map((item, index) => ({ attachment_type: item.attachment_type || 'ATTACHMENT', purpose: item.purpose || 'ATTACHMENT', title: item.title || item.file_name, description: item.description, url: item.url, file_key: item.file_key, file_name: item.file_name, file_type: item.file_type, file_size: item.file_size, video_id: item.video_id, visibility: item.visibility || 'EVERYONE', sort_order: item.sort_order ?? index + 1 }));
      selectedSyllabusItems.flatMap((item) => item._blocks || []).forEach((block) => values.attachments.push({ attachment_type: block.block_type || block.blockType || 'ATTACHMENT', purpose: block.purpose || 'REFERENCE', title: block.title || block.display_title || block.displayTitle || 'Syllabus resource', description: block.description, body_html: block.body_html || block.bodyHtml, url: block.url, video_id: block.video_id || block.videoId, file_name: block.file_name || block.fileName, file_type: block.file_type || block.fileType, file_size: block.file_size || block.fileSize, syllabus_block_id: block.id, visibility: 'EVERYONE', sort_order: values.attachments.length + 1 }));
      if (attachmentInput.files?.[0]) {
        const upload = new FormData(); upload.append('file', attachmentInput.files[0]);
        const item = await request('/api/lesson-plans/attachments', { method: 'POST', body: upload });
        values.attachments.push({ attachment_type: 'ATTACHMENT', purpose: 'ATTACHMENT', title: item.file_name, file_key: item.file_key, file_name: item.file_name, file_type: item.file_type, file_size: Number(item.file_size) || null, visibility: 'EVERYONE', sort_order: values.attachments.length + 1 });
      }
      await request(planId ? `/api/lesson-plans/${encodeURIComponent(planId)}` : '/api/lesson-plans/create', { method: planId ? 'PUT' : 'POST', body: JSON.stringify(values) });
      if (embedded && window.parent !== window) window.parent.postMessage({ type: 'lesson-plan-saved' }, window.location.origin);
      else window.location.assign('/lesson-plans?saved=1');
    } catch (error) {
      errorBox.textContent = error.message;
      errorBox.hidden = false;
      errorBox.scrollIntoView({ behavior: 'smooth', block: 'center' });
    } finally { save.disabled = false; }
  });
  classSelect.addEventListener('change', () => { updateSubjects(); refreshLibraryMappings(); });
  subjectSelect.addEventListener('change', refreshLibraryMappings);
  form.querySelector('[data-form-add-topic]').addEventListener('click',addCustomTopic);
  customTopicInput.addEventListener('keydown',(event)=>{if(event.key==='Enter'){event.preventDefault();addCustomTopic();}});
  form.querySelector('[data-form-open-library]').addEventListener('click', () => {
    if (!classSelect.value || !subjectSelect.value) {
      const message = 'Select a class and subject first.';
      if (window.showToast) window.showToast(message, 'error'); else { errorBox.textContent = message; errorBox.hidden = false; }
      return;
    }
    const mappings = currentMappings();
    if (!mappings.length) {
      const message = 'Syllabus is not mapped with this subject. Map it from Syllabus Assign.';
      if (window.showToast) window.showToast(message, 'error'); else { errorBox.textContent = message; errorBox.hidden = false; }
      return;
    }
    refreshLibraryMappings();
    libraryDialog.showModal();
    if (embedded && window.parent !== window) window.parent.postMessage({ type: 'lesson-plan-library-state', open: true }, window.location.origin);
    if (mappings.length === 1) { libraryMapping.value = String(mappings[0].id); loadLibraryTree().catch((loadError) => { libraryTree.textContent = loadError.message; }); }
  });
  libraryDialog.querySelector('[data-form-library-close]').addEventListener('click', () => libraryDialog.close());
  libraryDialog.addEventListener('close', () => {
    if (embedded && window.parent !== window) window.parent.postMessage({ type: 'lesson-plan-library-state', open: false }, window.location.origin);
  });
  libraryDialog.querySelector('[data-form-library-cancel]').addEventListener('click', () => libraryDialog.close());
  libraryDialog.querySelector('[data-form-library-add]').addEventListener('click', addSelectedSyllabusTopics);
  libraryMapping.addEventListener('change', () => loadLibraryTree().catch((error) => { libraryTree.textContent = error.message; }));
  formTabs.forEach((button) => button.addEventListener('click', () => {setFormTab(button.dataset.formTab);if(button.dataset.formTab==='lecture')ensureLectureEditor();}));
  setFormTab('details');
  form.querySelectorAll('[data-form-close]').forEach((button)=>button.addEventListener('click', () => {
    if (window.parent !== window) window.parent.postMessage({ type: 'lesson-plan-close' }, window.location.origin);
    else window.location.assign('/lesson-plans');
  }));
  loadOptions().then(loadPlan).then(refreshLibraryMappings).catch((error) => { errorBox.textContent = error.message; errorBox.hidden = false; });
})();
