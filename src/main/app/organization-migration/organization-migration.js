(() => {
  const A=window.EllifoAdmin,ui=A.workspace('Migration','Move academic setup, students, and syllabus to a new school year.');if(!ui)return;
  let years=[],history=[],students=[],selected=new Set(),preview=null,previewKey='',sourceRevision=0,previewRevision=0;
  const act=async fn=>{try{await fn();}catch(e){ui.notify(e.message,true);}};
  const tabs=[['academic','Academic setup','Classes, subjects, skills & teachers','calendar-1-copy'],['student-mappings','Student records','Move students between classes','people-copy'],['syllabus','Syllabus','Carry learning plans into a new year','book-copy']];
  const icon=name=>{const node=A.el('i',null,`iconsax icon-${name}`);node.setAttribute('aria-hidden','true');return node;};
  const form=A.el('form',null,'migration-form'),tabNav=A.el('nav',null,'migration-tabs');tabNav.setAttribute('aria-label','Migration type');tabNav.setAttribute('role','tablist');
  const formIntro=A.el('header',null,'migration-form-intro'),formIntroIcon=A.el('span',null,'migration-form-intro-icon'),formIntroCopy=A.el('div',null,'migration-form-intro-copy');formIntroIcon.append(icon('arrow-right-copy'));formIntroCopy.append(A.el('h2','Plan your migration'),A.el('p','Choose the source and destination, preview the changes, then run when everything looks right.'));formIntro.append(formIntroIcon,formIntroCopy);
  const mode=A.select('Academic migration scope',[['academic','Classes, subjects, skills & teachers'],['standards','Classes only'],['subjects','Subjects only'],['teacher-assignments','Teacher assignments'],['student-mappings','Student migration'],['syllabus','Syllabus carry forward']],new URLSearchParams(location.search).get('tab')==='syllabus'?'syllabus':'academic');mode.host.classList.add('migration-mode');mode.input.querySelectorAll('option').forEach(option=>{if(option.value==='student-mappings'||option.value==='syllabus')option.hidden=true;});
  const grid=A.el('div',null,'migration-grid'),source=A.select('Source academic year',[]),target=A.select('Target academic year',[]),sourceClass=A.select('Source class',[['','Choose source class']]),targetClass=A.select('Target class',[['','Choose target class']]);
  grid.append(source.host,target.host,sourceClass.host,targetClass.host);source.host.classList.add('migration-source-year');target.host.classList.add('migration-target-year');sourceClass.host.classList.add('migration-source-class');targetClass.host.classList.add('migration-target-class');
  const studentHost=A.el('section',null,'migration-students'),actions=A.el('div',null,'migration-actions'),resultHost=A.el('div',null,'migration-result');
  const historyHost=A.el('div',null,'migration-history');
  const historyDetail=A.el('section',null,'migration-history-detail');historyDetail.hidden=true;
  function invalidate(){previewRevision++;preview=null;previewKey='';execute.dataset.lockDisabled='true';execute.disabled=true;resultHost.replaceChildren();}
  function getPayload(){const sourceId=Number(source.input.value),targetId=Number(target.input.value);if(!sourceId||!targetId||sourceId===targetId)throw new Error('Choose two different academic years.');const payload={source_academic_year_id:sourceId,target_academic_year_id:targetId};if(mode.input.value==='student-mappings'){if(!sourceClass.input.value||!targetClass.input.value)throw new Error('Choose the source and target classes.');if(!selected.size)throw new Error('Select students to migrate.');Object.assign(payload,{source_standard_id:Number(sourceClass.input.value),target_standard_id:Number(targetClass.input.value),student_ids:[...selected]});}if(mode.input.value==='syllabus')payload.carry_customizations=true;return payload;}
  function previewPath(){return mode.input.value==='syllabus'?'/syllabi/carry-forward/preview':`/migration/${mode.input.value}/${mode.input.value==='student-mappings'?'preview':'dry-run'}`;}
  const previewButton=A.button('Preview changes',()=>act(async()=>{const payload=getPayload(),revision=++previewRevision,key=JSON.stringify({mode:mode.input.value,...payload}),result=await A.request(previewPath(),{method:'POST',body:JSON.stringify(payload)});if(revision!==previewRevision)return;preview=result;previewKey=key;execute.dataset.lockDisabled='false';execute.disabled=false;resultHost.replaceChildren(renderPreview(preview));}));previewButton.classList.add('migration-preview');
  const execute=A.button('Run migration',()=>act(async()=>{const payload=getPayload();if(!preview||previewKey!==JSON.stringify({mode:mode.input.value,...payload}))throw new Error('Preview these selections before running the migration.');if(!confirm('Run the reviewed migration? This changes records in the target academic year.'))return;const path=mode.input.value==='syllabus'?'/syllabi/carry-forward':`/migration/${mode.input.value}`;const report=await A.request(path,{method:'POST',body:JSON.stringify(payload)});invalidate();ui.notify('Migration completed.');A.details('Migration result',report);await loadHistory();}),true);execute.dataset.lockDisabled='true';execute.disabled=true;execute.classList.add('migration-run');actions.append(previewButton,execute);
  form.append(formIntro,mode.host,grid,studentHost,actions,resultHost);const historySection=A.el('section',null,'migration-history-section'),historyHeading=A.el('header',null,'migration-history-heading'),historyTitle=A.el('div',null,'migration-history-heading-copy'),historyCount=A.el('span','0','migration-history-count');historyTitle.append(A.el('h2','Migration history'),A.el('p','Review completed migrations, reports, and available rollback actions.'));historyHeading.append(historyTitle,historyCount);historySection.append(historyHeading,historyHost,historyDetail);ui.content.append(tabNav,form,historySection);
  tabs.forEach(([key,label,description,iconName])=>{const tab=A.button(label,()=>{mode.input.value=key;mode.input.dispatchEvent(new Event('change'));});tab.dataset.migrationTab=key;const copy=A.el('span',null,'migration-tab-copy');copy.append(A.el('span',label,'migration-tab-title'),A.el('small',description));tab.replaceChildren(icon(iconName),copy);tab.setAttribute('role','tab');tab.setAttribute('aria-selected','false');tabNav.append(tab);});
  function fill(select,rows,placeholder){select.replaceChildren();for(const [id,text] of [['',placeholder],...rows]){const option=A.el('option',text);option.value=id;select.append(option);}}
  async function loadClasses(){const revision=++sourceRevision,[from,to]=await Promise.all([source.input.value?A.request(`/standards/list?academic_year_id=${source.input.value}`):[],target.input.value?A.request(`/standards/list?academic_year_id=${target.input.value}`):[]]);if(revision!==sourceRevision)return;const rows=list=>Array.isArray(list)?list.map(c=>[c.id,c.display_name||c.displayName||[c.class_name||c.className||c.name,c.section, c.stream].filter(Boolean).join(' - ')]):[];fill(sourceClass.input,rows(from),'Choose source class');fill(targetClass.input,rows(to),'Choose target class');students=[];selected.clear();renderStudents();}
  function renderStudents(){studentHost.replaceChildren();if(mode.input.value!=='student-mappings'){studentHost.hidden=true;return;}studentHost.hidden=false;const head=A.el('header',null,'migration-student-header');head.append(A.el('h3',`${selected.size} of ${students.length} students selected`),A.button('Select all',()=>{selected=new Set(students.map(s=>Number(s.id)));invalidate();renderStudents();}),A.button('Deselect all',()=>{selected.clear();invalidate();renderStudents();}));studentHost.append(head);if(!students.length){studentHost.append(A.el('p','Choose a source class to load its students.'));return;}const rows=students.map(student=>{const choice=A.el('input');choice.type='checkbox';choice.checked=selected.has(Number(student.id));choice.setAttribute('aria-label',`Migrate ${student.first_name||student.name||student.id}`);choice.addEventListener('change',()=>{if(choice.checked)selected.add(Number(student.id));else selected.delete(Number(student.id));invalidate();renderStudents();});return[choice,[student.first_name,student.last_name].filter(Boolean).join(' ')||student.name,student.roll_number];});studentHost.append(A.table(['','Student','Roll number'],rows));}
  sourceClass.input.addEventListener('change',()=>act(async()=>{invalidate();const current=sourceClass.input.value;const data=await A.request('/students/getStudentByClassid',{method:'POST',body:JSON.stringify({standard_id:Number(current),academic_year_id:Number(source.input.value),limit:1000})});if(sourceClass.input.value!==current)return;students=Array.isArray(data)?data:data?.students||[];selected.clear();renderStudents();}));
  for(const field of [source.input,target.input])field.addEventListener('change',()=>act(async()=>{invalidate();await loadClasses();}));targetClass.input.addEventListener('change',invalidate);
  mode.input.addEventListener('change',()=>{invalidate();const academicMode=['academic','standards','subjects','teacher-assignments'].includes(mode.input.value);mode.host.hidden=!academicMode;sourceClass.host.hidden=targetClass.host.hidden=mode.input.value!=='student-mappings';renderStudents();const tab=academicMode?'academic':mode.input.value;tabNav.querySelectorAll('[data-migration-tab]').forEach(item=>{const active=item.dataset.migrationTab===tab;item.classList.toggle('active',active);item.setAttribute('aria-selected',String(active));});});sourceClass.host.hidden=targetClass.host.hidden=true;mode.input.dispatchEvent(new Event('change'));
  function yearName(id){return years.find(year=>String(year.id)===String(id))?.name||`Year ${id}`;}
  function reportEntries(report){if(!report||typeof report!=='object')return[];return Object.entries(report).filter(([key,value])=>!['source_academic_year_id','target_academic_year_id','source_standard_id','target_standard_id'].includes(key)&&(['number','string'].includes(typeof value)||Array.isArray(value))).slice(0,4);}
  function reportSummary(report){if(!report||typeof report!=='object')return report||'Migration completed';return reportEntries(report).map(([key,value])=>`${Array.isArray(value)?value.length:value} ${key.replaceAll('_',' ')}`).join(' · ')||'Migration completed';}
  function renderPreview(report){
    const panel=A.el('section',null,'migration-preview-panel'),heading=A.el('header',null,'migration-preview-heading'),copy=A.el('div',null,'migration-preview-copy'),badge=A.el('span','Preview ready','migration-preview-badge');
    copy.append(A.el('h3','Review migration preview'),A.el('p','Check the impact summary before you run this migration.'));
    heading.append(copy,badge);
    const metrics=A.el('div',null,'migration-preview-metrics');
    reportEntries(report).forEach(([key,value],index)=>{
      const metric=A.el('article',null,`migration-preview-metric accent-${index+1}`);
      metric.append(A.el('span',key.replaceAll('_',' ')),A.el('strong',String(Array.isArray(value)?value.length:value)));
      metrics.append(metric);
    });
    const details=document.createElement('details');details.className='migration-preview-details';
    const summary=A.el('summary','View technical details');
    const data=A.el('pre',JSON.stringify(report,null,2),'migration-preview-data');
    details.append(summary,data);
    panel.append(heading);
    if(metrics.childElementCount)panel.append(metrics);
    else panel.append(A.el('p',reportSummary(report),'migration-preview-summary'));
    panel.append(details);
    return panel;
  }
  async function showHistoryDetail(run,kind){const record=await A.request(`/migration/${run.id}/${kind}`);historyDetail.replaceChildren();const heading=A.el('header',null,'migration-history-detail-heading');heading.append(A.el('h3',`${kind==='report'?'Migration report':'Migration status'} · #${run.id}`),A.button('Close',()=>{historyDetail.hidden=true;historyDetail.replaceChildren();}));const body=A.el('pre',JSON.stringify(record,null,2),'migration-history-detail-body');historyDetail.append(heading,body);historyDetail.hidden=false;historyDetail.scrollIntoView({block:'nearest',behavior:'smooth'});}
  function renderHistoryCard(run){
    const params=run.params||{},report=run.report||{},from=params.source_academic_year_id,to=params.target_academic_year_id;
    const rawType=run.type||run.migration_type||'Academic setup',type=String(rawType).replaceAll('_',' ').replace(/\b\w/g,letter=>letter.toUpperCase());
    const normalizedType=String(rawType).toLowerCase(),tone=normalizedType.includes('student')?'student':normalizedType.includes('syllabus')?'syllabus':'academic';
    const status=String(run.status||'UNKNOWN'),statusKey=status.toLowerCase().replace(/[^a-z0-9-]/g,'-');
    const card=A.el('article',null,`migration-history-card migration-history-${tone}`);
    const header=A.el('header',null,'migration-history-card-header'),identity=A.el('div',null,'migration-history-identity'),badge=A.el('span',null,'migration-history-type-icon');
    badge.append(icon(tone==='student'?'people-copy':tone==='syllabus'?'book-copy':'calendar-1-copy'));
    const title=A.el('div',null,'migration-history-card-title');
    title.append(A.el('h3',type),A.el('span',`#${run.id}`,'migration-history-id'));
    identity.append(badge,title);
    const statusPill=A.el('span',status,`migration-status-pill ${statusKey}`);
    header.append(identity,statusPill);
    const route=A.el('div',null,'migration-history-route');
    route.append(A.el('span',from?yearName(from):'Source year not set'),icon('arrow-right-copy'),A.el('span',to?yearName(to):'Target year not set'));
    const summary=A.el('p',reportSummary(report),'migration-history-result');
    const date=run.created_at||run.started_at,when=date?new Date(date).toLocaleString(undefined,{day:'2-digit',month:'short',year:'numeric',hour:'2-digit',minute:'2-digit'}):'Date not available';
    const meta=A.el('div',null,'migration-history-meta');meta.append(A.el('span',when));
    const rowActions=A.el('div',null,'migration-history-actions');
    rowActions.append(A.button('Status',()=>act(()=>showHistoryDetail(run,'status'))),A.button('Report',()=>act(()=>showHistoryDetail(run,'report'))));
    if(status.toUpperCase()==='COMPLETED')rowActions.append(A.button('Roll back',()=>act(async()=>{if(!confirm(`Roll back migration #${run.id}?`))return;await A.request(`/migration/${run.id}/rollback`,{method:'POST'});historyDetail.hidden=true;await loadHistory();ui.notify('Migration rolled back.');})));
    meta.append(rowActions);
    card.append(header,route,summary,meta);
    return card;
  }
  async function loadHistory(){
    const data=await A.request('/migration/history');
    history=Array.isArray(data)?data:[];
    historyCount.textContent=String(history.length);
    historyHost.replaceChildren();
    if(!history.length){
      const empty=A.el('div',null,'migration-history-empty'),emptyIcon=A.el('span',null,'migration-history-empty-icon');
      emptyIcon.append(icon('calendar-1-copy'));
      empty.append(emptyIcon,A.el('h3','No migration history yet'),A.el('p','Completed migrations and their reports will appear here.'));
      historyHost.append(empty);
      return;
    }
    const list=A.el('div',null,'migration-history-list');
    history.forEach(run=>list.append(renderHistoryCard(run)));
    historyHost.append(list);
  }
  ui.panel.classList.add('migration-page');act(async()=>{years=await A.request('/academic-years/list');years=Array.isArray(years)?years:[];const rows=years.map(y=>[y.id,y.name]);fill(source.input,rows,'Choose source year');fill(target.input,rows,'Choose target year');source.input.value=String(years.find(y=>y.is_current)?.id||'');await loadClasses();await loadHistory();});
})();
