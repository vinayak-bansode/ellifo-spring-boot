(() => {
  const page = document.querySelector('[data-skill-results-page]');
  if (!page) return;
  const skillId = page.dataset.skillId;
  const $ = (selector) => page.querySelector(selector);
  const panel = $('[data-skill-entry-panel]');
  const form = $('[data-skill-entry-form]');
  const studentSelect = $('[data-skill-student]');
  const search = $('[data-skill-result-search]');
  const rows = $('[data-skill-results-rows]');
  const entryHead = $('[data-skill-entry-head]');
  const classFilter = $('[data-skill-class-filter]');
  const error = $('[data-skill-results-error]');
  let skill = null;
  let results = [];
  let students = [];
  let editingResult = null;
  let statusFilter = 'all';
  let classRows = [];
  let draftData = new Map();

  async function request(url, options = {}) {
    const response = await fetch(url, { credentials: 'same-origin', headers: { Accept: 'application/json', ...(options.body ? { 'Content-Type': 'application/json' } : {}) }, ...options });
    const result = await response.json().catch(() => null);
    if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`);
    return result?.data ?? result;
  }

  function notify(message, isError = false) {
    if (typeof window.showToast === 'function') window.showToast(message, isError ? 'error' : 'success');
    else { error.textContent = message; error.hidden = false; }
  }

  function studentName(student) {
    return `${student.first_name || student.firstName || ''} ${student.last_name || student.lastName || ''}`.trim() || student.name || `Student ${student.id}`;
  }

  function studentFor(id) { return students.find((student) => String(student.id) === String(id)); }

  function studentClassId(student) { return student?.standard_id ?? student?.standardId ?? ''; }
  function optionsForSkill() { return Array.isArray(skill?.options) ? skill.options : []; }
  function choicesFor(option) {
    const raw = String(option.label || option.key || '').trim();
    return raw.includes(',') ? raw.split(',').map((value) => value.trim()).filter(Boolean) : [];
  }
  function resultFor(studentId) { return results.find((result) => String(result.student_id ?? result.studentId) === String(studentId)); }
  function dataFor(studentId) {
    if (draftData.has(String(studentId))) return { ...draftData.get(String(studentId)) };
    const result = resultFor(studentId);
    const data = result?.data && typeof result.data === 'object' ? { ...result.data } : {};
    if (!optionsForSkill().length && result?.value != null) data.value = String(result.value);
    if (result?.comment && !data.comment) data.comment = result.comment;
    return data;
  }
  function currentDataFor(studentId) {
    const data = dataFor(studentId);
    rows.querySelectorAll(`[data-student-id="${studentId}"][data-field-key]`).forEach((input) => { data[input.dataset.fieldKey] = input.value; });
    const comment = rows.querySelector(`[data-student-id="${studentId}"][data-skill-comment]`);
    if (comment) data.comment = comment.value;
    draftData.set(String(studentId), { ...data });
    return data;
  }
  function snapshotDrafts() {
    rows.querySelectorAll('[data-student-id][data-field-key]').forEach((input) => {
      const data = draftData.get(input.dataset.studentId) || {};
      data[input.dataset.fieldKey] = input.value;
      draftData.set(input.dataset.studentId, data);
    });
    rows.querySelectorAll('[data-student-id][data-skill-comment]').forEach((input) => {
      const data = draftData.get(input.dataset.studentId) || {};
      data.comment = input.value;
      draftData.set(input.dataset.studentId, data);
    });
  }
  function hasValue(studentId) {
    const data = currentDataFor(studentId);
    return optionsForSkill().length ? optionsForSkill().some((option) => String(data[option.key] || '').trim()) : Boolean(String(data.value || '').trim());
  }
  function updateProgress() {
    const classStudents = students.filter((student) => !classFilter.value || String(studentClassId(student)) === classFilter.value);
    const total = classStudents.length;
    const entered = classStudents.reduce((count, student) => count + (hasValue(student.id) ? 1 : 0), 0);
    const pending = Math.max(0, total - entered);
    const percent = total ? Math.round((entered / total) * 100) : 0;
    $('[data-skill-progress-count]').textContent = `${entered} of ${total} students evaluated`;
    $('[data-skill-progress-percent]').textContent = `${percent}%`;
    $('[data-skill-progress-bar]').style.width = `${percent}%`;
    $('[data-skill-evaluated-pill]').textContent = `${entered} Evaluated`;
    $('[data-skill-pending-pill]').textContent = `${pending} Pending`;
    $('[data-skill-all-count]').textContent = String(total);
    $('[data-skill-evaluated-count]').textContent = String(entered);
    $('[data-skill-pending-count]').textContent = String(pending);
    const classId = classFilter.value;
    const selectedClass = classRows.find((row) => String(row.id) === String(classId));
    $('[data-skill-progress-class]').textContent = selectedClass ? [selectedClass.class_name || selectedClass.name, selectedClass.section].filter(Boolean).join(' · ') : 'All enrolled students';
  }

  function visibleStudents() {
    const query = search.value.trim().toLowerCase();
    return students.filter((student) => {
      const id = student.id;
      const data = dataFor(id);
      const value = optionsForSkill().length ? optionsForSkill().map((option) => data[option.key]).join(' ') : data.value;
      const entered = hasValue(id);
      return (!classFilter.value || String(studentClassId(student)) === classFilter.value) &&
        (statusFilter === 'all' || (statusFilter === 'entered' && entered) || (statusFilter === 'pending' && !entered)) &&
        (!query || [studentName(student), student.roll_number, student.rollNumber, student.admission_number, student.admissionNumber, value, data.comment].some((value) => String(value ?? '').toLowerCase().includes(query)));
    });
  }

  function renderResults() {
    snapshotDrafts();
    const visible = visibleStudents();
    rows.replaceChildren();
    visible.forEach((student) => {
      const tr = document.createElement('tr');
      const studentId = student.id;
      const data = currentDataFor(studentId);
      const name = document.createElement('td'); name.className = 'skill-result-student';
      const identity = document.createElement('div'); identity.className = 'skill-entry-identity';
      const avatar = document.createElement('span'); avatar.className = 'skill-entry-avatar'; avatar.textContent = studentName(student).trim().charAt(0).toUpperCase() || '?';
      const copy = document.createElement('span'); copy.className = 'skill-entry-student-copy';
      const strong = document.createElement('strong'); strong.textContent = studentName(student);
      const secondary = document.createElement('small'); secondary.textContent = [student.roll_number || student.rollNumber ? `Roll #${student.roll_number || student.rollNumber}` : '', student.admission_number || student.admissionNumber ? `ADM: ${student.admission_number || student.admissionNumber}` : ''].filter(Boolean).join(' · ') || `ID #${studentId}`;
      copy.append(strong, secondary); identity.append(avatar, copy);
      if (student.class_name || student.standard_name) { const classLabel = document.createElement('small'); classLabel.className = 'skill-entry-class'; classLabel.textContent = student.class_name || student.standard_name; copy.append(classLabel); }
      name.append(identity); tr.append(name);
      const resultCell = document.createElement('td'); resultCell.className = 'skill-entry-result-cell';
      const options = optionsForSkill();
      const fields = options.length ? options : [{ key: 'value', label: skill.type === 'Numeric' ? 'Score' : 'Result' }];
      fields.forEach((option) => {
        const fieldWrap = document.createElement('div'); fieldWrap.className = 'skill-entry-field-wrap';
        if (options.length > 1) { const label = document.createElement('small'); label.className = 'skill-entry-field-label'; label.textContent = option.label || option.key; fieldWrap.append(label); }
        const input = document.createElement('input'); input.className = 'skill-entry-inline-input'; input.type = !options.length && skill.type === 'Numeric' ? 'number' : 'text'; input.placeholder = option.label || (skill.type === 'Numeric' ? 'Marks / score' : 'Enter result'); input.value = String(data[option.key] || ''); input.dataset.studentId = String(studentId); input.dataset.fieldKey = option.key;
        input.addEventListener('input', () => { updateProgress(); updateStatusCell(studentId, statusCell); });
        fieldWrap.append(input);
        const choices = choicesFor(option);
        if (choices.length) {
          const chips = document.createElement('div'); chips.className = 'skill-entry-choice-chips';
          choices.forEach((choice) => { const chip = document.createElement('button'); chip.type = 'button'; chip.className = String(data[option.key] || '').toLowerCase() === choice.toLowerCase() ? 'selected' : ''; chip.textContent = choice; chip.addEventListener('click', () => { input.value = choice; input.dispatchEvent(new Event('input', { bubbles: true })); chips.querySelectorAll('button').forEach((button) => button.classList.toggle('selected', button === chip)); }); chips.append(chip); });
          fieldWrap.append(chips);
        }
        resultCell.append(fieldWrap);
      });
      tr.append(resultCell);
      const commentCell = document.createElement('td'); commentCell.className = 'skill-entry-comment-cell'; const comment = document.createElement('textarea'); comment.rows = 2; comment.placeholder = 'Remarks & feedback'; comment.value = String(data.comment || ''); comment.dataset.studentId = String(studentId); comment.dataset.skillComment = ''; comment.addEventListener('input', () => { updateProgress(); }); commentCell.append(comment); tr.append(commentCell);
      const statusCell = document.createElement('td'); statusCell.className = 'skill-entry-status-cell'; updateStatusCell(studentId, statusCell); tr.append(statusCell);
      if (!window.EllifoPermissions.can('EDIT_SKILL')) tr.querySelectorAll('input,select,textarea').forEach(input => { input.disabled = true; });
      rows.append(tr);
      updateStatusCell(studentId, statusCell);
    });
    $('[data-skill-result-count]').textContent = `Showing ${visible.length} of ${students.length} enrolled students · ${students.reduce((count, student) => count + (hasValue(student.id) ? 1 : 0), 0)} evaluated`;
    $('[data-skill-results-empty]').hidden = visible.length > 0;
    updateProgress();
  }

  function updateStatusCell(studentId, cell) {
    const entered = [...rows.querySelectorAll(`[data-student-id="${studentId}"][data-field-key]`)].some((input) => input.value.trim());
    cell.replaceChildren(); const badge = document.createElement('span'); badge.className = entered ? 'skill-result-badge published' : 'skill-result-badge draft'; badge.textContent = entered ? 'Evaluated' : 'Pending'; cell.append(badge);
  }

  function fillInputValues() {
    const options = optionsForSkill(); const values = options.length ? options.flatMap((option) => choicesFor(option).length ? choicesFor(option) : [option.label]).filter(Boolean) : [];
    if (!options.length && skill?.type === 'Alphabetic') values.push('A', 'B', 'C', 'D', 'F');
    if (!options.length && skill?.type === 'Behavior') values.push('Exemplary', 'Satisfactory', 'Needs Improvement');
    const select = $('[data-skill-quick-value]'); const quick = $('[data-skill-quick-fill]');
    quick.hidden = values.length === 0;
    select.replaceChildren(...[...new Set(values)].map((value) => new Option(value, value)));
  }

  function renderEntryHeader() {
    const options = optionsForSkill();
    entryHead.innerHTML = `<tr><th>Student identification</th><th>${skill.type === 'Numeric' ? 'Evaluation score' : 'Evaluation result'}${options.length > 1 ? '<small>One field for each configured skill item</small>' : ''}</th><th>Remarks &amp; feedback</th><th>Status</th></tr>`;
  }

  function setValueControl(selected = '') {
    const current = form.querySelector('[data-skill-value]');
    const options = Array.isArray(skill?.options) ? skill.options : [];
    let control;
    if (options.length) {
      control = document.createElement('select'); control.name = 'value'; control.required = true; control.dataset.skillValue = '';
      control.add(new Option('Choose a rating', ''));
      options.forEach((option) => control.add(new Option(option.label, option.key || option.label)));
    } else {
      control = document.createElement('input'); control.name = 'value'; control.required = true; control.dataset.skillValue = '';
      control.type = skill?.type === 'Numeric' ? 'number' : 'text';
    }
    control.value = selected || '';
    if (current) current.replaceWith(control);
  }

  function openEntry(result = null) {
    editingResult = result;
    form.reset();
    $('[data-skill-entry-error]').hidden = true;
    studentSelect.value = result ? String(result.student_id) : '';
    form.elements.namedItem('term').value = result?.term || '';
    form.elements.namedItem('comment').value = result?.comment || '';
    setValueControl(result?.value || '');
    $('[data-skill-entry-heading]').textContent = result ? `Edit result · ${studentFor(result.student_id) ? studentName(studentFor(result.student_id)) : `Student ${result.student_id}`}` : 'Record result';
    studentSelect.disabled = Boolean(result);
    panel.hidden = false;
    panel.scrollIntoView({ behavior: 'smooth', block: 'start' });
  }

  async function load() {
    try {
      const [skillData, resultData, studentData] = await Promise.all([
        request(`/api/skills/${encodeURIComponent(skillId)}`),
        request(`/api/skill-results/list?skill_id=${encodeURIComponent(skillId)}`),
        request('/api/students/list?page=1&limit=1000').catch(() => []),
      ]);
      skill = skillData;
      results = Array.isArray(resultData) ? resultData : [];
      students = Array.isArray(studentData) ? studentData : Array.isArray(studentData?.content) ? studentData.content : [];
      draftData = new Map();
      students.forEach((student) => {
        const result = results.find((item) => String(item.student_id ?? item.studentId) === String(student.id));
        const data = result?.data && typeof result.data === 'object' ? { ...result.data } : {};
        if (!optionsForSkill().length && result?.value != null) data.value = String(result.value);
        if (result?.comment && !data.comment) data.comment = result.comment;
        draftData.set(String(student.id), data);
      });
      classRows = [...new Map(students.map((student) => [String(studentClassId(student)), { id: studentClassId(student), class_name: student.class_name || student.standard_name || `Class ${studentClassId(student)}`, section: student.section, stream: student.stream }]).filter(([id]) => id && id !== 'undefined')).values()];
      classFilter.replaceChildren(new Option('All classes', ''));
      classRows.sort((left, right) => String(left.class_name).localeCompare(String(right.class_name), undefined, { numeric: true })).forEach((row) => classFilter.add(new Option([row.class_name, row.section, row.stream].filter(Boolean).join(' · '), String(row.id))));
      if (skill.standard_id) { classFilter.value = String(skill.standard_id); classFilter.disabled = true; }
      else classFilter.disabled = false;
      $('[data-skill-name]').textContent = skill.name || 'Skill results';
      const scope = [skill.level, skill.standard_id ? `Class ${skill.standard_id}` : 'School-wide', skill.type].filter(Boolean).join(' · ');
      $('[data-skill-scope]').textContent = scope;
      renderEntryHeader(); fillInputValues();
      studentSelect.replaceChildren(new Option('Choose student', ''));
      students.forEach((student) => studentSelect.add(new Option(studentName(student), String(student.id))));
      renderResults();
    } catch (loadError) {
      error.textContent = loadError.message; error.hidden = false;
      $('[data-skill-result-count]').textContent = 'Results could not be loaded';
    }
  }

  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    const errorBox = $('[data-skill-entry-error]');
    const save = $('[data-skill-entry-save]');
    errorBox.hidden = true; save.disabled = true;
    try {
      const values = new FormData(form);
      const studentId = Number(editingResult?.student_id || values.get('student_id'));
      const value = String(values.get('value') || '').trim();
      if (!studentId || !value) throw new Error('Choose a student and enter a result.');
      await request('/api/skill-results/record', { method: 'POST', body: JSON.stringify({ student_id: studentId, skill_id: Number(skillId), term: String(values.get('term') || '').trim() || null, value, comment: String(values.get('comment') || '').trim() || null }) });
      notify(editingResult ? 'Student result updated.' : 'Student result recorded.');
      panel.hidden = true;
      await load();
    } catch (saveError) { errorBox.textContent = saveError.message; errorBox.hidden = false; }
    finally { save.disabled = false; }
  });

  $('[data-skill-entry-close]').addEventListener('click', () => { panel.hidden = true; });
  $('[data-skill-entry-cancel]').addEventListener('click', () => { panel.hidden = true; });
  search.addEventListener('input', renderResults);
  classFilter.addEventListener('change', renderResults);
  page.querySelectorAll('[data-skill-status]').forEach((button) => button.addEventListener('click', () => {
    statusFilter = button.dataset.skillStatus;
    page.querySelectorAll('[data-skill-status]').forEach((item) => { const active = item === button; item.classList.toggle('active', active); item.setAttribute('aria-pressed', String(active)); });
    renderResults();
  }));
  $('[data-skill-quick-apply]').addEventListener('click', () => {
    const value = $('[data-skill-quick-value]').value;
    if (!value) return;
    visibleStudents().forEach((student) => {
      if (hasValue(student.id)) return;
      const input = rows.querySelector(`[data-student-id="${student.id}"][data-field-key]`);
      if (input) { input.value = value; input.dispatchEvent(new Event('input', { bubbles: true })); }
    });
    renderResults();
  });
  $('[data-skill-bulk-save]').addEventListener('click', async (event) => {
    const button = event.currentTarget; const payload = [];
    students.forEach((student) => {
      const data = currentDataFor(student.id);
      const comment = String(data.comment || '').trim();
      const options = optionsForSkill();
      const entered = options.length ? options.some((option) => String(data[option.key] || '').trim()) : String(data.value || '').trim();
      if (!entered && !comment) return;
      const result = resultFor(student.id);
      const primary = options.length ? String(data[options[0].key] || '') : String(data.value || '');
      payload.push({ student_id: Number(student.id), skill_id: Number(skillId), term: result?.term || null, value: primary, comment: comment || null, data });
    });
    if (!payload.length) { notify('Enter at least one student result before saving.', true); return; }
    button.disabled = true;
    try {
      await request('/api/skill-results/bulk-record', { method: 'POST', body: JSON.stringify({ results: payload }) });
      notify('Skill results saved.'); await load();
    } catch (saveError) { error.textContent = saveError.message; error.hidden = false; }
    finally { button.disabled = false; }
  });
  load();
})();
