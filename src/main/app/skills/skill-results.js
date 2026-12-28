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
  const error = $('[data-skill-results-error]');
  let skill = null;
  let results = [];
  let students = [];
  let editingResult = null;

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
    return [`${student.first_name || ''} ${student.last_name || ''}`.trim(), student.roll_number ? `#${student.roll_number}` : ''].filter(Boolean).join(' ');
  }

  function studentFor(id) { return students.find((student) => String(student.id) === String(id)); }

  function visibleResults() {
    const query = search.value.trim().toLowerCase();
    return results.filter((result) => {
      const student = studentFor(result.student_id);
      return !query || [student ? studentName(student) : `Student ${result.student_id}`, result.term, result.value, result.comment].some((value) => String(value ?? '').toLowerCase().includes(query));
    });
  }

  function renderResults() {
    const visible = visibleResults();
    rows.replaceChildren();
    visible.forEach((result) => {
      const tr = document.createElement('tr');
      const student = studentFor(result.student_id);
      const name = document.createElement('td'); name.className = 'skill-result-student';
      const strong = document.createElement('strong'); strong.textContent = student ? studentName(student) : `Student ${result.student_id}`;
      const secondary = document.createElement('small'); secondary.textContent = student?.class_name || student?.email || '';
      name.append(strong, secondary); tr.append(name);
      [result.term || '—', result.value || '—', result.comment || '—'].forEach((value, index) => { const td = document.createElement('td'); td.textContent = value; if (index === 2) td.className = 'skill-result-comment-cell'; tr.append(td); });
      const visibilityCell = document.createElement('td');
      const visibility = document.createElement('span'); visibility.className = result.is_published ? 'skill-result-badge published' : 'skill-result-badge draft'; visibility.textContent = result.is_published ? 'Published' : 'Draft'; visibilityCell.append(visibility); tr.append(visibilityCell);
      const actions = document.createElement('td');
      const edit = document.createElement('button'); edit.type = 'button'; edit.className = 'skill-result-edit'; edit.textContent = 'Edit'; edit.addEventListener('click', () => openEntry(result)); actions.append(edit); tr.append(actions);
      rows.append(tr);
    });
    $('[data-skill-result-count]').textContent = `${visible.length} of ${results.length} result${results.length === 1 ? '' : 's'}`;
    $('[data-skill-results-empty]').hidden = visible.length > 0;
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
      $('[data-skill-name]').textContent = skill.name || 'Skill results';
      const scope = [skill.level, skill.standard_id ? `Class ${skill.standard_id}` : 'School-wide', skill.type].filter(Boolean).join(' · ');
      $('[data-skill-scope]').textContent = scope;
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

  $('[data-skill-record-open]').addEventListener('click', () => openEntry());
  $('[data-skill-entry-close]').addEventListener('click', () => { panel.hidden = true; });
  $('[data-skill-entry-cancel]').addEventListener('click', () => { panel.hidden = true; });
  search.addEventListener('input', renderResults);
  load();
})();
