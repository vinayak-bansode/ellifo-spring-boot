(() => {
  const A=window.EllifoAdmin,ui=A.workspace('Academic years','Manage school years and their student transitions.');if(!ui)return;
  let years=[],query='',status='',loading=false;
  const act=async fn=>{try{await fn();}catch(e){ui.notify(e.message,true);}};
  const yearName=year=>year.name||`${year.start_date||''} – ${year.end_date||''}`;
  const yearStatus=year=>String(year.status||'Upcoming').toLowerCase();
  const dateLabel=value=>{if(!value)return '—';const date=new Date(String(value).length===10?`${value}T00:00:00`:value);return Number.isNaN(date.valueOf())?String(value):`${date.getDate()}/${date.getMonth()+1}/${date.getFullYear()}`;};
  const displayStatus=year=>yearStatus(year).replace(/^./,letter=>letter.toUpperCase());
  function edit(year=null){
    const grid=A.el('div',null,'admin-grid academic-year-form');
    grid.append(A.field('Year name (YYYY-YYYY)','name',year?.name||'','text',true),A.field('Start date','start_date',year?.start_date||'','date',true),A.field('End date','end_date',year?.end_date||'','date',true),A.field('Set as current year','is_current',Boolean(year?.is_current),'checkbox'));
      const modal=A.dialog(year?'Edit academic year':'Add academic year',grid,async form=>{
      const values=Object.fromEntries(new FormData(form));
      if(!/^\d{4}-\d{4}$/.test(String(values.name||'')))throw new Error('Enter the year name in YYYY-YYYY format.');
      if(values.end_date<=values.start_date)throw new Error('End date must be after the start date.');
      const payload={name:values.name.trim(),start_date:values.start_date,end_date:values.end_date,is_current:form.elements.is_current.checked,extra_data:year?.extra_data||{}};
      await A.request(year?`/academic-years/${year.id}`:'/academic-years/create',{method:year?'PUT':'POST',body:JSON.stringify(payload)});
      await load();ui.notify(year?'Academic year updated.':'Academic year created.');
    });
    window.EllifoPermissions.guard(modal.querySelector('button[type="submit"]'),year?'EDIT_ACADEMIC_YEAR':'ADD_ACADEMIC_YEAR');
  }
  async function showStatistics(year){
    const stats=await A.request(`/academic-years/${year.id}/stats`);
    A.details(`${yearName(year)} · ${displayStatus(year)}`,{period:{start:dateLabel(year.start_date),end:dateLabel(year.end_date)},counts:stats?.counts||{},financials:stats?.financials||{}});
  }
  async function setCurrent(year){
    if(!confirm(`Set ${yearName(year)} as the active academic year? School data will use this year.`))return;
    await A.request(`/academic-years/${year.id}/set-current`,{method:'PUT'});
    window.location.reload();
  }
  async function remove(year){
    if(year.is_current)return;
    if(!confirm(`Delete ${yearName(year)}?`))return;
    await A.request(`/academic-years/${year.id}`,{method:'DELETE'});await load();ui.notify('Academic year deleted.');
  }
  function render(){
    ui.content.replaceChildren();
    const toolbar=A.el('div',null,'academic-years-toolbar');
    toolbar.append(A.el('div','▦  Academic Years','academic-years-chip'));
    const search=A.field('','academic-year-search',query,'search');search.querySelector('input').placeholder='Search...';search.querySelector('input').setAttribute('aria-label','Search academic years');
    search.querySelector('input').addEventListener('input',event=>{query=event.target.value;renderList();});toolbar.append(search);
    const filter=A.select('Status',[['','All'],['Active','Active'],['Upcoming','Upcoming'],['Completed','Completed']],status);filter.host.classList.add('academic-years-filter');filter.input.setAttribute('aria-label','Filter academic years by status');filter.input.addEventListener('change',()=>{status=filter.input.value;renderList();});toolbar.append(filter.host);
    toolbar.append(A.button('↯  Migration',()=>{window.location.href='/organization/migration';}));
    toolbar.append(A.permissionButton('ADD_ACADEMIC_YEAR','＋  Add Year',()=>edit(),true));
    const current=years.find(year=>Boolean(year.is_current));
    ui.content.append(toolbar);
    if(current){const banner=A.el('button',null,'academic-current-banner');banner.type='button';banner.append(A.el('span','▦','academic-current-icon'));const copy=A.el('span',null,'academic-current-copy');copy.append(A.el('strong',yearName(current)),A.el('small',`${dateLabel(current.start_date)} - ${dateLabel(current.end_date)}`));banner.append(copy,A.el('span','Active','academic-current-badge'));banner.addEventListener('click',()=>act(()=>showStatistics(current)));ui.content.append(banner);}
    const list=A.el('div',null,'academic-year-list');list.dataset.academicYearList='';ui.content.append(list);renderList();
  }
  function renderList(){
    const host=ui.content.querySelector('[data-academic-year-list]');if(!host)return;host.replaceChildren();
    const filtered=years.filter(year=>(!status||yearStatus(year)===status.toLowerCase())&&yearName(year).toLowerCase().includes(query.trim().toLowerCase()));
    if(loading){host.append(A.el('p','Loading academic years…','admin-empty'));return;}
    if(!filtered.length){host.append(A.el('p',years.length?'No academic years match your search or status filter.':'No academic years yet. Use Add Year to create one.','admin-empty'));return;}
    for(const year of filtered){const current=Boolean(year.is_current),card=A.el('article',null,`academic-year-card${current?' current':''}`);card.tabIndex=0;card.setAttribute('role','button');card.setAttribute('aria-label',`${yearName(year)}, ${displayStatus(year)}. Open year statistics.`);card.addEventListener('click',event=>{if(event.target.closest('button'))return;act(()=>showStatistics(year));});card.addEventListener('keydown',event=>{if((event.key==='Enter'||event.key===' ')&&event.target===card){event.preventDefault();act(()=>showStatistics(year));}});
      card.append(A.el('span',current?'▦':'▣',`academic-year-icon${current?' active':''}`));const copy=A.el('span',null,'academic-year-copy');const title=A.el('span',null,'academic-year-title');title.append(A.el('strong',yearName(year)),A.el('span',displayStatus(year),`academic-year-status ${yearStatus(year)}`));copy.append(title,A.el('small',`◷  ${dateLabel(year.start_date)} - ${dateLabel(year.end_date)}`));card.append(copy);
      const actions=A.el('span',null,'academic-year-actions');if(!current&&yearStatus(year)!=='closed')actions.append(A.permissionButton('EDIT_ACADEMIC_YEAR','☆',()=>act(()=>setCurrent(year))));actions.lastElementChild?.setAttribute('aria-label',`Set ${yearName(year)} as active`);actions.lastElementChild?.setAttribute('title','Set as active');
      actions.append(A.permissionButton('EDIT_ACADEMIC_YEAR','✎',()=>edit(year)));actions.lastElementChild?.setAttribute('aria-label',`Edit ${yearName(year)}`);actions.lastElementChild?.setAttribute('title','Edit year');
      if(!current){actions.append(A.permissionButton('DELETE_ACADEMIC_YEAR','♧',()=>act(()=>remove(year))));actions.lastElementChild?.setAttribute('aria-label',`Delete ${yearName(year)}`);actions.lastElementChild?.setAttribute('title','Delete year');}
      actions.append(A.button('›',()=>act(()=>showStatistics(year))));actions.lastElementChild?.setAttribute('aria-label',`View ${yearName(year)} statistics`);card.append(actions);host.append(card);
    }
  }
  async function load(){loading=true;renderList();try{const rows=await A.request('/academic-years/list');years=Array.isArray(rows)?rows:[];}finally{loading=false;render();}}
  ui.panel.classList.add('academic-years-page');act(load);
})();
