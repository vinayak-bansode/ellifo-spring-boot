(() => {
  const root = document.querySelector('[data-class-electives]');
  if (!root) return;
  const buttons = [...root.querySelectorAll('[data-class-elective]')];
  const title = root.querySelector('[data-class-elective-title]');
  const status = root.querySelector('[data-class-elective-status]');
  const search = root.querySelector('[data-class-elective-search]');
  const selectAll = root.querySelector('[data-class-elective-all]');
  const list = root.querySelector('[data-class-elective-list]');
  const error = root.querySelector('[data-class-elective-error]');
  const save = root.querySelector('[data-class-elective-save]');
  let subjectId = null, students = [], selected = new Set(), original = new Set();
  let loading = false, saving = false, failed = false, requestId = 0;
  const name = student => `${student.first_name || ''} ${student.last_name || ''}`.trim() || `Student ${student.id}`;
  const dirty = () => selected.size !== original.size || [...selected].some(id => !original.has(id));
  const visible = () => {
    const query = search.value.trim().toLowerCase();
    return students.filter(student => `${name(student)} ${student.roll_number || ''}`.toLowerCase().includes(query));
  };
  async function request(id, options = {}) {
    const response = await fetch(`/subjects/${encodeURIComponent(id)}/students`, {
      credentials: 'same-origin', headers: { Accept: 'application/json', 'Content-Type': 'application/json' }, ...options,
    });
    const result = await response.json().catch(() => ({}));
    if (!response.ok || result.success === false) throw new Error(result.message || 'Could not load or save students.');
    return result.data;
  }
  function render() {
    const rows = visible();
    const blocked = !subjectId || loading || saving || failed;
    search.disabled = blocked;
    selectAll.disabled = blocked || rows.length === 0;
    selectAll.checked = rows.length > 0 && rows.every(student => selected.has(Number(student.id)));
    selectAll.indeterminate = rows.some(student => selected.has(Number(student.id))) && !selectAll.checked;
    save.disabled = blocked || !dirty();
    save.textContent = saving ? 'Saving…' : 'Save students';
    buttons.forEach(button => { button.disabled = saving; });
    status.textContent = loading ? 'Loading students…' : failed ? 'Students could not be loaded. Select the subject to retry.'
      : `${selected.size} of ${students.length} students selected${dirty() ? ' · Unsaved changes' : ''}`;
    list.replaceChildren();
    if (loading || failed) return;
    if (!rows.length) {
      const message = document.createElement('p');
      message.textContent = students.length ? 'No students match your search.' : 'No active students in this class yet.';
      list.append(message);
    }
    rows.forEach(student => {
      const row = document.createElement('div'); row.className = 'class-elective-student';
      const label = document.createElement('label');
      const checkbox = document.createElement('input'); checkbox.type = 'checkbox';
      checkbox.checked = selected.has(Number(student.id)); checkbox.disabled = blocked;
      const text = document.createElement('span'); text.textContent = name(student);
      if (student.roll_number) {
        const roll = document.createElement('small'); roll.textContent = `Roll number ${student.roll_number}`; text.append(roll);
      }
      checkbox.addEventListener('change', () => {
        if (checkbox.checked) selected.add(Number(student.id)); else selected.delete(Number(student.id));
        render();
      });
      label.append(checkbox, text); row.append(label);
      const profile = document.createElement('a'); profile.href = `/students/${encodeURIComponent(student.id)}/view`;
      profile.textContent = 'View student'; profile.setAttribute('aria-label', `View ${name(student)}`);
      row.append(profile); list.append(row);
    });
  }
  async function selectSubject(button) {
    if (saving) return;
    if (dirty() && !window.confirm('Discard unsaved student assignments and switch subjects?')) return;
    const version = ++requestId;
    subjectId = button.dataset.id; students = []; selected = new Set(); original = new Set();
    loading = true; failed = false; search.value = ''; error.hidden = true;
    title.textContent = button.dataset.name;
    buttons.forEach(item => item.setAttribute('aria-pressed', String(item === button)));
    render();
    try {
      const data = await request(subjectId);
      if (version !== requestId) return;
      students = data?.students || [];
      selected = new Set(students.filter(student => student.enrolled).map(student => Number(student.id)));
      original = new Set(selected);
    } catch (failure) {
      if (version !== requestId) return;
      failed = true; error.textContent = failure.message; error.hidden = false;
    } finally {
      if (version === requestId) { loading = false; render(); }
    }
  }
  buttons.forEach(button => button.addEventListener('click', () => selectSubject(button)));
  search.addEventListener('input', render);
  selectAll.addEventListener('change', () => {
    visible().forEach(student => {
      if (selectAll.checked) selected.add(Number(student.id)); else selected.delete(Number(student.id));
    });
    render();
  });
  save.addEventListener('click', async () => {
    if (!subjectId || loading || saving || failed || !dirty()) return;
    saving = true; error.hidden = true; render();
    try {
      await request(subjectId, { method: 'PUT', body: JSON.stringify({ student_ids: [...selected] }) });
      original = new Set(selected);
      window.showToast?.('Optional subject students saved.', 'success');
    } catch (failure) { error.textContent = failure.message; error.hidden = false; }
    finally { saving = false; render(); }
  });
  window.addEventListener('beforeunload', event => {
    if (dirty()) { event.preventDefault(); event.returnValue = ''; }
  });
  if (buttons[0]) selectSubject(buttons[0]);
})();
