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
  let syllabusCourses = [];
  let syllabusStandards = [];
  let syllabusBlocksByItem = new Map();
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
      if (isSyllabusLibrary()) { const add = document.createElement('button'); add.type = 'button'; add.className = 'secondary-button'; add.textContent = '+ Topic'; add.addEventListener('click', async () => { const name = prompt('Topic name'); if (!name?.trim()) return; try { await request(`/syllabi/${syllabusId}/items`, { method: 'POST', body: JSON.stringify({ title: name.trim(), item_type: 'TOPIC', parent_id: item.id }) }); await loadSyllabusTree(syllabusId); } catch (error) { showFeedback(error.message, true); } }); header.append(add); }
      chapter.append(header);
      const topics = document.createElement('div'); topics.className = 'syllabus-topic-list';
      (item.children || []).forEach((topic) => { const row = document.createElement('div'); row.className = 'syllabus-topic'; const button = document.createElement('button'); button.type = 'button'; button.textContent = topic.title || 'Topic'; button.addEventListener('click', async () => { try { const result = await request(`/syllabi/${syllabusId}/items/${topic.id}/blocks${mappingId ? `?mapping_id=${mappingId}` : ''}`); const blocks = findRows(responseData(result)); topics.querySelectorAll('.syllabus-block').forEach((node) => node.remove()); blocks.forEach((block) => { const content = document.createElement('div'); content.className = 'syllabus-block'; content.textContent = block.body_html || block.bodyHtml || block.title || block.url || block.block_type || 'Content block'; row.append(content); }); } catch (error) { showFeedback(error.message, true); } }); row.append(button); topics.append(row); });
      chapter.append(topics); target.append(chapter);
    });
  }
  const esc = (value) => String(value ?? '').replace(/[&<>"']/g, (ch) => ({ '&':'&amp;', '<':'&lt;', '>':'&gt;', '"':'&quot;', "'":'&#39;' })[ch]);
  const childrenOf = (item) => Array.isArray(item.children) ? item.children : [];
  const kindOf = (item) => String(item.item_type || item.itemType || 'CHAPTER').toUpperCase();
  async function loadItemBlocks(item) {
    const key=String(item.id); if(syllabusBlocksByItem.has(key))return syllabusBlocksByItem.get(key);
    try{const result=await request(`/syllabi/${syllabusSelected.id}/items/${item.id}/blocks`);const blocks=findRows(responseData(result));syllabusBlocksByItem.set(key,blocks);return blocks;}catch{return[];}
  }
  async function addLibraryBlock(item,type) {
    if(type==='ATTACHMENT'){const input=document.createElement('input');input.type='file';input.onchange=async()=>{const file=input.files?.[0];if(!file)return;const body=new FormData();body.append('file',file);body.append('item_id',item.id);body.append('purpose','RESOURCE');body.append('title',file.name);try{await request(`/syllabi/${syllabusSelected.id}/blocks/attachment`,{method:'POST',body});syllabusBlocksByItem.clear();await loadSyllabusTree(syllabusSelected.id);}catch(error){showFeedback(error.message,true);}};input.click();return;}
    const label=type==='RICH_TEXT'?'Notes':type==='YOUTUBE'?'Video':'Link';const title=prompt(`${label} title`);if(!title?.trim())return;const value=prompt(type==='RICH_TEXT'?'Write note text':'Paste URL');if(!value?.trim())return;
    try{await request(`/syllabi/${syllabusSelected.id}/blocks`,{method:'POST',body:JSON.stringify({item_id:item.id,block_type:type,purpose:'RESOURCE',title:title.trim(),body_html:type==='RICH_TEXT'?`<p>${esc(value.trim()).replace(/\n/g,'<br>')}</p>`:null,url:type==='RICH_TEXT'?null:value.trim()})});syllabusBlocksByItem.clear();await loadSyllabusTree(syllabusSelected.id);}catch(error){showFeedback(error.message,true);}
  }
  async function addLibraryItem(type,parentId=null){if(!syllabusSelected)return;const name=prompt(`${type==='UNIT'?'Unit':type==='CHAPTER'?'Chapter':'Topic'} name`);if(!name?.trim())return;const minutes=prompt('Estimated minutes (optional)','');try{await request(`/syllabi/${syllabusSelected.id}/items`,{method:'POST',body:JSON.stringify({title:name.trim(),item_type:type,parent_id:parentId,estimated_minutes:minutes?Number(minutes):null})});syllabusBlocksByItem.clear();await loadSyllabusTree(syllabusSelected.id);}catch(error){showFeedback(error.message,true);}}
  function renderLibraryNode(item,depth=0,number='1'){
    const type=kindOf(item),children=childrenOf(item),node=document.createElement('article');node.className=`syllabus-${type.toLowerCase()}-card`;
    const header=document.createElement('header');if(type==='UNIT'){const toggle=document.createElement('button');toggle.type='button';toggle.className='syllabus-node-toggle';toggle.textContent='⌃';header.append(toggle);}else if(type==='CHAPTER'){const badge=document.createElement('span');badge.className='syllabus-chapter-number';badge.textContent=number;header.append(badge);}else{const icon=document.createElement('span');icon.className='syllabus-resource-icon';icon.textContent='▤';header.append(icon);}
    const title=document.createElement(type==='TOPIC'?'b':'span');title.className='syllabus-node-title';title.textContent=item.title||type;header.append(title);
    const meta=document.createElement('div');meta.className='syllabus-node-metadata';const minutes=Number(item.estimated_minutes||0);if(minutes){const hrs=document.createElement('span');hrs.className='syllabus-hours';hrs.textContent=`◷ ${(minutes/60).toFixed(1)} hrs`;meta.append(hrs);}const count=document.createElement('span');count.textContent=type==='UNIT'?`${children.length} chapters`:type==='CHAPTER'?`${children.length} topics`:'';meta.append(count);header.append(meta);
    const menu=document.createElement('details');menu.className='syllabus-item-menu';menu.innerHTML='<summary aria-label="Item actions">⋮</summary><div class="syllabus-popover"><button data-action="rename" type="button">Rename</button><button data-action="up" type="button">Move up</button><button data-action="delete" class="danger" type="button">Delete</button></div>';header.append(menu);node.append(header);
    const body=document.createElement('div');body.className=type==='UNIT'?'syllabus-unit-body':'syllabus-chapter-body';node.append(body);
    if(type!=='TOPIC'){const tools=document.createElement('div');tools.className='syllabus-content-tools';const add=document.createElement('button');add.className='primary';add.textContent=`♧ + Add ${type==='UNIT'?'Chapter':'Topic'}`;add.onclick=()=>addLibraryItem(type==='UNIT'?'CHAPTER':'TOPIC',item.id);tools.append(add);[['RICH_TEXT','▤','Notes'],['YOUTUBE','▶','Video'],['LINK','↗','Link'],['ATTACHMENT','♧','File']].forEach(([kind,icon,label])=>{const b=document.createElement('button');b.innerHTML=`<span>${icon}</span> + Add ${label}`;b.onclick=()=>addLibraryBlock(item,kind);tools.append(b);});body.append(tools);}
    const resources=document.createElement('div');resources.className='syllabus-resource-grid';body.append(resources);loadItemBlocks(item).then(blocks=>{if(!blocks.length){resources.remove();return;}blocks.forEach(block=>{const type=String(block.block_type||'').toUpperCase(),card=document.createElement('article');card.className=`syllabus-resource-card ${type==='YOUTUBE'?'youtube':type==='ATTACHMENT'?'file':type==='RICH_TEXT'?'note':'link'}`;const icon=document.createElement('span');icon.className='syllabus-resource-icon';icon.textContent=type==='YOUTUBE'?'▶':type==='ATTACHMENT'?'▣':type==='RICH_TEXT'?'▤':'↗';const copy=document.createElement('div');copy.className='syllabus-resource-copy';const link=document.createElement(block.url||type==='ATTACHMENT'?'a':'b');link.textContent=block.title||block.file_name||'Resource';if(block.url){link.href=block.url;link.target='_blank';link.rel='noopener';}else if(type==='ATTACHMENT'){link.href=`/api/syllabi/${syllabusSelected.id}/blocks/${block.id}/file`;link.target='_blank';}const small=document.createElement('small');small.textContent=type==='ATTACHMENT'?(block.file_name||'Download file'):type==='RICH_TEXT'?(block.body_html||'').replace(/<[^>]*>/g,' ').trim().slice(0,90):(block.url||'');copy.append(link,small);const del=document.createElement('button');del.type='button';del.className='syllabus-node-icon-action';del.textContent='⋮';del.title='Delete resource';del.onclick=async()=>{if(!confirm('Delete this resource?'))return;try{await request(`/syllabi/${syllabusSelected.id}/blocks/${block.id}`,{method:'DELETE'});syllabusBlocksByItem.clear();await loadSyllabusTree(syllabusSelected.id);}catch(error){showFeedback(error.message,true);}};card.append(icon,copy,del);resources.append(card);});});
    children.forEach((child,index)=>body.append(renderLibraryNode(child,depth+1,`${number}.${index+1}`)));
    if(type==='UNIT'){const toggle=header.querySelector('.syllabus-node-toggle');toggle.onclick=()=>{body.hidden=!body.hidden;toggle.textContent=body.hidden?'⌄':'⌃';};}
    menu.querySelectorAll('[data-action]').forEach(button=>button.onclick=async()=>{menu.open=false;try{if(button.dataset.action==='rename'){const next=prompt('Rename item',item.title||'');if(!next?.trim())return;await request(`/syllabi/${syllabusSelected.id}/items/${item.id}`,{method:'PUT',body:JSON.stringify({title:next.trim(),concurrency_stamp:item.concurrency_stamp})});}else if(button.dataset.action==='delete'){if(!confirm(`Delete “${item.title}” and its contents?`))return;await request(`/syllabi/${syllabusSelected.id}/items/${item.id}`,{method:'DELETE'});}else{const siblings=depth===0?syllabusTreeData:findSiblings(syllabusTreeData,item.id);const index=siblings?.findIndex(x=>String(x.id)===String(item.id))??-1;if(index>0){[siblings[index-1],siblings[index]]=[siblings[index],siblings[index-1]];await request(`/syllabi/${syllabusSelected.id}/items/reorder`,{method:'POST',body:JSON.stringify({ordered_ids:siblings.map(x=>x.id)})});}}syllabusBlocksByItem.clear();await loadSyllabusTree(syllabusSelected.id);}catch(error){showFeedback(error.message,true);}});
    return node;
  }
  function findSiblings(items,id){for(const item of items){if(childrenOf(item).some(child=>String(child.id)===String(id)))return item.children;const result=findSiblings(childrenOf(item),id);if(result)return result;}return null;}
  async function loadSyllabusTree(id, mappingId = null, target = $('[data-syllabus-tree]')) {
    const result = await request(`/syllabi/${id}/tree${mappingId ? `?mapping_id=${mappingId}` : ''}`);
    const tree = responseData(result); syllabusTreeData = tree.items || [];
    if (isSyllabusLibrary() && !mappingId && target === $('[data-syllabus-tree]')) {
      target.replaceChildren();
      if (!syllabusTreeData.length) target.innerHTML = '<div class="syllabus-empty">No units or chapters yet. Add the first unit to build this course outline.</div>';
      else syllabusTreeData.forEach((item, index) => target.append(renderLibraryNode(item, 0, String(index + 1))));
      const flat=[]; const visit=(items)=>items.forEach(item=>{flat.push(item);visit(childrenOf(item));}); visit(syllabusTreeData);
      const units=flat.filter(item=>kindOf(item)==='UNIT').length, chapters=flat.filter(item=>kindOf(item)==='CHAPTER').length, topics=flat.filter(item=>kindOf(item)==='TOPIC').length;
      $('[data-syllabus-tree-summary]').textContent=`${units} units · ${chapters} chapters · ${topics} topics`;
      $('[data-syllabus-description]').textContent=`${units} units · ${chapters} chapters · ${topics} topics`;
      await Promise.all(flat.map(loadItemBlocks));
      const chapterRows=flat.filter(item=>kindOf(item)==='CHAPTER');
      const hasContent=(item)=>Boolean((syllabusBlocksByItem.get(String(item.id))||[]).length||childrenOf(item).some(hasContent));
      const covered=chapterRows.filter(hasContent).length,percent=chapterRows.length?Math.round(covered/chapterRows.length*100):0;
      const coverage=$('[data-syllabus-coverage]');coverage.hidden=!chapterRows.length;$('[data-syllabus-coverage-percent]').textContent=`${percent}% Complete`;$('[data-syllabus-coverage-bar]').style.width=`${percent}%`;$('[data-syllabus-coverage-copy]').textContent=`${covered} of ${chapterRows.length} chapters have learning content.`;
    } else appendTreeItems(target, syllabusTreeData, id, mappingId);
    const meta = tree.syllabus || {};
    const heading = isSyllabusViewer() ? $('[data-syllabus-viewer-title]') : $('[data-syllabus-title]');
    if (heading) heading.textContent = isSyllabusLibrary() ? (meta.subject_name || meta.title || 'Syllabus') : `${meta.class_name || 'General'} · ${meta.subject_name || meta.title || 'Syllabus'}`;
    const description = $('[data-syllabus-description]'); if (description && !isSyllabusLibrary()) description.textContent = meta.description || 'Browse chapters and topics in this syllabus.';
  }
  async function loadSyllabusLibrary() {
    showSyllabusSurface('library');
    const [result, optionResult] = await Promise.all([request('/syllabi/list?page=1&limit=100'), request('/syllabi/mappings/options').catch(() => ({ data: { classes: [] } }))]);
    syllabusRows = findRows(responseData(result)).filter((row) => String(row.status || 'ACTIVE').toUpperCase() !== 'ARCHIVED');
    const groups = responseData(optionResult)?.classes || [];
    syllabusStandards = groups.map((group) => group.standard || {});
    syllabusCourses = groups.flatMap((group) => (group.courses || []).map((course) => ({ ...course, standard: group.standard || {} })));
    const courses = [...new Set([...syllabusRows.map(syllabusCourse), ...syllabusCourses.map((course) => course.course_name)])].filter(Boolean).sort((a,b) => a.localeCompare(b, undefined, {numeric:true}));
    if (!courses.length) courses.push('General');
    const select = $('[data-syllabus-course]'); const previous = select.value;
    select.replaceChildren(...courses.map((course) => new Option(course, course)));
    if (courses.includes(previous)) select.value = previous;
    $('[data-syllabus-course-count]').textContent = `${courses.length} course${courses.length === 1 ? '' : 's'}`;
    const renderSubjects = () => {
      const currentCourse = select.value; const rows = syllabusRows.filter((row) => syllabusCourse(row) === currentCourse);
      const list = $('[data-syllabus-subject-list]'); list.replaceChildren();
      $('[data-syllabus-subject-count]').textContent = `${rows.length} subject${rows.length === 1 ? '' : 's'}`;
      rows.forEach((row) => {
        const card=document.createElement('article');card.className=`syllabus-subject-card${String(row.id)===String(syllabusSelected?.id)?' active':''}`;
        const icon=document.createElement('span');icon.className='syllabus-subject-icon';icon.textContent='▤';
        const copy=document.createElement('span');copy.className='syllabus-subject-copy';const name=document.createElement('b');name.textContent=syllabusName(row);const detail=document.createElement('small');detail.textContent='Syllabus course';copy.append(name,detail);
        const open=document.createElement('button');open.type='button';open.className='syllabus-subject-open';open.setAttribute('aria-label',`Open ${syllabusName(row)}`);open.onclick=async()=>{syllabusSelected=row;renderSubjects();try{await loadSyllabusTree(row.id);}catch(error){showFeedback(error.message,true);}};
        const menu=document.createElement('details');menu.className='syllabus-subject-menu';menu.innerHTML='<summary aria-label="Subject actions">⋮</summary><div class="syllabus-popover"><button type="button" data-subject-action="rename">Rename</button><button type="button" class="danger" data-subject-action="archive">Archive</button></div>';
        menu.querySelector('[data-subject-action="rename"]').onclick=async()=>{const next=prompt('Rename subject',syllabusName(row));if(!next?.trim())return;try{await request(`/syllabi/${row.id}`,{method:'PUT',body:JSON.stringify({...row,title:`${currentCourse} ${next.trim()}`,subject_name:next.trim(),class_name:currentCourse})});await loadSyllabusLibrary();}catch(error){showFeedback(error.message,true);}};
        menu.querySelector('[data-subject-action="archive"]').onclick=async()=>{if(!confirm(`Archive ${syllabusName(row)}?`))return;try{await request(`/syllabi/${row.id}/archive`,{method:'POST'});if(String(syllabusSelected?.id)===String(row.id))syllabusSelected=null;await loadSyllabusLibrary();}catch(error){showFeedback(error.message,true);}};
        card.append(icon,copy,menu,open);list.append(card);
      });
      const gradeList=$('[data-syllabus-grade-list]');gradeList.replaceChildren();
      syllabusCourses.forEach((course)=>{if(course.course_name!==currentCourse)return;const grade=document.createElement('div');grade.className='syllabus-grade-row active';grade.innerHTML=`<span class="syllabus-grade-select">${esc(course.course_name)}</span><em>Active</em><button type="button" class="danger" aria-label="Remove course">×</button>`;grade.querySelector('.danger').onclick=async()=>{if(!confirm(`Remove course ${course.course_name}?`))return;try{await request(`/syllabi/class-courses/${course.id}`,{method:'DELETE'});await loadSyllabusLibrary();}catch(error){showFeedback(error.message,true);}};gradeList.append(grade);});
      const coverage=$('[data-syllabus-coverage]');coverage.hidden=!rows.length;const populated=rows.filter((row)=>Number(row.item_count||0)>0).length;const percent=rows.length?Math.round(populated/rows.length*100):0;$('[data-syllabus-coverage-percent]').textContent=`${percent}% Complete`;$('[data-syllabus-coverage-bar]').style.width=`${percent}%`;$('[data-syllabus-coverage-copy]').textContent=`${populated} of ${rows.length} subjects have syllabus content.`;
      if(rows.length&&!rows.some((row)=>String(row.id)===String(syllabusSelected?.id)))syllabusSelected=rows[0];
      const chosen=rows.find((row)=>String(row.id)===String(syllabusSelected?.id));
      if(chosen){syllabusSelected=chosen;loadSyllabusTree(chosen.id).catch((error)=>showFeedback(error.message,true));}
      else{syllabusSelected=null;$('[data-syllabus-tree]').innerHTML='<div class="syllabus-empty">Select a subject to view its syllabus.</div>';$('[data-syllabus-title]').textContent='Select a subject';$('[data-syllabus-description]').textContent='Choose a learning subject to view its syllabus.';$('[data-syllabus-tree-summary]').textContent='';}
    };
    select.onchange = renderSubjects; renderSubjects();
    const dialog=$('[data-syllabus-course-dialog]'),standard=$('[data-syllabus-standard]');
    $('[data-syllabus-add-course]').onclick=()=>{standard.replaceChildren(new Option('Choose class',''));syllabusStandards.forEach((row)=>standard.add(new Option([row.class_name,row.section].filter(Boolean).join(' - '),row.id)));$('[data-syllabus-course-error]').hidden=true;dialog.showModal();};
    $('[data-syllabus-course-close]').onclick=()=>dialog.close();$('[data-syllabus-course-cancel]').onclick=()=>dialog.close();
    $('[data-syllabus-course-form]').onsubmit=async(event)=>{event.preventDefault();const form=event.currentTarget;try{await request('/syllabi/class-courses',{method:'POST',body:JSON.stringify({standard_id:Number(form.standard_id.value),course_name:form.course_name.value.trim()})});dialog.close();await loadSyllabusLibrary();}catch(error){const box=$('[data-syllabus-course-error]');box.textContent=error.message;box.hidden=false;}};
    const subjectForm=$('[data-syllabus-inline-subject]');$('[data-syllabus-add-subject]').onclick=()=>{subjectForm.hidden=false;subjectForm.querySelector('input').focus();};$('[data-syllabus-subject-cancel]').onclick=()=>{subjectForm.reset();subjectForm.hidden=true;};
    subjectForm.onsubmit=async(event)=>{event.preventDefault();const name=subjectForm.subject_name.value.trim();if(!name)return;const course=select.value;try{const saved=await request('/syllabi/create',{method:'POST',body:JSON.stringify({title:`${course} ${name}`,class_name:course==='General'?'':course,subject_name:name,status:'ACTIVE'})});syllabusSelected=responseData(saved);subjectForm.reset();subjectForm.hidden=true;await loadSyllabusLibrary();}catch(error){showFeedback(error.message,true);}};
    $('[data-syllabus-add-unit]').onclick=()=>addLibraryItem('UNIT');
    $('[data-syllabus-import]').onclick=()=>{if(!syllabusSelected)return showFeedback('Select a subject first.',true);$('[data-syllabus-import-file]').click();};
    $('[data-syllabus-import-file]').onchange=async(event)=>{const file=event.target.files?.[0];if(!file||!syllabusSelected)return;const body=new FormData();body.append('file',file);try{await request(`/syllabi/${syllabusSelected.id}/import`,{method:'POST',body});syllabusBlocksByItem.clear();await loadSyllabusTree(syllabusSelected.id);showFeedback('Syllabus outline imported.');}catch(error){showFeedback(error.message,true);}event.target.value='';};
    $('[data-syllabus-export]').onclick=()=>{if(!syllabusSelected)return showFeedback('Select a subject first.',true);const render=(items)=>items.map((item)=>`<li><b>${esc(item.title)}</b>${childrenOf(item).length?`<ul>${render(childrenOf(item))}</ul>`:''}</li>`).join('');const win=window.open('','_blank');if(!win)return;win.document.write(`<!doctype html><title>${esc(syllabusName(syllabusSelected))}</title><style>body{font:16px Arial;padding:35px;color:#16354d}h1{color:#087e73}li{margin:10px 0}</style><h1>${esc(syllabusName(syllabusSelected))}</h1><p>${esc(syllabusCourse(syllabusSelected))}</p><ul>${render(syllabusTreeData)}</ul>`);win.document.close();win.focus();win.print();};
  }
  async function loadSyllabusMapping() {
    showSyllabusSurface('mapping');
    const [optionsResult, listResult] = await Promise.all([request('/syllabi/mappings/options'), request('/syllabi/list?page=1&limit=100')]);
    const options = responseData(optionsResult); const available = findRows(responseData(listResult));
    const container = $('[data-syllabus-mapping-classes]'); container.replaceChildren();
    const assignments = [];
    (options.classes || []).forEach((group) => {
      const standard = group.standard || {}; const section = document.createElement('section'); section.className = 'syllabus-assignment'; const title = document.createElement('h4'); title.textContent = [standard.class_name, standard.section].filter(Boolean).join(' - ') || `Class ${standard.id}`; section.append(title);
      const grid = document.createElement('div'); grid.className = 'syllabus-assignment-grid';
      (group.subjects || []).forEach((subject) => { const field = document.createElement('label'); field.className = 'syllabus-assignment-subject'; const label = document.createElement('span'); label.textContent = subject.name || `Subject ${subject.id}`; const select = document.createElement('select'); select.className = 'syllabus-mapping-select'; select.dataset.standardId = standard.id; select.dataset.subjectId = subject.id; select.add(new Option('Not assigned', '')); available.filter((row) => String(row.status || '').toUpperCase() !== 'ARCHIVED').forEach((row) => select.add(new Option(`${syllabusCourse(row)} · ${syllabusName(row)}`, row.id))); const current = subject.mappings?.[0]; if (current) select.value = String(current.syllabus_id); select.dataset.mappingId = current?.id || ''; field.append(label, select); grid.append(field); });
      section.append(grid); container.append(section);
    });
    $('[data-syllabus-mapping-refresh]').onclick = () => loadSyllabusMapping().catch((error) => showFeedback(error.message,true));
    const save = document.createElement('button'); save.type = 'button'; save.className = 'primary-button'; save.textContent = 'Save assignments'; save.addEventListener('click', async () => { try { const selects = [...container.querySelectorAll('select')]; const creates = new Map(); for (const select of selects) { const mappingId = select.dataset.mappingId; const original = mappingId ? (options.classes || []).flatMap((x) => x.subjects || []).flatMap((subject) => subject.mappings || []).find((mapping) => String(mapping.id) === mappingId) : null; if (original && String(original.syllabus_id) === String(select.value)) continue; if (original) await request(`/syllabi/mappings/${original.id}/retire?confirm=true`, { method:'POST' }); if (!select.value) continue; const syllabusId=Number(select.value), pair={standard_id:Number(select.dataset.standardId),subject_id:Number(select.dataset.subjectId)}; const group=creates.get(syllabusId)||[];group.push(pair);creates.set(syllabusId,group); } for (const [syllabusId,pairs] of creates) await request('/syllabi/mappings',{method:'POST',body:JSON.stringify({syllabus_id:syllabusId,assignments:pairs})}); await loadSyllabusMapping(); showFeedback('Syllabus assignments saved.'); } catch (error) { showFeedback(error.message,true); } }); container.prepend(save);
  }
  async function loadSyllabusViewer() {
    showSyllabusSurface('viewer'); const result = await request('/syllabi/viewer/mappings'); const rows = findRows(responseData(result)); const list = $('[data-syllabus-viewer-classes]'); list.replaceChildren();
    const groups = new Map(); rows.forEach((row) => { const standard = row.standard || {}; const label = [standard.class_name || row.class_name || row.standard_name, standard.section || row.section].filter(Boolean).join(' - ') || `Class ${row.standard_id}`; const values = groups.get(label) || []; values.push(row); groups.set(label, values); });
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
