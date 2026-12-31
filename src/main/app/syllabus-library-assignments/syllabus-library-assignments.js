(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const $ = (selector, scope = page) => scope.querySelector(selector);
  const $global = (selector) => document.querySelector(selector);
  const loading = $('[data-module-loading]');
  const empty = $('[data-module-empty]');
  const toolbar = $('.module-toolbar');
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
    if (typeof window.showToast === 'function') {
      window.showToast(message, isError ? 'error' : 'success');
      return;
    }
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
  let mappingYearId = null;
  let mappingYears = [];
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
    if (loading) loading.hidden = true;
    if (empty) empty.hidden = true;
    if (dataView) dataView.hidden = false;
    if (wrap) wrap.hidden = true;
    if (pagination) pagination.hidden = true;
    if (toolbar) toolbar.hidden = true;
    showSyllabusSurface('mapping');
    const years = $('[data-syllabus-mapping-year]');
    if (!mappingYears.length) {
      const [list, current] = await Promise.all([request('/academic-years/list'), request('/academic-years/current/me').catch(() => null)]);
      mappingYears = findRows(responseData(list));
      const currentData = current ? responseData(current) : null;
      const currentId = currentData?.id ?? currentData?.academic_year?.id ?? currentData?.academicYear?.id;
      if (!mappingYears.length && currentData?.id) mappingYears = [currentData];
      if (!mappingYearId) mappingYearId = currentId ?? mappingYears.find((year) => year.is_current)?.id ?? mappingYears[0]?.id;
      const fillYearSelect = (select, selected) => { if (!select) return; select.replaceChildren(...mappingYears.map((year) => new Option(`${year.name || year.academic_year_name || `Year ${year.id}`}${year.is_current ? ' (current)' : ''}`, year.id))); if (selected) select.value = String(selected); };
      fillYearSelect(years, mappingYearId);
      const source = $global('[data-syllabus-carry-source]'), target = $global('[data-syllabus-carry-target]');
      fillYearSelect(source, mappingYearId); fillYearSelect(target, mappingYears.find((year) => String(year.id) !== String(mappingYearId))?.id);
    }
    if (!mappingYearId && years.value) mappingYearId = Number(years.value);
    const yearParam = mappingYearId ? `?academic_year_id=${encodeURIComponent(mappingYearId)}` : '';
    const [optionsResult, listResult] = await Promise.all([request(`/syllabi/mappings/options${yearParam}`), request(`/syllabi/list?page=1&limit=100${mappingYearId ? `&academic_year_id=${encodeURIComponent(mappingYearId)}` : ''}`)]);
    const options = responseData(optionsResult); const available = findRows(responseData(listResult)).filter((row) => String(row.status || '').toUpperCase() !== 'ARCHIVED');
    const container = $('[data-syllabus-mapping-classes]'); if (!container) throw new Error('Syllabus assignment list is missing from this page.'); container.replaceChildren();
    const classGroups = options.classes || [];
    const searchInput = $('[data-syllabus-class-search]');
    const selectedCourseNames = [...new Set(available.map(syllabusCourse).filter(Boolean))].sort((a,b)=>a.localeCompare(b,undefined,{numeric:true}));
    classGroups.forEach((group) => {
      const standard = group.standard || {}; const section = document.createElement('section'); section.className = 'syllabus-assignment'; section.dataset.className = [standard.class_name, standard.section, standard.stream].filter(Boolean).join(' ').toLocaleLowerCase();
      const header = document.createElement('header'); header.className = 'syllabus-assignment-header'; const title = document.createElement('h4'); title.textContent = [standard.class_name, standard.section, standard.stream].filter(Boolean).join(' - ') || `Class ${standard.id}`;
      const courseActions = document.createElement('div'); courseActions.className = 'syllabus-assignment-course-actions';
      const addCourse = document.createElement('select'); addCourse.className = 'syllabus-assignment-course-select'; addCourse.add(new Option('Add course','')); selectedCourseNames.forEach((name)=>addCourse.add(new Option(name,name))); addCourse.addEventListener('change',async()=>{const name=addCourse.value;if(!name)return;addCourse.disabled=true;try{await request('/syllabi/class-courses',{method:'POST',body:JSON.stringify({standard_id:Number(standard.id),course_name:name,academic_year_id:Number(mappingYearId)})});await loadSyllabusMapping();showFeedback(`${name} added to ${title.textContent}.`);}catch(error){showFeedback(error.message,true);addCourse.disabled=false;}}); courseActions.append(addCourse); header.append(title,courseActions); section.append(header);
      (group.courses || []).forEach((course)=>{const chip=document.createElement('span');chip.className='syllabus-assigned-course';chip.textContent=course.course_name;const remove=document.createElement('button');remove.type='button';remove.className='syllabus-assignment-delete';remove.innerHTML='<i class="iconsax icon-trash-copy" aria-hidden="true"></i>';remove.title=`Remove ${course.course_name}`;remove.setAttribute('aria-label',`Remove ${course.course_name}`);remove.addEventListener('click',async()=>{if(!confirm(`Remove ${course.course_name} from ${title.textContent}?`))return;try{await request(`/syllabi/class-courses/${course.id}`,{method:'DELETE'});await loadSyllabusMapping();showFeedback('Course removed.');}catch(error){showFeedback(error.message,true);}});courseActions.insertBefore(chip,addCourse);courseActions.insertBefore(remove,addCourse);});
      const grid = document.createElement('div'); grid.className = 'syllabus-assignment-grid';
      (group.subjects || []).forEach((subject) => {
        const field=document.createElement('div');field.className=`syllabus-assignment-subject${subject.mappings?.[0]?' is-assigned':''}`;const label=document.createElement('span');label.textContent=subject.name||`Subject ${subject.id}`;
        const select=document.createElement('select');select.className='syllabus-mapping-select';select.dataset.standardId=standard.id;select.dataset.subjectId=subject.id;select.add(new Option('Choose content',''));available.forEach((row)=>select.add(new Option(`${syllabusCourse(row)} · ${syllabusName(row)}`,row.id)));const current=subject.mappings?.[0];if(current)select.value=String(current.syllabus_id);select.dataset.mappingId=current?.id||'';
        const tools=document.createElement('div');tools.className='syllabus-assignment-row-tools';
        if(current){const remove=document.createElement('button');remove.type='button';remove.className='syllabus-mapping-delete';remove.innerHTML='<i class="iconsax icon-trash-copy" aria-hidden="true"></i>';remove.title='Remove syllabus assignment';remove.setAttribute('aria-label',`Remove ${subject.name} syllabus`);remove.addEventListener('click',async()=>{if(!confirm(`Remove the syllabus assigned to ${subject.name}?`))return;try{await request(`/syllabi/mappings/${current.id}/retire?confirm=true`,{method:'POST'});await loadSyllabusMapping();showFeedback('Syllabus assignment removed.');}catch(error){showFeedback(error.message,true);}});tools.append(remove);
          const lock=document.createElement('button');lock.type='button';lock.className='syllabus-mapping-lock';lock.textContent='Lock / Unlock';lock.addEventListener('click',async()=>{lock.disabled=true;try{const treeResult=await request(`/syllabi/${current.syllabus_id}/tree?mapping_id=${current.id}`);const tree=responseData(treeResult);const nodes=[];const visit=(items)=>items.forEach((item)=>{nodes.push(item);visit(item.children||[]);});visit(tree.items||[]);const unlocked=new Set((tree.unlocked_item_ids||[]).map(Number));const shouldUnlock=nodes.some((item)=>!unlocked.has(Number(item.id)));for(const item of nodes)await request(`/syllabi/${current.syllabus_id}/items/${item.id}/lock`,{method:'POST',body:JSON.stringify({mapping_id:Number(current.id),locked:!shouldUnlock})});showFeedback(shouldUnlock?'Syllabus content unlocked for this class.':'Syllabus content locked for this class.');}catch(error){showFeedback(error.message,true);}finally{lock.disabled=false;}});tools.append(lock);}
        field.append(label,select,tools);grid.append(field);
      });
      if(!group.subjects?.length){const noSubjects=document.createElement('p');noSubjects.className='syllabus-assignment-empty';noSubjects.textContent='This class has no subjects yet.';section.append(noSubjects);}else section.append(grid);
      container.append(section);
    });
    const applySearch=()=>{const query=searchInput.value.trim().toLocaleLowerCase();container.querySelectorAll('.syllabus-assignment').forEach((section)=>{section.hidden=!section.dataset.className.includes(query);});};searchInput.oninput=applySearch;
    years.onchange=()=>{mappingYearId=Number(years.value);loadSyllabusMapping().catch((error)=>showFeedback(error.message,true));};
    const save=document.createElement('div');save.className='syllabus-assignment-save';const saveButton=document.createElement('button');saveButton.type='button';saveButton.className='primary-button';saveButton.textContent='Save assignments';saveButton.addEventListener('click',async()=>{saveButton.disabled=true;try{const selects=[...container.querySelectorAll('.syllabus-mapping-select')];const creates=new Map();for(const select of selects){const mappingId=select.dataset.mappingId;const original=mappingId?classGroups.flatMap((x)=>x.subjects||[]).flatMap((subject)=>subject.mappings||[]).find((mapping)=>String(mapping.id)===String(mappingId)):null;if(original&&String(original.syllabus_id)===String(select.value))continue;if(original)await request(`/syllabi/mappings/${original.id}/retire?confirm=true`,{method:'POST'});if(!select.value)continue;const syllabusId=Number(select.value),pair={standard_id:Number(select.dataset.standardId),subject_id:Number(select.dataset.subjectId)};const group=creates.get(syllabusId)||[];group.push(pair);creates.set(syllabusId,group);}for(const[syllabusId,pairs]of creates)await request('/syllabi/mappings',{method:'POST',body:JSON.stringify({syllabus_id:syllabusId,academic_year_id:Number(mappingYearId),assignments:pairs})});await loadSyllabusMapping();showFeedback('Syllabus assignments saved.');}catch(error){showFeedback(error.message,true);}finally{saveButton.disabled=false;}});save.append(saveButton);container.append(save);
    const carryDialog=$global('[data-syllabus-carry-dialog]'),carrySource=$global('[data-syllabus-carry-source]'),carryTarget=$global('[data-syllabus-carry-target]'),carryPreview=$global('[data-syllabus-carry-preview]'),carryError=$global('[data-syllabus-carry-error]'),carryCommit=$global('[data-syllabus-carry-commit]');
    const closeCarry=()=>carryDialog?.close();$global('[data-syllabus-carry-forward]').onclick=()=>{carryError.hidden=true;carryPreview.hidden=true;carryCommit.disabled=true;carryDialog.showModal();};$global('[data-syllabus-carry-close]').onclick=closeCarry;$global('[data-syllabus-carry-cancel]').onclick=closeCarry;
    $global('[data-syllabus-carry-preview-button]').onclick=async()=>{carryError.hidden=true;carryCommit.disabled=true;try{if(!carrySource.value||!carryTarget.value)throw new Error('Choose source and target academic years.');const preview=await request('/syllabi/carry-forward/preview',{method:'POST',body:JSON.stringify({source_academic_year_id:Number(carrySource.value),target_academic_year_id:Number(carryTarget.value)})});const rows=responseData(preview)?.rows||[];const ready=rows.filter((row)=>row.status==='READY').length;const blocked=rows.length-ready;carryPreview.textContent=`${ready} assignments can be carried forward.${blocked?` ${blocked} need attention before they can be copied.`:''}`;carryPreview.hidden=false;carryCommit.disabled=!ready||Boolean(blocked);}catch(error){carryError.textContent=error.message;carryError.hidden=false;}};
    carryCommit.onclick=async()=>{carryCommit.disabled=true;carryError.hidden=true;try{const result=await request('/syllabi/carry-forward',{method:'POST',body:JSON.stringify({source_academic_year_id:Number(carrySource.value),target_academic_year_id:Number(carryTarget.value)})});const data=responseData(result);closeCarry();mappingYearId=Number(carryTarget.value);years.value=String(mappingYearId);await loadSyllabusMapping();showFeedback(`Carry forward complete: ${data.created?.length||0} created, ${data.skipped?.length||0} skipped.`);}catch(error){carryError.textContent=error.message;carryError.hidden=false;carryCommit.disabled=false;}};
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
