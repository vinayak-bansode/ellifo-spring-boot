(() => {
  const A=window.EllifoAdmin,ui=A.workspace('Organization settings','Manage submission storage, document signatures, and school working days.');if(!ui)return;
  const catalog=[['GOOGLE_DRIVE','Soft Submission (Drive)'],['document_signature','Document Signatures'],['weekday_config','Weekday & Week Off']];let configs=[],selected='weekday_config',staff=[];
  const act=async fn=>{try{await fn();}catch(e){ui.notify(e.message,true);}};
  const title=key=>key.replaceAll('_',' ').replace(/\b\w/g,c=>c.toUpperCase());
  async function load(){const rows=await A.request('/configs/list');configs=Array.isArray(rows)?rows:[];render();}
  function render(){ui.content.replaceChildren();const split=A.el('div',null,'admin-split'),nav=A.el('nav',null,'admin-nav');nav.setAttribute('aria-label','Configuration categories');const editor=A.el('div');const types=[...catalog,...configs.filter(c=>!catalog.some(([key])=>key===c.config_type)).map(c=>[c.config_type,title(c.config_type)])];
    types.forEach(([key,label])=>{const button=A.button(label,()=>{selected=key;render();});button.classList.toggle('active',key===selected);nav.append(button);});split.append(nav,editor);ui.content.append(split);
    const current=configs.find(c=>c.config_type===selected),data=current?.config_data&&typeof current.config_data==='object'?structuredClone(current.config_data):{};editor.append(A.el('h3',types.find(([key])=>key===selected)?.[1]||title(selected)));
    const form=A.el('form',null,'admin-form'),grid=A.el('div',null,'admin-grid');const active=A.field('Active','is_active',current?current.is_active:true,'checkbox');const description=A.field('Description','description',current?.description,'textarea');grid.append(active,description);
    const readers=[];
    if(selected==='weekday_config'){
      const days=A.el('fieldset',null,'admin-wide');days.append(A.el('legend','Week off days'));const checks=A.el('div',null,'admin-permissions');const selectedDays=Array.isArray(data.week_off_days)?data.week_off_days:['SUNDAY'];for(const day of ['MONDAY','TUESDAY','WEDNESDAY','THURSDAY','FRIDAY','SATURDAY','SUNDAY'])checks.append(A.field(title(day),day,selectedDays.includes(day),'checkbox'));days.append(checks);grid.append(days);readers.push(()=>{data.week_off_days=[...checks.querySelectorAll('input:checked')].map(n=>n.name);});
    }else{
      const entries=A.el('div',null,'admin-grid admin-wide');grid.append(entries);
      function setting(key='',value=''){
        const row=A.el('div',null,'admin-form');const name=A.field('Setting name','setting_key',key);const input=name.querySelector('input');input.required=true;const isStaff=selected==='document_signature' && /teacher|principal|signatory|signature/i.test(key) && (value==='' || Number.isInteger(Number(value)));let field;
        if(isStaff){field=A.select('Staff signature',[['','No signature'],...staff.map(p=>[p.id,p.name||p.full_name||[p.first_name,p.last_name].filter(Boolean).join(' ')||p.email])],value);}
        else {field={host:A.field(title(key)||'Value','setting_value',typeof value==='object'?JSON.stringify(value):value,/secret|token|password/i.test(key)?'password':'text')};field.input=field.host.querySelector('input');}
        const remove=A.button('Remove setting',()=>{row.remove();});row.append(name,field.host,remove);entries.append(row);readers.push(()=>{if(!row.isConnected){delete data[key];return;}const name=input.value.trim();if(!name)throw new Error('Every setting needs a name.');if(key&&key!==name)delete data[key];const raw=field.input.value;if(isStaff)data[name]=raw?Number(raw):null;else if(typeof value==='boolean')data[name]=raw==='true';else if(typeof value==='number')data[name]=Number(raw);else if(value&&typeof value==='object'){try{data[name]=JSON.parse(raw);}catch{throw new Error(`Enter a valid value for ${name}.`);}}else data[name]=raw;});
      }
      Object.entries(data).forEach(([key,value])=>setting(key,value));grid.append(A.button('Add setting',()=>setting()));
      if(selected==='GOOGLE_DRIVE'){
        editor.append(A.el('p',current?.is_active?'Google Drive storage is configured.':'Connect Google Drive using an authorization code from your configured Google application.'));
        const code=A.field('Google authorization code','authCode','','password');const codeInput=code.querySelector('input');grid.append(code,A.button('Connect Drive',()=>act(async()=>{if(!codeInput.value.trim())throw new Error('Enter a Google authorization code first.');await A.request('/homework/configure-drive',{method:'POST',body:JSON.stringify({authCode:codeInput.value.trim()})});codeInput.value='';await load();ui.notify('Google Drive connected.');})));
      }
    }
    const save=A.el('button','Save configuration','btn primary-button');save.type='submit';form.append(grid,save);form.addEventListener('submit',async event=>{event.preventDefault();if(!form.reportValidity())return;save.disabled=true;await act(async()=>{readers.forEach(read=>read());await A.request(`/configs/type/${encodeURIComponent(selected)}`,{method:'POST',body:JSON.stringify({config_type:selected,config_data:data,description:description.querySelector('textarea').value,is_active:active.querySelector('input').checked})});await load();ui.notify('Configuration saved.');});save.disabled=false;});editor.append(form);
  }
  ui.heading.append(A.button('Refresh',()=>act(load)));act(async()=>{const users=await A.request('/users/list').catch(()=>[]);staff=Array.isArray(users)?users:users?.users||[];await load();});
})();
