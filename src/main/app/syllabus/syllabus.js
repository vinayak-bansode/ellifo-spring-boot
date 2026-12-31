(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const $ = (selector, scope = page) => scope.querySelector(selector);
  const dataView = $('[data-module-data-view]');
  const wrap = $('[data-module-table-wrap]');
  const pagination = $('[data-module-pagination]');
  const search = $('[data-module-search]');
  const filtersRoot = $('[data-module-filters]');
  const pageSizeInput = $('[data-module-page-size]');
  const addButton = $('[data-module-add]');
  const syllabusLibraryView = $('[data-syllabus-library]');
  const syllabusMappingView = $('[data-syllabus-mapping]');
  const syllabusViewerView = $('[data-syllabus-viewer]');
  let syllabusRows = [];
  const request = async (path, options = {}) => {
    const headers = new Headers(options.headers || {});
    headers.set('Accept', 'application/json');
    if (options.body && !(options.body instanceof FormData)) headers.set('Content-Type', 'application/json');
    const response = await fetch(`/api${path.startsWith('/') ? path : `/${path}`}`, { credentials: 'same-origin', ...options, headers });
    const payload = await response.json().catch(() => ({}));
    if (!response.ok || payload.success === false) throw new Error(payload.message || `Request failed (${response.status}).`);
    return payload;
  };
  const showFeedback = (message, isError = false) => {
    const feedback = $('[data-module-feedback]');
    if (!feedback) return;
    feedback.textContent = message;
    feedback.classList.toggle('error', isError);
    feedback.hidden = false;
  };
  const findRows = (value) => {
    if (Array.isArray(value)) return value;
    if (!value || typeof value !== 'object') return [];
    for (const key of ['data', 'items', 'content', 'results', 'records', 'rows']) {
      if (Array.isArray(value[key])) return value[key];
      if (value[key] && typeof value[key] === 'object') { const nested = findRows(value[key]); if (nested.length) return nested; }
    }
    return [];
  };
  let syllabusSelected = null;
  let syllabusTreeData = [];
  let lessonPlanCalendarInstance = null;
  let lessonPlanCalendarMode = 'week';
  let lessonPlanClassIds = [];
  const isSyllabusLibrary = () => ['/syllabus-library', '/syllabus'].includes(page.dataset.pagePath);
  const isSyllabusMapping = () => page.dataset.pagePath === '/syllabus-library/assignments';
  const isSyllabusViewer = () => page.dataset.pagePath === '/my-syllabus';
  const responseData = (result) => result?.data?.data ?? result?.data ?? result;
  const syllabusName = (row) => row.subject_name || row.subjectName || row.title || 'Untitled subject';
  const syllabusCourse = (row) => row.class_name || row.className || 'General';
  function showSyllabusSurface(kind) {
    dataView.hidden = false;
    if (wrap) wrap.hidden = true;
    if (pagination) pagination.hidden = true;
    if (search) search.closest('.module-search').hidden = true;
    if (filtersRoot) filtersRoot.hidden = true;
    if (pageSizeInput) pageSizeInput.closest('.module-page-size').hidden = true;
    const exportControl = $('[data-module-export]'); if (exportControl) exportControl.hidden = true;
    if (addButton) addButton.hidden = true;
    if (syllabusLibraryView) syllabusLibraryView.hidden = kind !== 'library';
    if (syllabusMappingView) syllabusMappingView.hidden = kind !== 'mapping';
    if (syllabusViewerView) syllabusViewerView.hidden = kind !== 'viewer';
  }
  function appendTreeItems(target, items, syllabusId, mappingId = null) {
    target.replaceChildren();
    if (!items?.length) { const note = document.createElement('div'); note.className = 'syllabus-plan-empty'; note.textContent = 'No chapters have been added yet.'; target.append(note); return; }
    items.forEach((item) => {
      const chapter = document.createElement('article'); chapter.className = 'syllabus-chapter';
      const header = document.createElement('header'); const title = document.createElement('span'); title.textContent = `${item.title || 'Chapter'}${item.estimated_minutes ? ` · ${item.estimated_minutes} min` : ''}`; header.append(title);
      if (isSyllabusLibrary()) { const add = document.createElement('button'); window.EllifoPermissions.guard(add, 'ADD_SYLLABUS'); add.type = 'button'; add.className = 'secondary-button'; add.textContent = '+ Topic'; add.addEventListener('click', async () => { const name = prompt('Topic name'); if (!name?.trim()) return; try { await request(`/syllabi/${syllabusId}/items`, { method: 'POST', body: JSON.stringify({ title: name.trim(), item_type: 'TOPIC', parent_id: item.id }) }); await loadSyllabusTree(syllabusId); } catch (error) { showFeedback(error.message, true); } }); header.append(add); }
      chapter.append(header);
      const topics = document.createElement('div'); topics.className = 'syllabus-topic-list';
      (item.children || []).forEach((topic) => { const row = document.createElement('div'); row.className = 'syllabus-topic'; const button = document.createElement('button'); button.type = 'button'; button.textContent = topic.title || 'Topic'; button.addEventListener('click', async () => { try { const result = await request(`/syllabi/${syllabusId}/items/${topic.id}/blocks${mappingId ? `?mapping_id=${mappingId}` : ''}`); const blocks = findRows(responseData(result)); topics.querySelectorAll('.syllabus-block').forEach((node) => node.remove()); blocks.forEach((block) => { const content = document.createElement('div'); content.className = 'syllabus-block'; content.textContent = block.body_html || block.bodyHtml || block.title || block.url || block.block_type || 'Content block'; row.append(content); }); } catch (error) { showFeedback(error.message, true); } }); row.append(button); topics.append(row); });
      chapter.append(topics); target.append(chapter);
    });
  }
  async function loadSyllabusTree(id, mappingId = null, target = $('[data-syllabus-tree]')) {
    const result = await request(`/syllabi/${id}/tree${mappingId ? `?mapping_id=${mappingId}` : ''}`);
    const tree = responseData(result); syllabusTreeData = tree.items || [];
    appendTreeItems(target, syllabusTreeData, id, mappingId);
    const meta = tree.syllabus || {};
    const heading = isSyllabusViewer() ? $('[data-syllabus-viewer-title]') : $('[data-syllabus-title]');
    if (heading) heading.textContent = `${meta.class_name || 'General'} · ${meta.subject_name || meta.title || 'Syllabus'}`;
    const description = $('[data-syllabus-description]'); if (description) description.textContent = meta.description || 'Browse chapters and topics in this syllabus.';
  }
  async function loadSyllabusLibrary() {
    showSyllabusSurface('library');
    const result = await request('/syllabi/list?page=1&limit=100');
    syllabusRows = findRows(responseData(result)).filter((row) => String(row.status || 'ACTIVE').toUpperCase() !== 'ARCHIVED');
    const courses = [...new Set(syllabusRows.map(syllabusCourse))].sort((a,b) => a.localeCompare(b, undefined, {numeric:true}));
    const select = $('[data-syllabus-course]'); const previous = select.value;
    select.replaceChildren(...courses.map((course) => new Option(course, course)));
    if (courses.includes(previous)) select.value = previous;
    const renderSubjects = () => {
      const currentCourse = select.value; const rows = syllabusRows.filter((row) => syllabusCourse(row) === currentCourse);
      const list = $('[data-syllabus-subject-list]'); list.replaceChildren();
      rows.forEach((row) => { const button = document.createElement('button'); button.type = 'button'; button.className = `syllabus-subject-option${String(row.id) === String(syllabusSelected?.id) ? ' active' : ''}`; button.textContent = syllabusName(row); button.addEventListener('click', async () => { syllabusSelected = row; renderSubjects(); try { await loadSyllabusTree(row.id); } catch (error) { showFeedback(error.message, true); } }); list.append(button); });
      if (rows.length && !rows.some((row) => String(row.id) === String(syllabusSelected?.id))) { syllabusSelected = rows[0]; renderSubjects(); loadSyllabusTree(rows[0].id).catch((error) => showFeedback(error.message, true)); }
      if (!rows.length) { syllabusSelected = null; $('[data-syllabus-tree]').replaceChildren(); $('[data-syllabus-title]').textContent = 'No subject in this course'; }
    };
    select.onchange = renderSubjects; renderSubjects();
    $('[data-syllabus-add-course]').onclick = async () => { let standardId; try { standardId = await window.EllifoAcademicSelections.chooseClass(); } catch (error) { showFeedback(error.message, true); return; } if (!standardId) return; const courseName = prompt('Course name'); if (!standardId || !courseName) return; try { await request('/syllabi/class-courses', { method:'POST', body: JSON.stringify({ standard_id:Number(standardId), course_name:courseName, academic_year_id:Number(document.querySelector('[data-academic-year-id]')?.value) || undefined }) }); await loadSyllabusLibrary(); } catch (error) { showFeedback(error.message, true); } };
    $('[data-syllabus-add-subject]').onclick = async () => { const subject = prompt('Subject name'); if (!subject?.trim()) return; const course = select.value; try { const saved = await request('/syllabi/create', { method:'POST', body:JSON.stringify({ title:`${course} ${subject.trim()}`, class_name:course === 'General' ? '' : course, subject_name:subject.trim(), status:'ACTIVE' }) }); syllabusSelected = responseData(saved); await loadSyllabusLibrary(); } catch (error) { showFeedback(error.message, true); } };
    const addChapter = $('[data-syllabus-add-topic]'); addChapter.hidden = false; addChapter.textContent = '+ Add chapter'; addChapter.onclick = async () => { if (!syllabusSelected) return; const title = prompt('Chapter name'); if (!title?.trim()) return; try { await request(`/syllabi/${syllabusSelected.id}/items`, { method:'POST', body:JSON.stringify({ title:title.trim(), item_type:'CHAPTER' }) }); await loadSyllabusTree(syllabusSelected.id); } catch (error) { showFeedback(error.message, true); } };
  }
  async function loadSyllabusMapping() {
    showSyllabusSurface('mapping');
    const [optionsResult, listResult] = await Promise.all([request('/syllabi/mappings/options'), request('/syllabi/list?page=1&limit=100')]);
    const options = responseData(optionsResult); const available = findRows(responseData(listResult));
    const container = $('[data-syllabus-mapping-classes]'); container.replaceChildren();
    const assignments = [];
    (options.classes || []).forEach((group) => {
      const standard = group.standard || {}; const section = document.createElement('section'); section.className = 'syllabus-assignment'; const title = document.createElement('h4'); title.textContent = [standard.class_name, standard.section, standard.stream].filter(Boolean).join(' - ') || `Class ${standard.id}`; section.append(title);
      const grid = document.createElement('div'); grid.className = 'syllabus-assignment-grid';
      (group.subjects || []).forEach((subject) => { const field = document.createElement('label'); field.className = 'syllabus-assignment-subject'; const label = document.createElement('span'); label.textContent = subject.name || `Subject ${subject.id}`; const select = document.createElement('select'); select.className = 'syllabus-mapping-select'; select.dataset.standardId = standard.id; select.dataset.subjectId = subject.id; select.add(new Option('Not assigned', '')); available.filter((row) => String(row.status || '').toUpperCase() !== 'ARCHIVED').forEach((row) => select.add(new Option(`${syllabusCourse(row)} · ${syllabusName(row)}`, row.id))); const current = subject.mappings?.[0]; if (current) select.value = String(current.syllabus_id); select.dataset.mappingId = current?.id || ''; field.append(label, select); grid.append(field); });
      section.append(grid); container.append(section);
    });
    $('[data-syllabus-mapping-refresh]').onclick = () => loadSyllabusMapping().catch((error) => showFeedback(error.message,true));
    const save = document.createElement('button'); save.type = 'button'; save.className = 'primary-button'; save.textContent = 'Save assignments'; save.addEventListener('click', async () => { try { const selects = [...container.querySelectorAll('select')]; const creates = new Map(); for (const select of selects) { const mappingId = select.dataset.mappingId; const original = mappingId ? (options.classes || []).flatMap((x) => x.subjects || []).flatMap((subject) => subject.mappings || []).find((mapping) => String(mapping.id) === mappingId) : null; if (original && String(original.syllabus_id) === String(select.value)) continue; if (original) await request(`/syllabi/mappings/${original.id}/retire?confirm=true`, { method:'POST' }); if (!select.value) continue; const syllabusId=Number(select.value), pair={standard_id:Number(select.dataset.standardId),subject_id:Number(select.dataset.subjectId)}; const group=creates.get(syllabusId)||[];group.push(pair);creates.set(syllabusId,group); } for (const [syllabusId,pairs] of creates) await request('/syllabi/mappings',{method:'POST',body:JSON.stringify({syllabus_id:syllabusId,assignments:pairs})}); await loadSyllabusMapping(); showFeedback('Syllabus assignments saved.'); } catch (error) { showFeedback(error.message,true); } }); container.prepend(save);
  }
  async function loadSyllabusViewer() {
    showSyllabusSurface('viewer'); const result = await request('/syllabi/viewer/mappings'); const rows = findRows(responseData(result)); const list = $('[data-syllabus-viewer-classes]'); list.replaceChildren();
    const groups = new Map(); rows.forEach((row) => { const standard = row.standard || {}; const label = [standard.class_name || row.class_name || row.standard_name, standard.section || row.section, standard.stream || row.stream].filter(Boolean).join(' - ') || `Class ${row.standard_id}`; const values = groups.get(label) || []; values.push(row); groups.set(label, values); });
    groups.forEach((items, label) => { const button = document.createElement('button'); button.type='button'; button.className='syllabus-viewer-class'; button.textContent=`${label} · ${items.length} subjects`; button.addEventListener('click', () => { list.querySelectorAll('.active').forEach((x)=>x.classList.remove('active')); button.classList.add('active'); const first=items[0]; const target=$('[data-syllabus-viewer-tree]'); loadSyllabusTree(first.syllabus_id, first.id, target).catch((error)=>showFeedback(error.message,true)); }); list.append(button); });
    if (!rows.length) list.innerHTML = '<div class="syllabus-plan-empty">No syllabus has been assigned to your classes.</div>';
  }
  const pagePath = page.dataset.pagePath;
  if (pagePath === '/syllabus-library/assignments') {
    loadSyllabusMapping().catch((error) => showFeedback(error.message, true));
  } else {
    loadSyllabusLibrary().catch((error) => showFeedback(error.message, true));
  }
})();