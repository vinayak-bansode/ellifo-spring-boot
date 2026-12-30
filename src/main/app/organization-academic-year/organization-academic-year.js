(() => {
  const A = window.EllifoAdmin, ui = A.workspace('Academic years', 'Create school years, review their statistics, and manage the current year.'); if (!ui) return;
  let years = [], query = '', status = '', page = 1, size = 10;
  const act = async fn => { try { await fn(); } catch(e) { ui.notify(e.message,true); } };
  const label = year => year.name || `${year.start_date} – ${year.end_date}`;
  function edit(year = null) {
    const grid = A.el('div',null,'admin-grid');
    grid.append(A.field('Name (YYYY-YYYY)','name',year?.name,'text',true), A.field('Start date','start_date',year?.start_date,'date',true), A.field('End date','end_date',year?.end_date,'date',true));
    const state = A.select('Status',['Upcoming','Active','Completed','Closed'].map(v=>[v,v]),year?.status || 'Upcoming'); state.input.name = 'status'; grid.append(state.host,A.field('Current year','is_current',year?.is_current,'checkbox'));
    A.dialog(year ? 'Edit academic year' : 'Add academic year',grid,async form=>{
      const values = Object.fromEntries(new FormData(form)); if (values.end_date <= values.start_date) throw new Error('End date must be after the start date.');
      if (!/^\d{4}-\d{4}$/.test(values.name)) throw new Error('Enter the name as YYYY-YYYY.');
      await A.request(year ? `/academic-years/${year.id}` : '/academic-years/create',{method:year?'PUT':'POST',body:JSON.stringify({...values,is_current:form.elements.is_current.checked,extra_data:year?.extra_data || {}})}); await load();ui.notify('Academic year saved.');
    });
  }
  function render() {
    ui.content.replaceChildren(); const toolbar = A.el('div',null,'admin-toolbar'); const search = A.field('Search years','search',query,'search'); search.querySelector('input').addEventListener('input',e=>{query=e.target.value;page=1;renderTable();});
    const filter = A.select('Status',[['','All statuses'],...['Upcoming','Active','Completed','Closed'].map(v=>[v,v])],status);filter.input.addEventListener('change',()=>{status=filter.input.value;page=1;renderTable();});toolbar.append(search,filter.host,A.button('Add academic year',()=>edit(),true)); ui.content.append(toolbar,A.el('div',null,'admin-year-results')); renderTable();
  }
  function renderTable(){
    const host=ui.content.querySelector('.admin-year-results');host.replaceChildren();const filtered=years.filter(y=>(!status||y.status===status)&&label(y).toLowerCase().includes(query.toLowerCase()));const pages=Math.max(1,Math.ceil(filtered.length/size));page=Math.min(page,pages);
    const rows=filtered.slice((page-1)*size,page*size).map(year=>{const actions=A.el('div',null,'admin-actions');actions.append(A.button('Edit',()=>edit(year)),A.button('Statistics',()=>act(async()=>A.details(label(year),await A.request(`/academic-years/${year.id}/stats`)))));
      if(!year.is_current)actions.append(A.button('Set current',()=>act(async()=>{if(!confirm(`Set ${label(year)} as the current academic year?`))return;await A.request(`/academic-years/${year.id}/set-current`,{method:'PUT'});await load();ui.notify('Current academic year updated. Reload the page to refresh the year selector.');})));
      actions.append(A.button('Delete',()=>act(async()=>{if(!confirm(`Delete ${label(year)}?`))return;await A.request(`/academic-years/${year.id}`,{method:'DELETE'});await load();})));return[label(year),year.start_date,year.end_date,year.status,year.is_current?'Current':'—',actions];});
    host.append(rows.length?A.table(['Year','Start','End','Status','Current','Actions'],rows):A.el('p','No academic years match these filters.','admin-empty'));
    const footer=A.el('div',null,'module-pagination');const perPage=A.select('Rows',[10,20,50,100].map(n=>[n,n]),size);perPage.input.addEventListener('change',()=>{size=Number(perPage.input.value);page=1;renderTable();});footer.append(perPage.host,A.el('span',`${filtered.length} years · Page ${page} of ${pages}`),A.button('Previous',()=>{page=Math.max(1,page-1);renderTable();}),A.button('Next',()=>{page=Math.min(pages,page+1);renderTable();}));host.append(footer);
  }
  async function load(){const rows=await A.request('/academic-years/list');years=Array.isArray(rows)?rows:[];render();}
  ui.heading.append(A.button('Clone next year',()=>act(async()=>{const current=years.find(y=>y.is_current);if(!current)throw new Error('Choose a current academic year first.');if(!confirm(`Create the year after ${label(current)}?`))return;await A.request(`/academic-years/${current.id}/clone-next`,{method:'POST'});await load();ui.notify('Next academic year created.');})),A.button('Refresh',()=>act(load)));
  act(load);
})();
