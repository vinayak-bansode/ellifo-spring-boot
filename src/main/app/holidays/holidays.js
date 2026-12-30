(() => {
  const root = document.querySelector('[data-holidays-workspace]');
  if (!root) return;
  const $ = (selector, scope = root) => scope.querySelector(selector);
  const list = $('[data-holidays-list]');
  const stats = $('[data-holidays-stats]');
  const next = $('[data-holidays-next]');
  const loading = $('[data-holidays-loading]');
  const feedback = $('[data-holidays-feedback]');
  const dialog = document.querySelector('[data-holidays-dialog]');
  const form = $('[data-holidays-form]', dialog);
  const errorBox = $('[data-holidays-form-error]', dialog);
  const classSelect = $('[data-holidays-classes]', dialog);
  const audienceDropdown = $('[data-holidays-audience-dropdown]', dialog);
  const audienceSummary = $('[data-holidays-audience-summary]', dialog);
  const audienceOptions = $('[data-holidays-audience-options]', dialog);
  const audienceSearch = $('[data-holidays-audience-search]', dialog);
  const durationOutput = $('[data-holidays-duration]', dialog);
  const today = new Date(); today.setHours(0, 0, 0, 0);
  let holidays = [];
  let classes = [];
  let editId = null;
  let editAudienceIds = [];
  let toastTimer;
  const escapeHtml = (value) => String(value ?? '').replace(/[&<>"']/g, (char) => ({ '&':'&amp;', '<':'&lt;', '>':'&gt;', '"':'&quot;', "'":'&#39;' }[char]));
  const rowsFrom = (value) => {
    if (Array.isArray(value)) return value;
    if (!value || typeof value !== 'object') return [];
    for (const key of ['data', 'items', 'content', 'results', 'records', 'rows']) {
      const found = rowsFrom(value[key]); if (found.length) return found;
    }
    return [];
  };
  const api = (path) => `/api${path.startsWith('/') ? path : `/${path}`}`;
  async function request(path, options = {}) {
    const headers = new Headers(options.headers || {}); headers.set('Accept', 'application/json');
    if (options.body && !(options.body instanceof FormData)) headers.set('Content-Type', 'application/json');
    const response = await fetch(api(path), { credentials: 'same-origin', ...options, headers });
    const payload = await response.json().catch(() => ({}));
    if (!response.ok || payload.success === false) throw new Error(payload.message || `Request failed (${response.status}).`);
    return payload;
  }
  const dateOf = (value) => {
    if (!value) return null;
    const date = new Date(value); return Number.isNaN(date.valueOf()) ? null : date;
  };
  const dateKey = (value) => { const date = dateOf(value); return date ? `${date.getFullYear()}-${String(date.getMonth()+1).padStart(2,'0')}-${String(date.getDate()).padStart(2,'0')}` : ''; };
  const fullDate = (value) => { const date = dateOf(value); return date ? new Intl.DateTimeFormat(undefined, { day:'numeric', month:'long', year:'numeric' }).format(date) : 'Date not set'; };
  const shortDate = (value) => { const date = dateOf(value); return date ? new Intl.DateTimeFormat(undefined, { day:'numeric', month:'short' }).format(date) : '—'; };
  const duration = (row) => {
    const start = dateOf(row.start_date ?? row.startDate); const end = dateOf(row.end_date ?? row.endDate) || start;
    return start && end ? Math.max(1, Math.round((Date.UTC(end.getFullYear(),end.getMonth(),end.getDate()) - Date.UTC(start.getFullYear(),start.getMonth(),start.getDate())) / 86400000) + 1) : 1;
  };
  const startOf = (row) => dateOf(row.start_date ?? row.startDate);
  const statusFor = (row) => { const start = startOf(row); const end = dateOf(row.end_date ?? row.endDate) || start; if (!start) return 'upcoming'; if (today > end) return 'past'; if (today >= start && today <= end) return 'today'; return 'upcoming'; };
  const showMessage = (message, isError = false) => {
    if (typeof window.showToast === 'function') {
      window.showToast(message, isError ? 'error' : 'success');
      return;
    }
    feedback.textContent = message;
    feedback.classList.toggle('error', isError);
    feedback.hidden = false;
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => { feedback.hidden = true; }, 4200);
  };
  const classLabel = (row) => [
    row.class_name ?? row.className ?? row.name ?? `Class ${row.id}`,
    [row.section, row.stream].filter(Boolean).join(' · '),
  ].filter(Boolean).join(' - ');
  function syncAudience() {
    const selected = new Set([...classSelect.selectedOptions].map((option) => option.value));
    const labels = [...classSelect.selectedOptions].map((option) => option.textContent);
    audienceSummary.textContent = !labels.length ? 'Whole School' : labels.length <= 2 ? labels.join(', ') : `${labels.length} classes selected`;
    audienceSummary.title = !labels.length ? 'Whole School' : labels.join(', ');
    audienceOptions.querySelectorAll('[data-holidays-audience-id]').forEach((input) => {
      input.checked = selected.has(input.dataset.holidaysAudienceId);
    });
    const whole = audienceOptions.querySelector('[data-holidays-audience-whole]');
    if (whole) whole.checked = !selected.size;
  }
  function renderAudience() {
    audienceOptions.replaceChildren();
    const wholeRow = document.createElement('label');
    wholeRow.className = 'holidays-audience-option';
    const whole = document.createElement('input');
    whole.type = 'radio';
    whole.name = 'holidays-audience-mode';
    whole.dataset.holidaysAudienceWhole = '';
    whole.addEventListener('change', () => {
      if (!whole.checked) return;
      [...classSelect.options].forEach((option) => { option.selected = false; });
      syncAudience();
    });
    const wholeLabel = document.createElement('span');
    wholeLabel.textContent = 'Whole School';
    wholeRow.append(whole, wholeLabel);
    audienceOptions.append(wholeRow);

    const query = audienceSearch.value.trim().toLocaleLowerCase();
    const filteredClasses = [...classes].sort((a, b) => classLabel(a).localeCompare(classLabel(b), undefined, { numeric: true }))
      .filter((row) => !query || classLabel(row).toLocaleLowerCase().includes(query));
    filteredClasses.forEach((row) => {
      const option = [...classSelect.options].find((item) => item.value === String(row.id));
      if (!option) return;
      const item = document.createElement('label');
      item.className = 'holidays-audience-option';
      const checkbox = document.createElement('input');
      checkbox.type = 'checkbox';
      checkbox.dataset.holidaysAudienceId = option.value;
      checkbox.checked = option.selected;
      checkbox.addEventListener('change', () => {
        option.selected = checkbox.checked;
        syncAudience();
      });
      const text = document.createElement('span');
      text.textContent = classLabel(row);
      item.append(checkbox, text);
      audienceOptions.append(item);
    });
    if (!filteredClasses.length) {
      const empty = document.createElement('p');
      empty.className = 'holidays-audience-empty';
      empty.textContent = query ? 'No matching classes or sections.' : 'No classes are available.';
      audienceOptions.append(empty);
    }
    syncAudience();
  }
  function updateDuration() {
    const start = form.elements.start_date.value;
    const end = form.elements.end_date.value;
    if (!start || !end || end < start) {
      durationOutput.textContent = start && end ? 'Check date range' : 'Select dates';
      durationOutput.classList.toggle('invalid', Boolean(start && end));
      return;
    }
    const toDayNumber = (value) => {
      const [year, month, day] = value.split('-').map(Number);
      return Date.UTC(year, month - 1, day);
    };
    const days = Math.round((toDayNumber(end) - toDayNumber(start)) / 86400000) + 1;
    durationOutput.textContent = `${days} day${days === 1 ? '' : 's'}`;
    durationOutput.classList.remove('invalid');
  }
  const rowTitle = (row) => row.title ?? row.name ?? 'Holiday';
  const audienceText = (row) => { const ids = row.target_audience ?? row.targetAudience ?? []; if (!Array.isArray(ids) || !ids.length) return 'Whole school'; return `${ids.length} ${ids.length === 1 ? 'class' : 'classes'}`; };
  function render() {
    const query = ($('[data-holidays-search]').value || '').trim().toLowerCase();
    const filtered = holidays.filter((row) => `${rowTitle(row)} ${row.body ?? ''} ${row.location ?? ''}`.toLowerCase().includes(query));
    const ordered = [...filtered].sort((a,b) => (startOf(a)?.valueOf() || 0) - (startOf(b)?.valueOf() || 0));
    const yearHolidays = holidays.filter((row) => startOf(row)?.getFullYear() === today.getFullYear());
    const upcomingRows = holidays.filter((row) => statusFor(row) === 'upcoming').sort((a,b) => startOf(a)-startOf(b));
    const upcoming = upcomingRows[0];
    const offDays = yearHolidays.reduce((sum,row) => sum + duration(row), 0);
    stats.innerHTML = `<article class="holiday-stat"><span class="holiday-stat-label">Holidays this year</span><strong>${yearHolidays.length}</strong><small>Published dates in ${today.getFullYear()}</small></article><article class="holiday-stat"><span class="holiday-stat-label">Next holiday</span><strong>${upcoming ? escapeHtml(rowTitle(upcoming)) : 'None scheduled'}</strong><small>${upcoming ? `${Math.max(0, Math.ceil((startOf(upcoming)-today)/86400000))} days away · ${fullDate(upcoming.start_date ?? upcoming.startDate)}` : 'Add a holiday to plan ahead'}</small></article><article class="holiday-stat"><span class="holiday-stat-label">Total off-days</span><strong>${offDays}</strong><small>Across published holidays this year</small></article>`;
    next.innerHTML = upcoming ? `<div class="holiday-next-card"><strong>${escapeHtml(rowTitle(upcoming))}</strong><span>${fullDate(upcoming.start_date ?? upcoming.startDate)} · ${duration(upcoming)} ${duration(upcoming) === 1 ? 'day' : 'days'}</span></div>` : '<p>No upcoming holidays are scheduled.</p>';
    if (!ordered.length) { list.innerHTML = `<div class="holidays-empty"><strong>${query ? 'No matching holidays' : 'No holidays have been published yet'}</strong>${query ? 'Try a different search.' : 'Use Add holiday to create the first calendar entry.'}</div>`; return; }
    const groups = new Map();
    ordered.forEach((row) => { const date = startOf(row); const key = date ? new Intl.DateTimeFormat(undefined,{month:'long',year:'numeric'}).format(date) : 'Unscheduled'; if (!groups.has(key)) groups.set(key,[]); groups.get(key).push(row); });
    list.innerHTML = [...groups].map(([month, items]) => `<section class="holidays-month-group"><h3 class="holidays-month-title">${escapeHtml(month)}</h3>${items.map((row) => { const state = statusFor(row); const start = row.start_date ?? row.startDate; const end = row.end_date ?? row.endDate; const when = end && dateKey(start) !== dateKey(end) ? `${fullDate(start)} – ${fullDate(end)}` : fullDate(start); const label = state === 'past' ? 'Completed' : state === 'today' ? 'In progress' : 'Upcoming'; return `<article class="holiday-row"><div class="holiday-date-badge"><strong>${escapeHtml(shortDate(start).split(' ')[0])}</strong><span>${escapeHtml(shortDate(start).split(' ').slice(1).join(' '))}</span></div><div class="holiday-row-main"><h3>${escapeHtml(rowTitle(row))}</h3><p>${escapeHtml(row.body || when)}</p></div><span class="holiday-row-meta">${escapeHtml(audienceText(row))} · ${duration(row)} ${duration(row) === 1 ? 'day' : 'days'}</span><div class="holiday-row-actions"><span class="holiday-status ${state}">${label}</span><button data-permission="EDIT_EVENT" type="button" data-edit="${escapeHtml(row.id)}" title="Edit holiday" aria-label="Edit ${escapeHtml(rowTitle(row))}">✎</button><button data-permission="DELETE_EVENT" type="button" data-delete="${escapeHtml(row.id)}" title="Delete holiday" aria-label="Delete ${escapeHtml(rowTitle(row))}">×</button></div></article>`; }).join('')}</section>`).join('');
    list.querySelectorAll('[data-edit]').forEach((button) => button.addEventListener('click', () => openForm(holidays.find((row) => String(row.id) === button.dataset.edit))));
    list.querySelectorAll('[data-delete]').forEach((button) => button.addEventListener('click', () => removeHoliday(button.dataset.delete)));
  }
  async function load() {
    loading.hidden = false;
    try { const payload = await request(root.closest('[data-api-path]')?.dataset.apiPath || '/academic-planner/list?type=Holiday&status=Published&page=1&limit=500'); holidays = rowsFrom(payload); render(); }
    catch (error) { showMessage(error.message, true); list.innerHTML = `<div class="holidays-empty"><strong>Could not load holidays</strong>${escapeHtml(error.message)}</div>`; }
    finally { loading.hidden = true; }
  }
  async function loadClasses() {
    try {
      const result = await request('/standards/list');
      classes = rowsFrom(result);
      classSelect.replaceChildren(...classes.map((row) => {
        const option = document.createElement('option');
        option.value = String(row.id);
        option.textContent = classLabel(row);
        option.selected = editId != null && editAudienceIds.includes(option.value);
        return option;
      }));
      renderAudience();
    } catch (error) {
      classes = [];
      classSelect.replaceChildren();
      renderAudience();
      showMessage(`Could not load classes: ${error.message}`, true);
    }
  }
  function openForm(row = null) {
    editId = row?.id ?? null; form.reset(); errorBox.hidden = true; $('[data-holidays-dialog-title]',dialog).textContent = editId ? 'Edit Holiday' : 'Add Holiday';
    $('[data-holidays-save]',dialog).textContent = editId ? 'Save Changes' : 'Save Holiday';
    editAudienceIds = row?.target_audience ?? row?.targetAudience ?? [];
    editAudienceIds = Array.isArray(editAudienceIds) ? editAudienceIds.map(String) : [];
    const todayKey = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, '0')}-${String(today.getDate()).padStart(2, '0')}`;
    if (row) {
      form.elements.title.value = row.title ?? '';
      form.elements.body.value = row.body ?? '';
      form.elements.start_date.value = dateKey(row.start_date ?? row.startDate);
      form.elements.end_date.value = dateKey(row.end_date ?? row.endDate) || form.elements.start_date.value;
    } else {
      form.elements.start_date.value = todayKey;
      form.elements.end_date.value = todayKey;
    }
    $('[data-holidays-details]', dialog).open = Boolean(row?.body);
    [...classSelect.options].forEach((option) => { option.selected = editAudienceIds.includes(option.value); });
    renderAudience();
    updateDuration();
    dialog.showModal();
  }
  async function removeHoliday(id) {
    const row = holidays.find((item) => String(item.id) === String(id)); if (!row || !window.confirm(`Delete “${rowTitle(row)}”?`)) return;
    try { await request(`/academic-planner/delete?ids=${encodeURIComponent(id)}`, { method:'DELETE' }); showMessage('Holiday deleted.'); await load(); }
    catch (error) { showMessage(error.message, true); }
  }
  form.addEventListener('submit', async (event) => {
    event.preventDefault(); errorBox.hidden = true;
    const start = form.elements.start_date.value; const end = form.elements.end_date.value;
    if (end && start && end < start) { errorBox.textContent = 'End date must be on or after the start date.'; errorBox.hidden = false; return; }
    const audience = [...classSelect.selectedOptions].map((option) => Number(option.value)).filter(Number.isFinite);
    const payload = { type:'Holiday', title:form.elements.title.value.trim(), body:form.elements.body.value.trim() || null, start_date:start || null, end_date:end || start || null, status:'Published', color_code:window.EllifoTheme.color('red-500'), target_audience:audience.length ? audience : null };
    const button = $('[data-holidays-save]',dialog); button.disabled = true;
    try { await request(editId ? `/academic-planner/${editId}` : '/academic-planner/create', { method:editId ? 'PUT' : 'POST', body:JSON.stringify(payload) }); dialog.close(); showMessage(editId ? 'Holiday updated.' : 'Holiday added.'); await load(); }
    catch (error) { errorBox.textContent = error.message; errorBox.hidden = false; }
    finally { button.disabled = false; }
  });
  form.elements.start_date.addEventListener('change', () => {
    if (form.elements.end_date.value && form.elements.end_date.value < form.elements.start_date.value) {
      form.elements.end_date.value = form.elements.start_date.value;
    }
    updateDuration();
  });
  form.elements.end_date.addEventListener('change', updateDuration);
  audienceSearch.addEventListener('input', renderAudience);
  $('[data-holidays-audience-reset]', dialog).addEventListener('click', () => {
    [...classSelect.options].forEach((option) => { option.selected = false; });
    syncAudience();
  });
  $('[data-holidays-audience-done]', dialog).addEventListener('click', () => {
    audienceDropdown.open = false;
    audienceDropdown.querySelector('summary').focus();
  });
  audienceDropdown.addEventListener('keydown', (event) => {
    if (event.key === 'Escape') {
      event.preventDefault();
      audienceDropdown.open = false;
      audienceDropdown.querySelector('summary').focus();
    }
    if (event.key === 'Enter' && event.target === audienceSearch) event.preventDefault();
  });
  document.addEventListener('click', (event) => {
    if (!audienceDropdown.contains(event.target)) audienceDropdown.open = false;
  });
  function csvCell(value) { return `"${String(value ?? '').replace(/"/g,'""')}"`; }
  $('[data-holidays-export]')?.addEventListener('click', () => { const lines = [['title','start_date','end_date','body','status'], ...holidays.map((row) => [row.title, dateKey(row.start_date ?? row.startDate), dateKey(row.end_date ?? row.endDate), row.body, row.status])]; const blob = new Blob([lines.map((line) => line.map(csvCell).join(',')).join('\r\n')], { type:'text/csv;charset=utf-8' }); const link = document.createElement('a'); link.href = URL.createObjectURL(blob); link.download = 'school-holidays.csv'; link.click(); URL.revokeObjectURL(link.href); });
  const parseCsv = (text) => { const records=[]; let row=[], value='', quoted=false; for(let i=0;i<text.length;i++){const c=text[i]; if(c==='"'&&quoted&&text[i+1]==='"'){value+='"';i++;}else if(c==='"'){quoted=!quoted;}else if(c===','&&!quoted){row.push(value);value='';}else if((c==='\n'||c==='\r')&&!quoted){if(c==='\r'&&text[i+1]==='\n')i++;row.push(value);if(row.some(Boolean))records.push(row);row=[];value='';}else value+=c;}row.push(value);if(row.some(Boolean))records.push(row);return records; };
  $('[data-holidays-import]')?.addEventListener('change', async (event) => { const file=event.target.files?.[0]; event.target.value=''; if(!file)return; try { const records=parseCsv(await file.text()); if(records.length<2)throw new Error('CSV must include a header and at least one holiday.'); const headers=records[0].map((value)=>value.trim().toLowerCase().replace(/\s+/g,'_')); const titleIndex=headers.indexOf('title')>=0?headers.indexOf('title'):headers.indexOf('name'); const startIndex=headers.indexOf('start_date'); const endIndex=headers.indexOf('end_date'); const bodyIndex=headers.indexOf('body')>=0?headers.indexOf('body'):headers.indexOf('details'); if(titleIndex<0||startIndex<0)throw new Error('CSV needs title and start_date columns.'); let count=0; for(const cells of records.slice(1)){const title=(cells[titleIndex]||'').trim();if(!title)continue;await request('/academic-planner/create',{method:'POST',body:JSON.stringify({type:'Holiday',title,body:bodyIndex>=0?cells[bodyIndex]||null:null,start_date:cells[startIndex]||null,end_date:endIndex>=0?cells[endIndex]||cells[startIndex]||null:cells[startIndex]||null,status:'Published',color_code:window.EllifoTheme.color('red-500')})});count++;}showMessage(`${count} holiday${count===1?'':'s'} imported.`);await load(); }catch(error){showMessage(error.message,true);} });
  $('[data-holidays-add]')?.addEventListener('click', () => openForm()); $('[data-holidays-refresh]')?.addEventListener('click', load); $('[data-holidays-search]')?.addEventListener('input', render);
  if (dialog) {
    $('[data-holidays-close]',dialog)?.addEventListener('click',()=>dialog.close()); $('[data-holidays-cancel]',dialog)?.addEventListener('click',()=>dialog.close());
  }
  Promise.allSettled([loadClasses(),load()]);
})();
