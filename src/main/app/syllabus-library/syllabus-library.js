(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const $ = (selector, scope = page) => scope.querySelector(selector);
  const $global = (selector) => document.querySelector(selector);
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
  const moduleLoading = $('[data-module-loading]');
  const libraryLoadState = $('[data-syllabus-load-state]');
  const libraryErrorState = $('[data-syllabus-error-state]');
  const libraryErrorCopy = $('[data-syllabus-error-copy]');
  let syllabusRows = [];
  let syllabusCurrentCourse = '';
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
    if (moduleLoading) moduleLoading.hidden = true;
    const moduleEmpty = $('[data-module-empty]'); if (moduleEmpty) moduleEmpty.hidden = true;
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
  const esc = (value) => String(value ?? '').replace(/[&<>"']/g, (ch) => ({ '&':'&amp;', '<':'&lt;', '>':'&gt;', '"':'&quot;', "'":'&#39;' })[ch]);
  const childrenOf = (item) => Array.isArray(item.children) ? item.children : [];
  const kindOf = (item) => String(item.item_type || item.itemType || 'CHAPTER').toUpperCase();
  async function loadItemBlocks(item) {
    const key=String(item.id); if(syllabusBlocksByItem.has(key))return syllabusBlocksByItem.get(key);
    const result=await request(`/syllabi/${syllabusSelected.id}/items/${item.id}/blocks`);const blocks=findRows(responseData(result));syllabusBlocksByItem.set(key,blocks);return blocks;
  }
  async function addLibraryBlock(item,type) {
    if (type === 'RICH_TEXT') return addRichTextBlock(item);
    if(type==='ATTACHMENT'){const input=document.createElement('input');input.type='file';input.onchange=async()=>{const file=input.files?.[0];if(!file)return;const body=new FormData();body.append('file',file);body.append('item_id',item.id);body.append('purpose','RESOURCE');body.append('title',file.name);try{await request(`/syllabi/${syllabusSelected.id}/blocks/attachment`,{method:'POST',body});syllabusBlocksByItem.clear();await loadSyllabusTree(syllabusSelected.id);}catch(error){showFeedback(error.message,true);}};input.click();return;}
    return editResourceBlock(item,type);
  }
  async function addRichTextBlock(item, existing = null) {
    const dialog = $global('[data-syllabus-note-dialog]');
    const form = $global('[data-syllabus-note-form]');
    const titleField = $global('[data-syllabus-note-title]');
    const purposeField = $global('[data-syllabus-note-purpose]');
    const minutesField = $global('[data-syllabus-note-minutes]');
    const bodyField = $global('[data-syllabus-note-body]');
    const errorBox = $global('[data-syllabus-note-error]');
    const save = $global('[data-syllabus-note-save]');
    if (!dialog || !form || !window.tinymce) return showFeedback('The rich text editor is unavailable. Refresh the page and try again.', true);
    titleField.value = existing?.title || '';
    purposeField.value = existing?.purpose || 'NOTES';
    minutesField.value = existing?.estimated_minutes ?? '';
    bodyField.value = existing?.body_html || '';
    errorBox.hidden = true;
    save.disabled = false;
    dialog.showModal();
    let editor = window.tinymce.get('syllabus-note-body');
    if (!editor) {
      const editors = await window.tinymce.init({
        target: bodyField,
        height: 340,
        min_height: 260,
        menubar: 'edit insert view format table',
        plugins: 'advlist autolink charmap code directionality fullscreen image link lists preview searchreplace table wordcount',
        toolbar: 'undo redo | blocks fontsize fontfamily | bold italic underline strikethrough | forecolor backcolor | alignleft aligncenter alignright alignjustify | bullist numlist outdent indent | link image table | removeformat | code preview fullscreen',
        browser_spellcheck: true,
        branding: false,
        promotion: false,
        base_url: '/product/assets/vendor/tinymce',
        content_style: '@import url("/product/assets/shared/theme-colors.css"); body { font-family: Inter, Arial, sans-serif; font-size: 14px; line-height: 1.6; color: var(--color-text); } img { max-width: 100%; height: auto; }',
      });
      editor = editors[0];
    }
    editor.setContent(existing?.body_html || '');
    save.textContent = existing ? 'Save changes' : 'Add note';
    form.onsubmit = async (event) => {
      event.preventDefault();
      const title = titleField.value.trim();
      const bodyHtml = editor.getContent().trim();
      const bodyText = new DOMParser().parseFromString(bodyHtml, 'text/html').body.textContent.trim();
      if (!title || (!bodyText && !/<(img|table)\b/i.test(bodyHtml))) {
        errorBox.textContent = 'Add a title and note content before saving.';
        errorBox.hidden = false;
        return;
      }
      save.disabled = true;
      try {
        const body = { item_id: item.id, block_type: 'RICH_TEXT', purpose: purposeField.value, title, body_html: bodyHtml, estimated_minutes: minutesField.value ? Number(minutesField.value) : null };
        if (existing) { body.concurrency_stamp = existing.concurrency_stamp; await request(`/syllabi/${syllabusSelected.id}/blocks/${existing.id}`, { method: 'PUT', body: JSON.stringify(body) }); }
        else await request(`/syllabi/${syllabusSelected.id}/blocks`, { method: 'POST', body: JSON.stringify(body) });
        dialog.close();
        syllabusBlocksByItem.clear();
        await loadSyllabusTree(syllabusSelected.id);
      } catch (error) {
        errorBox.textContent = error.message;
        errorBox.hidden = false;
      } finally { save.disabled = false; }
    };
  }
  const editRichTextBlock = (item, block) => addRichTextBlock(item, block);
  async function editSimpleBlock(item, block) {
    if(String(block.block_type).toUpperCase()==='ATTACHMENT'){const next=prompt('File title',block.title||block.file_name||'');if(next==null)return;try{await request(`/syllabi/${syllabusSelected.id}/blocks/${block.id}`,{method:'PUT',body:JSON.stringify({item_id:item.id,block_type:'ATTACHMENT',purpose:block.purpose||'RESOURCE',title:next.trim(),concurrency_stamp:block.concurrency_stamp})});syllabusBlocksByItem.clear();await loadSyllabusTree(syllabusSelected.id);}catch(error){showFeedback(error.message,true);}return;}
    return editResourceBlock(item, String(block.block_type).toUpperCase(), block);
  }
  async function editResourceBlock(item, type, existing = null) {
    const dialog=$global('[data-syllabus-resource-dialog]'),form=$global('[data-syllabus-resource-form]'),heading=$global('[data-syllabus-resource-heading]'),title=$global('[data-syllabus-resource-title]'),titleLabel=$global('[data-syllabus-resource-title-label]'),purpose=$global('[data-syllabus-resource-purpose]'),minutes=$global('[data-syllabus-resource-minutes]'),url=$global('[data-syllabus-resource-url]'),urlLabel=$global('[data-syllabus-resource-url-label]'),hint=$global('[data-syllabus-resource-hint]'),preview=$global('[data-syllabus-resource-preview]'),previewBox=$global('[data-syllabus-video-preview]'),errorBox=$global('[data-syllabus-resource-error]'),save=$global('[data-syllabus-resource-save]');
    if(!dialog||!form)return showFeedback('The resource editor is unavailable. Refresh the page and try again.',true);
    const isYoutube=type==='YOUTUBE',isOtherVideo=type==='VIDEO_LINK',label=isYoutube?'Video':isOtherVideo?'Other video link':'Link';
    heading.textContent=`${existing?'Edit':'Add'} ${label}`;titleLabel.textContent=isYoutube?'Title':'Title *';title.required=!isYoutube;title.value=existing?.title||'';purpose.value=existing?.purpose||'REFERENCE';minutes.value=existing?.estimated_minutes??'';url.value=existing?.url||'';urlLabel.textContent=isYoutube?'YouTube link *':'Link *';url.placeholder=isYoutube?'https://www.youtube.com/watch?v=...':'https://';url.required=true;hint.hidden=!isOtherVideo;hint.textContent='Shown as a link that opens in a new tab. For YouTube, use Add Video to play it inside the app.';preview.hidden=!isYoutube;previewBox.hidden=true;previewBox.replaceChildren();errorBox.hidden=true;save.disabled=false;save.textContent=existing?'Save changes':'Add resource';
    preview.onclick=async()=>{const videoUrl=url.value.trim();try{const data=responseData(await request(`/syllabi/youtube/lookup?url=${encodeURIComponent(videoUrl)}`));const image=document.createElement('img');image.src=data.thumbnail_url;image.alt='YouTube video preview';const text=document.createElement('div');text.innerHTML=`<strong>${esc(data.title||'YouTube video')}</strong><small>Video preview</small>`;previewBox.replaceChildren(image,text);previewBox.hidden=false;if(!title.value.trim())title.value=data.title||'';}catch(err){errorBox.textContent=err.message;errorBox.hidden=false;} };
    const close=()=>dialog.close();$global('[data-syllabus-resource-close]').onclick=close;$global('[data-syllabus-resource-cancel]').onclick=close;
    form.onsubmit=async(event)=>{event.preventDefault();const cleanTitle=title.value.trim(),cleanUrl=url.value.trim(),mins=minutes.value.trim();if(!isYoutube&&!cleanTitle){errorBox.textContent='Title is required.';errorBox.hidden=false;return;}if(isYoutube&&!/^https?:\/\//i.test(cleanUrl)){errorBox.textContent='Paste a valid YouTube video link.';errorBox.hidden=false;return;}try{const parsed=new URL(cleanUrl);if(!['http:','https:'].includes(parsed.protocol))throw new Error();}catch{errorBox.textContent=isYoutube?'Paste a valid YouTube video link.':'Enter a full link starting with https://';errorBox.hidden=false;return;}if(mins&&(!/^\d+$/.test(mins)||Number(mins)>10000)){errorBox.textContent='Enter estimated minutes as a whole number.';errorBox.hidden=false;return;}save.disabled=true;const body={item_id:item.id,block_type:type,purpose:purpose.value,title:cleanTitle||'YouTube video',url:cleanUrl,estimated_minutes:mins?Number(mins):null};try{if(existing){body.concurrency_stamp=existing.concurrency_stamp;await request(`/syllabi/${syllabusSelected.id}/blocks/${existing.id}`,{method:'PUT',body:JSON.stringify(body)});}else await request(`/syllabi/${syllabusSelected.id}/blocks`,{method:'POST',body:JSON.stringify(body)});dialog.close();syllabusBlocksByItem.clear();await loadSyllabusTree(syllabusSelected.id);}catch(err){errorBox.textContent=err.message;errorBox.hidden=false;}finally{save.disabled=false;}};
    dialog.showModal();
  }
  async function renameSubject(row, course, nameNode = null) {
    const current = syllabusName(row);
    if (!nameNode) {
      const next = prompt('Rename subject', current);
      if (!next?.trim() || next.trim() === current) return;
      return saveSubjectName(row, course, next.trim());
    }
    const input = document.createElement('input'); input.value = current; input.setAttribute('aria-label', 'Rename subject');
    nameNode.replaceWith(input); input.focus(); input.select();
    const finish = async (save) => {
      if (!input.isConnected) return;
      const next = input.value.trim();
      if (!save || !next || next === current) { input.replaceWith(nameNode); return; }
      try { await saveSubjectName(row, course, next); }
      catch (error) { input.replaceWith(nameNode); showFeedback(error.message, true); }
    };
    input.onkeydown = (event) => { if (event.key === 'Enter') { event.preventDefault(); input.blur(); } else if (event.key === 'Escape') finish(false); };
    input.onblur = () => finish(true);
  }
  async function saveSubjectName(row, course, next) {
    await request(`/syllabi/${row.id}`, { method: 'PUT', body: JSON.stringify({ ...row, title: `${course} ${next}`, subject_name: next, class_name: course }) });
    await loadSyllabusLibrary();
  }
  async function renameItem(item, titleNode) {
    if (titleNode.querySelector('input')) return;
    const input = document.createElement('input');
    input.value = item.title || '';
    const finish = async (save) => {
      if (!input.isConnected) return;
      const value = input.value.trim();
      if (!save || !value || value === item.title) { titleNode.textContent = item.title || ''; return; }
      try {
        await request(`/syllabi/${syllabusSelected.id}/items/${item.id}`, { method: 'PUT', body: JSON.stringify({ title: value, concurrency_stamp: item.concurrency_stamp }) });
        syllabusBlocksByItem.clear();
        await loadSyllabusTree(syllabusSelected.id);
      } catch (error) { titleNode.textContent = item.title || ''; showFeedback(error.message, true); }
    };
    titleNode.replaceChildren(input);
    input.focus(); input.select();
    input.onkeydown = (event) => { if (event.key === 'Enter') { event.preventDefault(); input.blur(); } else if (event.key === 'Escape') finish(false); };
    input.onblur = () => finish(true);
  }
  function nextLibraryItemTitle(type,parentId=null){const label=type==='UNIT'?'Unit':type==='CHAPTER'?'Chapter':'Topic';const siblings=parentId==null?syllabusTreeData:findSiblings(syllabusTreeData,parentId)?.find(item=>String(item.id)===String(parentId))?.children||[];const matching=siblings.filter(item=>kindOf(item)===type);let max=matching.length;matching.forEach(item=>{const found=new RegExp(`^${label}\\s+(\\d+)$`,'i').exec(String(item.title||'').trim());if(found)max=Math.max(max,Number(found[1]));});return `${label} ${max+1}`;}
  async function addLibraryItem(type,parentId=null){if(!syllabusSelected)return;try{const title=nextLibraryItemTitle(type,parentId);await request(`/syllabi/${syllabusSelected.id}/items`,{method:'POST',body:JSON.stringify({title,item_type:type,parent_id:parentId})});syllabusBlocksByItem.clear();await loadSyllabusTree(syllabusSelected.id);const pool=parentId==null?syllabusTreeData:findSiblings(syllabusTreeData,parentId)?.find(item=>String(item.id)===String(parentId))?.children||[];const created=pool.find(item=>kindOf(item)===type&&item.title===title);const titleNode=created&&$(`[data-syllabus-item-title="${created.id}"]`);if(titleNode)renameItem(created,titleNode);}catch(error){showFeedback(error.message,true);}}
  function renderLibraryNode(item,depth=0,number='1'){
    const type=kindOf(item),children=childrenOf(item),node=document.createElement('article');node.className=`syllabus-${type.toLowerCase()}-card`;
    const header=document.createElement('header');if(type==='UNIT'){const toggle=document.createElement('button');toggle.type='button';toggle.className='syllabus-node-toggle';toggle.textContent='⌃';header.append(toggle);}else if(type==='CHAPTER'){const badge=document.createElement('span');badge.className='syllabus-chapter-number';badge.textContent=number;header.append(badge);}else{const icon=document.createElement('span');icon.className='syllabus-resource-icon';icon.textContent='▤';header.append(icon);}
    const title=document.createElement(type==='TOPIC'?'b':'span');title.className='syllabus-node-title';title.dataset.syllabusItemTitle=item.id;title.textContent=item.title||type;title.title='Click to rename';title.addEventListener('click',()=>renameItem(item,title));header.append(title);
    const meta=document.createElement('div');meta.className='syllabus-node-metadata';const minutes=Number(item.estimated_minutes||0);if(minutes){const hrs=document.createElement('span');hrs.className='syllabus-hours';hrs.textContent=`◷ ${(minutes/60).toFixed(1)} hrs`;meta.append(hrs);}const count=document.createElement('span');count.textContent=type==='UNIT'?`${children.length} chapters`:type==='CHAPTER'?`${children.length} topics`:'';meta.append(count);header.append(meta);
    const menu=document.createElement('details');menu.className='syllabus-item-menu';menu.innerHTML='<summary aria-label="Item actions">⋮</summary><div class="syllabus-popover"><button data-action="rename" type="button">Rename</button><button data-action="up" type="button">Move up</button><button data-action="delete" class="danger" type="button">Delete</button></div>';header.append(menu);node.append(header);
    const body=document.createElement('div');body.className=type==='UNIT'?'syllabus-unit-body':'syllabus-chapter-body';node.append(body);
    {const tools=document.createElement('div');tools.className='syllabus-content-tools';const childType=type==='UNIT'?'CHAPTER':type==='CHAPTER'?'TOPIC':null;if(childType){const add=document.createElement('button');add.className='primary';add.innerHTML=`<span aria-hidden="true">＋</span> Add ${childType==='CHAPTER'?'Chapter':'Topic'}`;add.onclick=()=>addLibraryItem(childType,item.id);tools.append(add);} [['RICH_TEXT','▤','Notes'],['YOUTUBE','▶','Video'],['LINK','↗','Link'],['ATTACHMENT','⌁','File']].forEach(([kind,icon,label])=>{const b=document.createElement('button');b.innerHTML=`<span aria-hidden="true">${icon}</span> Add ${label}`;b.onclick=()=>addLibraryBlock(item,kind);tools.append(b);});const more=document.createElement('details');more.className='syllabus-more-tools';more.innerHTML='<summary aria-label="More content types">•••</summary><div class="syllabus-popover"><button type="button">Other video link (Vimeo, Drive...)</button></div>';more.querySelector('button').onclick=()=>{more.open=false;addLibraryBlock(item,'VIDEO_LINK');};tools.append(more);body.append(tools);}
    const resources=document.createElement('div');resources.className='syllabus-resource-grid';resources.innerHTML='<div class="syllabus-block-loading"><span class="module-spinner"></span><span>Loading content…</span></div>';body.append(resources);loadItemBlocks(item).then(blocks=>{if(!blocks.length){resources.remove();return;}resources.replaceChildren();blocks.forEach((block,index)=>{const blockType=String(block.block_type||'').toUpperCase(),card=document.createElement('article');card.className=`syllabus-resource-card ${blockType==='YOUTUBE'||blockType==='VIDEO_LINK'?'youtube':blockType==='ATTACHMENT'?'file':blockType==='RICH_TEXT'?'note':'link'}`;const icon=document.createElement('span');icon.className='syllabus-resource-icon';icon.textContent=blockType==='YOUTUBE'||blockType==='VIDEO_LINK'?'▶':blockType==='ATTACHMENT'?'▣':blockType==='RICH_TEXT'?'▤':'↗';const copy=document.createElement('div');copy.className='syllabus-resource-copy';const link=document.createElement(block.url||blockType==='ATTACHMENT'?'a':'b');link.textContent=block.title||block.file_name||'Resource';if(block.url){link.href=block.url;link.target='_blank';link.rel='noopener';}else if(blockType==='ATTACHMENT'){link.href=`/api/syllabi/${syllabusSelected.id}/blocks/${block.id}/file`;link.target='_blank';}const small=document.createElement('small');small.textContent=blockType==='ATTACHMENT'?(block.file_name||'Download file'):blockType==='RICH_TEXT'?(block.description||block.purpose||'Notes'):(block.url||'');copy.append(link,small);const menu=document.createElement('details');menu.className='syllabus-resource-menu';menu.innerHTML='<summary aria-label="Resource options">⋮</summary><div class="syllabus-popover"><button data-action="view" type="button">View</button><button data-action="edit" type="button">Edit</button><button data-action="up" type="button">Move up</button><button data-action="down" type="button">Move down</button><button data-action="remove" class="danger" type="button">Remove</button></div>';menu.querySelectorAll('button').forEach(action=>action.onclick=async()=>{menu.open=false;try{if(action.dataset.action==='view'){link.click();return;}if(action.dataset.action==='edit'){if(blockType==='RICH_TEXT')return editRichTextBlock(item,block);return editSimpleBlock(item,block);}if(action.dataset.action==='remove'){if(!confirm('Remove this resource?'))return;await request(`/syllabi/${syllabusSelected.id}/blocks/${block.id}`,{method:'DELETE'});}else{const ids=blocks.map(row=>row.id),next=index+(action.dataset.action==='up'?-1:1);if(next<0||next>=ids.length)return;[ids[index],ids[next]]=[ids[next],ids[index]];await request(`/syllabi/${syllabusSelected.id}/blocks/reorder`,{method:'POST',body:JSON.stringify({item_id:item.id,ordered_ids:ids})});}syllabusBlocksByItem.clear();await loadSyllabusTree(syllabusSelected.id);}catch(error){showFeedback(error.message,true);}});card.append(icon,copy,menu);resources.append(card);});}).catch(error=>{resources.classList.remove('syllabus-resource-grid');resources.classList.add('syllabus-block-error');resources.textContent=`Could not load content: ${error.message}`;});
    children.forEach((child,index)=>body.append(renderLibraryNode(child,depth+1,`${number}.${index+1}`)));
    if(type==='UNIT'){const toggle=header.querySelector('.syllabus-node-toggle');toggle.setAttribute('aria-expanded','true');toggle.setAttribute('aria-label','Collapse unit');toggle.onclick=()=>{body.hidden=!body.hidden;toggle.setAttribute('aria-expanded',String(!body.hidden));toggle.setAttribute('aria-label',body.hidden?'Expand unit':'Collapse unit');};}
    menu.querySelectorAll('[data-action]').forEach(button=>button.onclick=async()=>{menu.open=false;try{if(button.dataset.action==='rename'){const next=prompt('Rename item',item.title||'');if(!next?.trim())return;await request(`/syllabi/${syllabusSelected.id}/items/${item.id}`,{method:'PUT',body:JSON.stringify({title:next.trim(),concurrency_stamp:item.concurrency_stamp})});}else if(button.dataset.action==='delete'){if(!confirm(`Delete “${item.title}” and its contents?`))return;await request(`/syllabi/${syllabusSelected.id}/items/${item.id}`,{method:'DELETE'});}else{const siblings=depth===0?syllabusTreeData:findSiblings(syllabusTreeData,item.id);const index=siblings?.findIndex(x=>String(x.id)===String(item.id))??-1;if(index>0){[siblings[index-1],siblings[index]]=[siblings[index],siblings[index-1]];await request(`/syllabi/${syllabusSelected.id}/items/reorder`,{method:'POST',body:JSON.stringify({ordered_ids:siblings.map(x=>x.id)})});}}syllabusBlocksByItem.clear();await loadSyllabusTree(syllabusSelected.id);}catch(error){showFeedback(error.message,true);}});
    return node;
  }
  function findSiblings(items,id){for(const item of items){if(childrenOf(item).some(child=>String(child.id)===String(id)))return item.children;const result=findSiblings(childrenOf(item),id);if(result)return result;}return null;}
  async function loadSyllabusTree(id, mappingId = null, target = $('[data-syllabus-tree]')) {
    const isMainTree = target === $('[data-syllabus-tree]');
    const isViewerTree = target === $('[data-syllabus-viewer-tree]');
    if (isMainTree || isViewerTree) target.innerHTML = '<div class="syllabus-tree-loading"><span class="module-spinner"></span><span>Loading syllabus outline…</span></div>';
    let result;
    try {
      result = await request(`/syllabi/${id}/tree${mappingId ? `?mapping_id=${mappingId}` : ''}`);
    } catch (error) {
      if (isMainTree || isViewerTree) {
        target.innerHTML = '';
        const state = document.createElement('div'); state.className = 'syllabus-tree-error';
        const message = document.createElement('span'); message.textContent = `Could not load this syllabus: ${error.message}`;
        const retry = document.createElement('button'); retry.type = 'button'; retry.textContent = 'Retry';
        retry.onclick = () => loadSyllabusTree(id, mappingId, target).catch(() => {});
        state.append(message, retry); target.append(state);
      }
      throw error;
    }
    const tree = responseData(result); syllabusTreeData = tree.items || [];
    if (isSyllabusLibrary() && !mappingId && target === $('[data-syllabus-tree]')) {
      target.replaceChildren();
      if (!syllabusTreeData.length) target.innerHTML = '<div class="syllabus-empty">No units or chapters yet. Add the first unit to build this course outline.</div>';
      else syllabusTreeData.forEach((item, index) => target.append(renderLibraryNode(item, 0, String(index + 1))));
      const flat=[]; const visit=(items)=>items.forEach(item=>{flat.push(item);visit(childrenOf(item));}); visit(syllabusTreeData);
      const units=flat.filter(item=>kindOf(item)==='UNIT').length, chapters=flat.filter(item=>kindOf(item)==='CHAPTER').length, topics=flat.filter(item=>kindOf(item)==='TOPIC').length;
      $('[data-syllabus-tree-summary]').textContent=`${units} units · ${chapters} chapters · ${topics} topics`;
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
    if (libraryLoadState) libraryLoadState.hidden = false;
    if (libraryErrorState) libraryErrorState.hidden = true;
    try {
      const [result, optionResult] = await Promise.all([request('/syllabi/list?page=1&limit=100'), request('/syllabi/mappings/options').catch(() => ({ data: { classes: [] } }))]);
      if (libraryLoadState) libraryLoadState.hidden = true;
      if (libraryErrorState) libraryErrorState.hidden = true;
    syllabusRows = findRows(responseData(result)).filter((row) => String(row.status || 'ACTIVE').toUpperCase() !== 'ARCHIVED');
    const groups = responseData(optionResult)?.classes || [];
    syllabusStandards = groups.map((group) => group.standard || {});
    syllabusCourses = groups.flatMap((group) => (group.courses || []).map((course) => ({ ...course, standard: group.standard || {} })));
    const courses = [...new Set([...syllabusRows.map(syllabusCourse), ...syllabusCourses.map((course) => course.course_name)])].filter(Boolean).sort((a,b) => a.localeCompare(b, undefined, {numeric:true}));
    if (!courses.length) courses.push('General');
    if (!courses.includes(syllabusCurrentCourse)) syllabusCurrentCourse = courses[0];
    $('[data-syllabus-course-count]').textContent = `${courses.length} grade${courses.length === 1 ? '' : 's'}`;
    const renderSubjects = () => {
      const currentCourse = syllabusCurrentCourse; const rows = syllabusRows.filter((row) => syllabusCourse(row) === currentCourse);
      const list = $('[data-syllabus-subject-list]'); list.replaceChildren();
      $('[data-syllabus-subject-count]').textContent = `${rows.length} subject${rows.length === 1 ? '' : 's'}`;
      rows.forEach((row) => {
        const card=document.createElement('article');card.dataset.syllabusSubjectId=row.id;card.className=`syllabus-subject-card${String(row.id)===String(syllabusSelected?.id)?' active':''}`;
        const icon=document.createElement('span');icon.className='syllabus-subject-icon';icon.textContent='▤';
        const copy=document.createElement('span');copy.className='syllabus-subject-copy';const name=document.createElement('b');name.textContent=syllabusName(row);const detail=document.createElement('small');detail.textContent='Syllabus course';copy.append(name,detail);
        name.title='Click to rename subject';name.classList.add('syllabus-subject-name');name.addEventListener('click',(event)=>{event.stopPropagation();renameSubject(row,currentCourse,name);});card.addEventListener('click',async(event)=>{if(event.target.closest('details, input'))return;syllabusSelected=row;renderSubjects();try{await loadSyllabusTree(row.id);}catch(error){showFeedback(error.message,true);}});
        const menu=document.createElement('details');menu.className='syllabus-subject-menu';menu.innerHTML='<summary aria-label="Subject actions">⋮</summary><div class="syllabus-popover"><button type="button" data-subject-action="rename">Rename</button><button type="button" class="danger" data-subject-action="archive">Archive</button></div>';
        menu.querySelector('[data-subject-action="rename"]').onclick=()=>renameSubject(row,currentCourse);
        menu.querySelector('[data-subject-action="archive"]').onclick=async()=>{if(!confirm(`Archive ${syllabusName(row)}?`))return;try{await request(`/syllabi/${row.id}/archive`,{method:'POST'});if(String(syllabusSelected?.id)===String(row.id))syllabusSelected=null;await loadSyllabusLibrary();}catch(error){showFeedback(error.message,true);}};
        card.append(icon,copy,menu);list.append(card);
      });
      const gradeList=$('[data-syllabus-grade-list]');gradeList.replaceChildren();
      courses.forEach((courseName)=>{
        const course=syllabusCourses.find((row)=>row.course_name===courseName);
        const grade=document.createElement('div');grade.className=`syllabus-grade-row${courseName===currentCourse?' active':''}`;grade.tabIndex=0;grade.setAttribute('role','button');grade.setAttribute('aria-pressed',String(courseName===currentCourse));grade.setAttribute('aria-label',`Select grade ${courseName}`);
        const choose=document.createElement('span');choose.className='syllabus-grade-select';choose.textContent=courseName;grade.append(choose);
        if(courseName===currentCourse){const selected=document.createElement('em');selected.textContent='Selected';grade.append(selected);}
        const menu=document.createElement('details');menu.className='syllabus-grade-menu';menu.innerHTML=`<summary aria-label="Grade actions">⋮</summary><div class="syllabus-popover"><button type="button" data-grade-action="edit">Edit grade</button>${course?.id?'<button type="button" class="danger" data-grade-action="delete">Delete grade</button>':''}</div>`;
        menu.addEventListener('click',(event)=>event.stopPropagation());menu.querySelector('[data-grade-action="edit"]').onclick=()=>{menu.open=false;openGradeDialog(courseName,true);};
        menu.querySelector('[data-grade-action="delete"]')?.addEventListener('click',async()=>{menu.open=false;if(!confirm(`Delete grade ${courseName}?`))return;try{const links=syllabusCourses.filter((row)=>row.course_name===courseName);for(const link of links)await request(`/syllabi/class-courses/${link.id}`,{method:'DELETE'});if(syllabusCurrentCourse===courseName)syllabusCurrentCourse='';await loadSyllabusLibrary();}catch(error){showFeedback(error.message,true);}});
        const selectGrade=()=>{if(syllabusCurrentCourse===courseName)return;syllabusCurrentCourse=courseName;renderSubjects();};grade.addEventListener('click',(event)=>{if(!event.target.closest('details'))selectGrade();});grade.addEventListener('keydown',(event)=>{if((event.key==='Enter'||event.key===' ')&&!event.target.closest('details')){event.preventDefault();selectGrade();}});
        grade.append(menu);gradeList.append(grade);
      });
      const coverage=$('[data-syllabus-coverage]');coverage.hidden=!rows.length;const populated=rows.filter((row)=>Number(row.item_count||0)>0).length;const percent=rows.length?Math.round(populated/rows.length*100):0;$('[data-syllabus-coverage-percent]').textContent=`${percent}% Complete`;$('[data-syllabus-coverage-bar]').style.width=`${percent}%`;$('[data-syllabus-coverage-copy]').textContent=`${populated} of ${rows.length} subjects have syllabus content.`;
      if(rows.length&&!rows.some((row)=>String(row.id)===String(syllabusSelected?.id)))syllabusSelected=rows[0];
      const chosen=rows.find((row)=>String(row.id)===String(syllabusSelected?.id));
      if(chosen){syllabusSelected=chosen;list.querySelectorAll('[data-syllabus-subject-id]').forEach(card=>card.classList.toggle('active',String(card.dataset.syllabusSubjectId)===String(chosen.id)));loadSyllabusTree(chosen.id).catch((error)=>showFeedback(error.message,true));}
      else{syllabusSelected=null;$('[data-syllabus-tree]').innerHTML='<div class="syllabus-empty">Select a subject to view its syllabus.</div>';$('[data-syllabus-title]').textContent='Select a subject';$('[data-syllabus-tree-summary]').textContent='';}
    };
    renderSubjects();
    $global('[data-syllabus-note-close]').onclick = () => $global('[data-syllabus-note-dialog]').close();
    $global('[data-syllabus-note-cancel]').onclick = () => $global('[data-syllabus-note-dialog]').close();
    const dialog=$global('[data-syllabus-course-dialog]'),courseForm=$global('[data-syllabus-course-form]');
    function openGradeDialog(courseName='',editing=false){courseForm.reset();courseForm.dataset.editingCourse=editing?courseName:'';courseForm.querySelector('h2').textContent=editing?'Edit grade':'Add grade';courseForm.querySelector('[data-syllabus-course-save]').textContent=editing?'Save changes':'Add grade';courseForm.course_name.value=courseName;$global('[data-syllabus-course-error]').hidden=true;dialog.showModal();}
    $('[data-syllabus-add-course]').onclick=()=>openGradeDialog();
    $global('[data-syllabus-course-close]').onclick=()=>dialog.close();$global('[data-syllabus-course-cancel]').onclick=()=>dialog.close();
    courseForm.onsubmit=async(event)=>{event.preventDefault();const form=event.currentTarget;try{const next=form.course_name.value.trim(),previous=form.dataset.editingCourse;if(previous){await request('/syllabi/courses/rename',{method:'POST',body:JSON.stringify({from:previous,to:next})});syllabusCurrentCourse=next;}else{const linked=new Set(syllabusCourses.filter((row)=>row.course_name===next).map((row)=>String(row.standard?.id??row.standard_id)));const targets=syllabusStandards.filter((row)=>!linked.has(String(row.id)));if(!targets.length)throw new Error('That grade already exists.');for(const target of targets)await request('/syllabi/class-courses',{method:'POST',body:JSON.stringify({standard_id:Number(target.id),course_name:next})});syllabusCurrentCourse=next;}dialog.close();await loadSyllabusLibrary();}catch(error){const box=$global('[data-syllabus-course-error]');box.textContent=error.message;box.hidden=false;}};
    const subjectForm=$('[data-syllabus-inline-subject]');$('[data-syllabus-add-subject]').onclick=()=>{subjectForm.hidden=false;subjectForm.querySelector('input').focus();};$('[data-syllabus-subject-cancel]').onclick=()=>{subjectForm.reset();subjectForm.hidden=true;};
    subjectForm.onsubmit=async(event)=>{event.preventDefault();const name=subjectForm.subject_name.value.trim();if(!name)return;const course=syllabusCurrentCourse||'General';try{const saved=await request('/syllabi/create',{method:'POST',body:JSON.stringify({title:`${course} ${name}`,class_name:course==='General'?'':course,subject_name:name,status:'ACTIVE'})});syllabusSelected=responseData(saved);subjectForm.reset();subjectForm.hidden=true;await loadSyllabusLibrary();}catch(error){showFeedback(error.message,true);}};
    $('[data-syllabus-add-unit]').onclick=()=>addLibraryItem('UNIT');
    $('[data-syllabus-import]').onclick=()=>{if(!syllabusSelected)return showFeedback('Select a subject first.',true);$('[data-syllabus-import-file]').click();};
    $('[data-syllabus-import-file]').onchange=async(event)=>{const file=event.target.files?.[0];if(!file||!syllabusSelected)return;const body=new FormData();body.append('file',file);try{await request(`/syllabi/${syllabusSelected.id}/import`,{method:'POST',body});syllabusBlocksByItem.clear();await loadSyllabusTree(syllabusSelected.id);showFeedback('Syllabus outline imported.');}catch(error){showFeedback(error.message,true);}event.target.value='';};
    $('[data-syllabus-export]').onclick=()=>{if(!syllabusSelected)return showFeedback('Select a subject first.',true);const render=(items)=>items.map((item)=>`<li><b>${esc(item.title)}</b>${childrenOf(item).length?`<ul>${render(childrenOf(item))}</ul>`:''}</li>`).join('');const win=window.open('','_blank');if(!win)return;win.document.write(`<!doctype html><title>${esc(syllabusName(syllabusSelected))}</title><link rel="stylesheet" href="/product/assets/shared/theme-colors.css"><style>body{font:16px Arial;padding:35px;color:var(--color-text)}h1{color:var(--color-brand)}li{margin:10px 0}</style><h1>${esc(syllabusName(syllabusSelected))}</h1><p>${esc(syllabusCourse(syllabusSelected))}</p><ul>${render(syllabusTreeData)}</ul>`);win.document.close();win.focus();win.print();};
    } catch (error) {
      if (libraryLoadState) libraryLoadState.hidden = true;
      if (libraryErrorState) libraryErrorState.hidden = false;
      if (libraryErrorCopy) libraryErrorCopy.textContent = `Could not load the syllabus library: ${error.message}`;
      throw error;
    }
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
    groups.forEach((items, label) => {
      const section = document.createElement('section'); section.className = 'syllabus-viewer-class-group';
      const heading = document.createElement('h4'); heading.textContent = label; section.append(heading);
      items.forEach((item) => {
        const subject = item.subject || {};
        const button = document.createElement('button'); button.type = 'button'; button.className = 'syllabus-viewer-subject';
        button.textContent = subject.name || item.subject_name || item.syllabus?.title || item.title || 'Syllabus';
        button.addEventListener('click', () => {
          list.querySelectorAll('.active').forEach((node) => node.classList.remove('active'));
          button.classList.add('active');
          const target = $('[data-syllabus-viewer-tree]');
          loadSyllabusTree(item.syllabus_id, item.id, target).catch((error) => showFeedback(error.message, true));
        });
        section.append(button);
      });
      list.append(section);
    });
    if (!rows.length) list.innerHTML = '<div class="syllabus-plan-empty">No syllabus has been shared with your classes yet.</div>';
    else list.querySelector('.syllabus-viewer-subject')?.click();
  }
  const pagePath = page.dataset.pagePath;
  const retryLibrary = $('[data-syllabus-retry]');
  if (retryLibrary) retryLibrary.onclick = () => loadSyllabusLibrary().catch(() => {});
  if (pagePath === '/syllabus-library/assignments') {
    loadSyllabusMapping().catch((error) => showFeedback(error.message, true));
  } else if (isSyllabusViewer()) {
    loadSyllabusViewer().catch((error) => showFeedback(error.message, true));
  } else {
    loadSyllabusLibrary().catch((error) => showFeedback(error.message, true));
  }
})();
