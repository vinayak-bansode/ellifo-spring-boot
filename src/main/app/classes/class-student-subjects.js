(() => {
  const root = document.querySelector('[data-class-student-subjects]');
  if (!root) return;
  const rows = [...root.querySelectorAll('[data-student-subject-row]')];
  const subjects = [...document.querySelectorAll('[data-class-elective]')];
  const message = root.querySelector('[data-student-subject-message]');
  const search = root.querySelector('[data-student-subject-search]');
  const refresh = root.querySelector('[data-student-subject-refresh]');
  let loaded = false, loading = false;
  function filter() {
    const query = search.value.trim().toLowerCase();
    rows.forEach(row => { row.hidden = !`${row.dataset.name} ${row.dataset.roll}`.toLowerCase().includes(query); });
  }
  async function load() {
    if (loading) return;
    loading = true; refresh.disabled = true; message.textContent = 'Loading subject assignments…';
    try {
      const rosters = await Promise.all(subjects.map(async subject => {
        const response = await fetch(`/subjects/${encodeURIComponent(subject.dataset.id)}/students`, {
          credentials: 'same-origin', headers: { Accept: 'application/json' },
        });
        const result = await response.json().catch(() => ({}));
        if (!response.ok || result.success === false) throw new Error(result.message || 'Could not load subject assignments.');
        return { name: subject.dataset.name, ids: new Set((result.data?.students || []).filter(student => student.enrolled).map(student => String(student.id))) };
      }));
      rows.forEach(row => {
        const cell = row.querySelector('[data-student-subject-values]'); cell.replaceChildren();
        const assigned = rosters.filter(subject => subject.ids.has(row.dataset.id));
        if (!assigned.length) cell.textContent = 'No optional subjects assigned';
        assigned.forEach(subject => { const chip = document.createElement('span'); chip.className = 'class-teacher-chip'; chip.textContent = subject.name; cell.append(chip); });
      });
      loaded = true;
      message.textContent = subjects.length ? `${rows.length} students · ${subjects.length} optional subjects` : 'This class has no optional subjects yet.';
    } catch (failure) { message.textContent = failure.message; loaded = false; }
    finally { loading = false; refresh.disabled = false; }
  }
  search.addEventListener('input', filter);
  refresh.addEventListener('click', load);
  document.querySelector('[data-class-tab="student-subjects"]')?.addEventListener('click', () => { if (!loaded) load(); });
  document.querySelector('[data-class-elective-save]')?.addEventListener('click', () => { loaded = false; });
  rows.forEach(row => row.querySelector('[data-student-subject-manage]').addEventListener('click', () => {
    document.querySelector('[data-class-tab="optional-subjects"]')?.click();
    const input = document.querySelector('[data-class-elective-search]');
    if (input) { input.value = row.dataset.name; input.dispatchEvent(new Event('input', { bubbles: true })); input.focus(); }
  }));
  if (new URLSearchParams(window.location.search).get('tab') === 'student-subjects') load();
})();
