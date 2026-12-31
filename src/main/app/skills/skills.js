(() => {
  const page = document.querySelector('[data-page-path="/skills"]');
  if (!page) return;
  const $ = (selector, scope = page) => scope.querySelector(selector);
  const dialog = document.querySelector('[data-module-dialog]');
  const form = dialog?.querySelector('[data-module-form]');
  if (!dialog || !form) return;
  const head = $('[data-module-head]');
  const body = $('[data-module-body]');
  const loading = $('[data-module-loading]');
  const empty = $('[data-module-empty]');
  const wrap = $('[data-module-table-wrap]');
  const feedback = $('[data-module-feedback]');
  const dataView = $('[data-module-data-view]');
  const search = $('[data-module-search]');
  const pageSize = $('[data-module-page-size]');
  const pagination = $('[data-module-pagination]');
  const pageSummary = $('[data-module-page-summary]');
  const pageLabel = $('[data-module-page-label]');
  const previous = $('[data-module-previous]');
  const next = $('[data-module-next]');
  const classFilter = $('[data-skill-class-filter]');
  const subjectFilter = $('[data-skill-subject-filter]');
  const levelFilter = $('[data-skill-level-filter]');
  const typeFilter = $('[data-skill-type-filter]');
  const classInput = form.querySelector('[data-skill-class]');
  const subjectInput = form.querySelector('[data-skill-subject]');
  const levelInput = form.elements.namedItem('level');
  const typeInput = form.elements.namedItem('type');
  const optionEditor = form.querySelector('[data-skill-options]');
  let skills = [];
  let standards = [];
  let subjects = [];
  let currentPage = 1;
  let editingId = null;

  async function request(url, options = {}) {
    const response = await fetch(url, { credentials: 'same-origin', headers: { Accept: 'application/json', ...(options.body ? { 'Content-Type': 'application/json' } : {}) }, ...options });
    const result = await response.json().catch(() => null);
    if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`);
    return result?.data ?? result;
  }

  function notify(message, isError = false) {
    if (typeof window.showToast === 'function') window.showToast(message, isError ? 'error' : 'success');
    else { feedback.textContent = message; feedback.classList.toggle('error', isError); feedback.hidden = false; window.setTimeout(() => { feedback.hidden = true; }, 3200); }
  }

  function classText(id) {
    const standard = standards.find((item) => String(item.id) === String(id));
    return standard ? [standard.class_name || `Class ${standard.id}`, standard.section, standard.stream].filter(Boolean).join(' - ') : id ? String(id) : 'School-wide';
  }

  function refillSubjects(select, standardId, blankLabel, selected = '') {
    const available = subjects.filter((item) => String(item.standard_id) === String(standardId));
    select.replaceChildren(new Option(standardId ? 'Select subject' : blankLabel, ''));
    available.forEach((item) => select.add(new Option(item.name, String(item.id))));
    select.disabled = !standardId;
    if (selected && available.some((item) => String(item.id) === String(selected))) select.value = String(selected);
  }

  async function loadOptions() {
    const [classes, subjectRows] = await Promise.all([request('/api/standards/list'), request('/api/subjects/list')]);
    standards = Array.isArray(classes) ? classes : [];
    subjects = Array.isArray(subjectRows) ? subjectRows : [];
    for (const select of [classFilter, classInput]) {
      const label = select === classFilter ? 'All classes' : 'School-wide';
      select.replaceChildren(new Option(label, ''));
      standards.forEach((item) => select.add(new Option(classText(item.id), String(item.id))));
    }
    refillSubjects(subjectFilter, '', 'All subjects');
  }

  function visibleSkills() {
    const query = search.value.trim().toLowerCase();
    return skills.filter((skill) => (!query || [skill.name, skill.description, skill.type, skill.level, classText(skill.standard_id), subjects.find((item) => String(item.id) === String(skill.subject_id))?.name].some((value) => String(value ?? '').toLowerCase().includes(query)))
      && (!classFilter.value || String(skill.standard_id) === classFilter.value)
      && (!subjectFilter.value || String(skill.subject_id) === subjectFilter.value)
      && (!levelFilter.value || skill.level === levelFilter.value)
      && (!typeFilter.value || skill.type === typeFilter.value));
  }

  function button(text, handler, extra = '') {
    const control = document.createElement('button'); control.type = 'button'; control.className = `assessment-action ${extra}`.trim();
    const permissions = { 'Edit skill': 'EDIT_SKILL', Publish: 'EDIT_SKILL', Unpublish: 'EDIT_SKILL', Delete: 'DELETE_SKILL' };
    if (permissions[text]) window.EllifoPermissions.guard(control, permissions[text]);
    const icon = text === 'View / enter results' ? 'task-square' : text === 'Edit skill' ? 'edit' : text === 'Delete' ? 'trash' : text === 'Publish' ? 'send' : 'close-circle';
    control.innerHTML = `<i class="iconsax icon-${icon}-copy" aria-hidden="true"></i><span>${text}</span>`; control.addEventListener('click', handler); return control;
  }

  function actionMenu(items) {
    const menu = document.createElement('details'); menu.className = 'assessment-menu';
    const trigger = document.createElement('summary'); trigger.innerHTML = '<i class="iconsax icon-more-copy" aria-hidden="true"></i>'; trigger.setAttribute('aria-label', 'More actions');
    const panel = document.createElement('div'); panel.className = 'assessment-menu-panel';
    items.forEach(([label, handler, extra]) => panel.append(button(label, () => { menu.open = false; trigger.setAttribute('aria-expanded', 'false'); handler(); }, extra || '')));
    menu.append(trigger, panel);
    trigger.setAttribute('aria-haspopup', 'menu'); trigger.setAttribute('aria-expanded', 'false');
    trigger.addEventListener('click', (event) => {
      event.preventDefault();
      const opening = !menu.open;
      document.querySelectorAll('.assessment-menu[open]').forEach((other) => { other.open = false; other.querySelector('summary')?.setAttribute('aria-expanded', 'false'); });
      menu.open = opening; trigger.setAttribute('aria-expanded', String(opening));
      if (!opening) return;
      const rect = trigger.getBoundingClientRect(); panel.style.position = 'fixed'; panel.style.visibility = 'hidden';
      const width = panel.offsetWidth; const height = panel.offsetHeight;
      const left = Math.max(8, Math.min(window.innerWidth - width - 8, rect.right - width));
      const top = rect.bottom + height + 8 <= window.innerHeight ? rect.bottom + 5 : Math.max(8, rect.top - height - 5);
      panel.style.left = `${left}px`; panel.style.right = 'auto'; panel.style.top = `${top}px`; panel.style.visibility = '';
    });
    if (!document.documentElement.dataset.assessmentMenuDismissBound) {
      document.documentElement.dataset.assessmentMenuDismissBound = 'true';
      const closeMenus = () => document.querySelectorAll('.assessment-menu[open]').forEach((openMenu) => { openMenu.open = false; openMenu.querySelector('summary')?.setAttribute('aria-expanded', 'false'); });
      document.addEventListener('pointerdown', (event) => { if (!event.target.closest('.assessment-menu')) closeMenus(); });
      document.addEventListener('keydown', (event) => { if (event.key === 'Escape') closeMenus(); });
      window.addEventListener('scroll', closeMenus, true);
    }
    return menu;
  }

  function renderSkills() {
    const rows = visibleSkills();
    const perPage = Number(pageSize.value) || 10;
    const pages = Math.max(1, Math.ceil(rows.length / perPage));
    currentPage = Math.min(currentPage, pages);
    const start = (currentPage - 1) * perPage;
    const shown = rows.slice(start, start + perPage);
    head.innerHTML = '<tr><th>Skill name</th><th>Level</th><th>Type</th><th>Class</th><th>Subject</th><th>Action</th></tr>';
    body.replaceChildren();
    shown.forEach((skill) => {
      const tr = document.createElement('tr');
      const title = document.createElement('td'); title.className = 'skill-title-cell';
      const initials = document.createElement('span'); initials.className = 'skill-initials'; initials.textContent = 'AŽ';
      const strong = document.createElement('strong'); strong.textContent = skill.name || 'Untitled skill';
      const description = document.createElement('small'); description.textContent = skill.is_published ? 'Published to students' : 'Draft';
      const titleCopy = document.createElement('span'); titleCopy.className = 'skill-title-copy'; titleCopy.append(strong, description);
      const titleRow = document.createElement('div'); titleRow.className = 'skill-title-row'; titleRow.append(initials, titleCopy); title.append(titleRow); tr.append(title);
      const subject = subjects.find((item) => String(item.id) === String(skill.subject_id));
      const levelCell = document.createElement('td'); const level = document.createElement('span'); level.className = 'skill-scope-badge'; level.textContent = skill.level || 'School'; levelCell.append(level); tr.append(levelCell);
      const typeCell = document.createElement('td'); const type = document.createElement('span'); type.className = 'skill-type-badge'; type.textContent = skill.type || 'Numeric'; typeCell.append(type); tr.append(typeCell);
      const classCell = document.createElement('td'); classCell.textContent = skill.level === 'School' ? '—' : classText(skill.standard_id); tr.append(classCell);
      const subjectCell = document.createElement('td'); subjectCell.textContent = skill.level === 'Subject' ? (subject?.name || '—') : '—'; tr.append(subjectCell);
      const actions = document.createElement('td'); actions.className = 'assessment-actions';
      const results = document.createElement('button'); results.type = 'button'; results.className = 'skill-results-button'; results.setAttribute('aria-label', `View or enter results for ${skill.name || 'skill'}`); results.innerHTML = '<i class="iconsax icon-task-square-copy" aria-hidden="true"></i>';
      results.addEventListener('click', () => window.location.assign(`/skills/${encodeURIComponent(skill.id)}/results`)); const actionRow = document.createElement('div'); actionRow.className = 'module-row-actions'; actions.append(actionRow); actionRow.append(results);
      actionRow.append(actionMenu([
        ['View / enter results', () => window.location.assign(`/skills/${encodeURIComponent(skill.id)}/results`)],
        ['Edit skill', async () => { try { openSkill(await request(`/api/skills/${encodeURIComponent(skill.id)}`)); } catch (error) { notify(error.message, true); } }],
        [skill.is_published ? 'Unpublish' : 'Publish', () => publishSkill(skill)],
        ['Delete', () => deleteSkill(skill), 'danger'],
      ]));
      tr.append(actions); body.append(tr);
    });
    wrap.hidden = shown.length === 0; empty.hidden = rows.length > 0;
    empty.querySelector('[data-module-empty-title]').textContent = skills.length ? 'No skills match these filters' : 'No skills created yet';
    empty.querySelector('[data-module-empty-copy]').textContent = skills.length ? 'Clear or adjust a filter to see skills.' : 'Add a skill and choose its scope, evaluation type, and rating choices.';
    pagination.hidden = rows.length === 0;
    pageSummary.textContent = rows.length ? `Showing ${start + 1}–${Math.min(start + perPage, rows.length)} of ${rows.length} skills` : 'No matching skills';
    pageLabel.textContent = `Page ${currentPage} of ${pages}`; previous.disabled = currentPage <= 1; next.disabled = currentPage >= pages;
    dataView.hidden = false;
  }

  async function loadSkills() {
    loading.hidden = false; feedback.hidden = true;
    try { const data = await request('/api/skills/list'); skills = Array.isArray(data) ? data : []; currentPage = 1; renderSkills(); }
    catch (error) { notify(error.message, true); wrap.hidden = true; empty.hidden = false; dataView.hidden = false; }
    finally { loading.hidden = true; }
  }

  function addOption(option = {}) {
    const row = document.createElement('div'); row.className = 'skill-option-row';
    const key = document.createElement('input'); key.className = 'skill-option-key'; key.placeholder = 'Key (e.g. A)'; key.value = option.key || ''; key.maxLength = 24;
    const label = document.createElement('input'); label.className = 'skill-option-label'; label.placeholder = 'Rating label'; label.value = option.label || ''; label.maxLength = 120;
    const remove = document.createElement('button'); window.EllifoPermissions.guard(remove, 'DELETE_SKILL'); remove.type = 'button'; remove.className = 'skill-option-remove'; remove.textContent = 'Remove'; remove.addEventListener('click', () => row.remove());
    row.append(key, label, remove); optionEditor.append(row);
  }

  function syncScopeFields() {
    const level = levelInput.value;
    const classField = classInput.closest('.module-form-field');
    const subjectField = subjectInput.closest('.module-form-field');
    classField.hidden = level === 'School';
    subjectField.hidden = level !== 'Subject';
    if (level === 'School') { classInput.value = ''; refillSubjects(subjectInput, '', 'Select class first'); }
    if (level === 'Class') { subjectInput.value = ''; }
  }

  function openSkill(skill = null) {
    editingId = skill?.id ?? null; form.reset(); optionEditor.replaceChildren();
    form.querySelector('[data-module-dialog-error]').hidden = true;
    form.elements.namedItem('name').value = skill?.name || '';
    typeInput.value = skill?.type || 'Numeric'; levelInput.value = skill?.level || 'School';
    classInput.value = skill?.standard_id ? String(skill.standard_id) : '';
    refillSubjects(subjectInput, classInput.value, 'Select class first', skill?.subject_id);
    form.elements.namedItem('description').value = skill?.description || '';
    form.elements.namedItem('is_active').checked = skill ? Boolean(skill.is_active) : true;
    form.elements.namedItem('is_published').checked = Boolean(skill?.is_published);
    (skill?.options?.length ? skill.options : (skill?.type === 'Alphabetic' || skill?.type === 'Behavior' ? [{ key: 'A', label: '' }, { key: 'B', label: '' }] : [])).forEach(addOption);
    syncScopeFields();
    dialog.querySelector('[data-module-dialog-title]').textContent = skill ? 'Edit skill' : 'Add skill';
    dialog.showModal();
  }

  async function deleteSkill(skill) {
    if (!window.confirm(`Delete skill “${skill.name}”?`)) return;
    try { await request(`/api/skills/${encodeURIComponent(skill.id)}`, { method: 'DELETE' }); notify('Skill deleted.'); await loadSkills(); }
    catch (error) { notify(error.message, true); }
  }

  async function publishSkill(skill) {
    try { await request(`/api/skills/${encodeURIComponent(skill.id)}`, { method: 'PUT', body: JSON.stringify({ name: skill.name, type: skill.type, level: skill.level, standard_id: skill.standard_id, subject_id: skill.subject_id, description: skill.description, options: skill.options || [], is_active: skill.is_active, is_published: !skill.is_published }) }); notify(skill.is_published ? 'Skill unpublished.' : 'Skill published.'); await loadSkills(); }
    catch (error) { notify(error.message, true); }
  }

  function exportSkills() {
    const values = [['Skill', 'Scope', 'Type', 'Level', 'Active', 'Published'], ...visibleSkills().map((skill) => [skill.name, classText(skill.standard_id), skill.type, skill.level, skill.is_active ? 'Active' : 'Inactive', skill.is_published ? 'Published' : 'Draft'])];
    const csv = values.map((row) => row.map((value) => `"${String(value ?? '').replaceAll('"', '""')}"`).join(',')).join('\r\n');
    const url = URL.createObjectURL(new Blob([`\ufeff${csv}`], { type: 'text/csv;charset=utf-8' }));
    const anchor = document.createElement('a'); anchor.href = url; anchor.download = 'skills.csv'; anchor.click(); URL.revokeObjectURL(url);
  }

  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    const save = form.querySelector('[data-module-dialog-save]'); const errorBox = form.querySelector('[data-module-dialog-error]');
    save.disabled = true; errorBox.hidden = true;
    try {
      const level = levelInput.value;
      if (!form.elements.namedItem('name').value.trim()) throw new Error('Enter a skill name.');
      if (level !== 'School' && !classInput.value) throw new Error('Choose a class for this skill.');
      if (level === 'Subject' && !subjectInput.value) throw new Error('Choose a subject for this skill.');
      const options = [...optionEditor.querySelectorAll('.skill-option-row')].map((row) => ({ key: row.querySelector('.skill-option-key').value.trim(), label: row.querySelector('.skill-option-label').value.trim() })).filter((option) => option.label);
      if ((typeInput.value === 'Alphabetic' || typeInput.value === 'Behavior') && options.length < 2) throw new Error('Add at least two rating choices for this skill type.');
      const payload = { name: form.elements.namedItem('name').value.trim(), type: typeInput.value, level, standard_id: level === 'School' ? null : Number(classInput.value), subject_id: level === 'Subject' ? Number(subjectInput.value) : null, description: form.elements.namedItem('description').value.trim(), is_active: form.elements.namedItem('is_active').checked, is_published: form.elements.namedItem('is_published').checked, options };
      const editing = editingId != null;
      await request(editing ? `/api/skills/${encodeURIComponent(editingId)}` : '/api/skills/create', { method: editing ? 'PUT' : 'POST', body: JSON.stringify(payload) });
      dialog.close(); notify(editing ? 'Skill updated.' : 'Skill created.'); await loadSkills();
    } catch (error) { errorBox.textContent = error.message; errorBox.hidden = false; }
    finally { save.disabled = false; }
  });

  const addBtn = $('[data-module-add]');
  if (addBtn) {
    addBtn.textContent = "Add Skill";
    addBtn.hidden = !window.EllifoPermissions?.can("ADD_SKILL");
    window.EllifoPermissions?.guard(addBtn, "ADD_SKILL");
    addBtn.addEventListener('click', () => openSkill());
  }
  $('[data-module-export]')?.addEventListener('click', exportSkills);
  form?.querySelector('[data-skill-add-option]')?.addEventListener('click', () => addOption());
  classInput?.addEventListener('change', () => refillSubjects(subjectInput, classInput.value, 'Select class first'));
  levelInput?.addEventListener('change', syncScopeFields);
  classFilter?.addEventListener('change', () => { refillSubjects(subjectFilter, classFilter.value, 'All subjects'); currentPage = 1; renderSkills(); });
  [search, subjectFilter, levelFilter, typeFilter, pageSize].forEach((control) => control?.addEventListener('input', () => { currentPage = 1; renderSkills(); }));
  previous?.addEventListener('click', () => { currentPage = Math.max(1, currentPage - 1); renderSkills(); });
  next?.addEventListener('click', () => { currentPage += 1; renderSkills(); });
  dialog?.querySelector('[data-module-dialog-close]')?.addEventListener('click', () => dialog?.close());
  dialog?.querySelector('[data-module-dialog-cancel]')?.addEventListener('click', () => dialog?.close());
  loadOptions().then(loadSkills).catch((error) => notify(error.message, true));
})();
