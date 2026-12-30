(() => {
  const A=window.EllifoAdmin,ui=A.workspace('Permissions','Manage staff access and shared Student or Parent role permissions.');if(!ui)return;
  const roles=[['ADMIN','ADMIN'],['CO_ORDINATOR','Co-Ord'],['TEACHER','TEACHER'],['DRIVER','DRIVER'],['STUDENT','STUDENT'],['PARENT','PARENT']];
  let users=[],catalog=[],entities=[],role='',userId='',entity='',query='',pending={},dirty=false,revision=0,loading=false;
  const roleWide=()=>['STUDENT','PARENT'].includes(role),hasTarget=()=>Boolean(userId)||roleWide(),act=async fn=>{try{await fn();}catch(error){ui.notify(error.message,true);}};
  const unwrapList=value=>Array.isArray(value)?value:Array.isArray(value?.users)?value.users:Array.isArray(value?.permissions)?value.permissions:[];
  const userName=user=>user.name||user.full_name||[user.first_name,user.last_name].filter(Boolean).join(' ')||user.email||`User ${user.id}`;
  const operationLabel=operation=>String(operation).toLowerCase().replaceAll('_',' ').replace(/^./,letter=>letter.toUpperCase());
  const staffForRole=nextRole=>users.filter(user=>!['STUDENT','PARENT'].includes(String(user.role||'').toUpperCase())&&(!nextRole||String(user.role||'').toUpperCase()===nextRole));
  const changeAllowed=()=>!dirty||confirm('Discard unsaved permission changes?');
  function setCatalog(rows){catalog=unwrapList(rows).map(item=>({entity:item.entity,permissions:Array.isArray(item.permissions)?item.permissions:[],userpermission:Array.isArray(item.userpermission)?item.userpermission:[]}));if(!entities.length)entities=catalog.map(item=>({...item,userpermission:[]}));if(!entity||!entities.some(item=>item.entity===entity))entity=entities[0]?.entity||'';}
  async function loadPermissions(){
    const version=++revision;loading=true;dirty=false;pending=Object.fromEntries(catalog.map(item=>[item.entity,[]]));entities=catalog.map(item=>({...item,userpermission:[]}));render();
    try{
      let rows;if(roleWide())rows=await A.request(`/users/permissions/role/${role}`);else if(userId)rows=await A.request(`/users/${encodeURIComponent(userId)}/permissions`);else{entities=catalog.map(item=>({...item,userpermission:[]}));loading=false;render();return;}
      if(version!==revision)return;entities=unwrapList(rows);if(!entities.length)entities=catalog.map(item=>({...item,userpermission:[]}));
      pending=Object.fromEntries(entities.map(item=>[item.entity,[...(item.userpermission||[])]]));
      if(!entities.some(item=>item.entity===entity))entity=entities[0]?.entity||'';
    }finally{if(version===revision){loading=false;render();}}
  }
  async function chooseRole(nextRole){if(!changeAllowed())return;role=nextRole;userId=staffForRole(role)[0]?.id?.toString()||'';await loadPermissions();}
  function render(){
    ui.content.replaceChildren();
    const layout=A.el('div',null,'permission-layout'),sidebar=A.el('aside',null,'permission-sidebar');sidebar.append(A.el('h3','Permissions'));
    const search=A.field('','permission-search',query,'search');search.querySelector('span').classList.add('sr-only');search.querySelector('input').placeholder='Search entity…';search.querySelector('input').setAttribute('aria-label','Search entity');
    const entityNav=A.el('nav',null,'permission-entities');entityNav.setAttribute('aria-label','Permission entities');
    for(const item of entities){const link=A.button(item.entity,()=>{entity=item.entity;render();});link.dataset.entity=item.entity;link.classList.toggle('active',entity===item.entity);if(entity===item.entity)link.setAttribute('aria-current','page');link.hidden=!item.entity.toLowerCase().includes(query.toLowerCase());entityNav.append(link);}
    search.querySelector('input').addEventListener('input',event=>{query=event.target.value;entityNav.querySelectorAll('[data-entity]').forEach(node=>node.hidden=!node.textContent.toLowerCase().includes(query.toLowerCase()));});sidebar.append(search,entityNav);
    const main=A.el('section',null,'permission-main'),toolbar=A.el('div',null,'permission-toolbar'),roleNav=A.el('nav',null,'permission-roles');roleNav.setAttribute('aria-label','Filter by role');
    const all=A.button('All',()=>act(()=>chooseRole('')));all.classList.toggle('active',!role);all.setAttribute('aria-pressed',String(!role));roleNav.append(all);
    for(const [key,label] of roles){const button=A.button(label,()=>act(()=>chooseRole(key)));button.classList.toggle('active',role===key);button.setAttribute('aria-pressed',String(role===key));roleNav.append(button);}toolbar.append(roleNav);
    const controls=A.el('div',null,'permission-controls');if(!roleWide()){
      const matches=staffForRole(role),options=[['','Choose staff member'],...matches.map(user=>[String(user.id),`${userName(user)} · ${String(user.role||'').replaceAll('_',' ')}`])];
      const person=A.select('Staff member',options,userId);person.host.classList.add('permission-person');person.input.addEventListener('change',()=>act(async()=>{if(!changeAllowed()){person.input.value=userId;return;}userId=person.input.value;await loadPermissions();}));controls.append(person.host);
    }
    const actions=A.el('div',null,'permission-actions');const reset=A.button('↻  Reset to Defaults',()=>act(async()=>{if(!confirm('Reset these permissions to the role defaults?'))return;await A.request(roleWide()?`/users/permissions/role/${role}/reset`:`/users/${encodeURIComponent(userId)}/permissions/reset`,{method:roleWide()?'POST':'PUT',body:'{}'});await loadPermissions();ui.notify('Default permissions restored.');}));reset.disabled=!hasTarget()||loading;
    const save=A.button('Save changes',()=>act(async()=>{await A.request('/users/permissions',{method:'PUT',body:JSON.stringify({...roleWide()?{role}:{id:Number(userId)},permissions:Object.entries(pending).map(([name,userpermission])=>({entity:name,userpermission}))})});dirty=false;await loadPermissions();ui.notify('Permissions saved.');}),true);save.disabled=!hasTarget()||!dirty||loading;if(dirty)actions.append(A.el('span','Unsaved changes','permission-dirty-indicator'));actions.append(reset,save);controls.append(actions);toolbar.append(controls);main.append(toolbar);
    const current=entities.find(item=>item.entity===entity);
    if(!current){main.append(A.el('p',loading?'Loading permission entities…':'No permission entities are available for this organization.','admin-empty'));}
    else{
      if(!hasTarget())main.append(A.el('p','Select a staff member or choose Student or Parent to edit role permissions.','permission-hint'));
      const heading=A.el('header',null,'permission-section-heading');heading.append(A.el('h3',`${entity} Permissions`));const selectAll=A.button('Select all',()=>{if(!hasTarget())return;pending[entity]=[...new Set([...(pending[entity]||[]),...(current.permissions||[])])];dirty=true;render();});selectAll.disabled=!hasTarget()||loading;heading.append(selectAll);main.append(heading);
      const table=A.el('div',null,'permission-table');table.append(A.el('div','OPERATION','permission-table-label'));
      for(const action of current.permissions||[]){const row=A.el('label',null,'permission-row'),input=A.el('input');input.type='checkbox';input.checked=pending[entity]?.includes(action)||false;input.disabled=!hasTarget()||loading;input.addEventListener('change',()=>{const selected=pending[entity]||[];pending[entity]=[...selected.filter(other=>other!==action),...(input.checked?[action]:[])];dirty=true;render();});row.append(input,A.el('span',operationLabel(action)));table.append(row);}main.append(table);
    }
    layout.append(sidebar,main);ui.content.append(layout);
  }
  ui.panel.classList.add('access-control-page');
  window.addEventListener('beforeunload',event=>{if(dirty){event.preventDefault();event.returnValue='';}});
  act(async()=>{const [userRows,permissionRows]=await Promise.all([A.request('/users/list'),A.request('/users/permissions/structure')]);users=unwrapList(userRows);setCatalog(permissionRows);const first=staffForRole('')[0];if(first){userId=String(first.id);role='';}await loadPermissions();});
})();
