(() => {
  const app = document.querySelector('[data-attendance-app]');
  if (!app) return;

  let mode = window.location.pathname === '/attendance/reports' ? 'reports'
    : window.location.pathname === '/attendance/subject' || window.location.pathname === '/subject-attendance' ? 'subject'
      : 'class';
  const classSelect = app.querySelector('[data-attendance-class-select]');
  const subjectSelect = app.querySelector('[data-attendance-subject-select]');
  const dateInput = app.querySelector('[data-attendance-date]');
  const rosterBody = app.querySelector('[data-student-roster-rows]');
  const searchInput = app.querySelector('[data-student-search]');
  const today = new Date();
  const state = {
    classId: '',
    subjectId: '',
    date: localDate(today),
    month: new Date(today.getFullYear(), today.getMonth(), 1),
    roster: [],
    attendance: new Map(),
    sort: 'rollNo',
    monthRows: [],
    monthKey: '',
    rosterKey: '',
    dailyRequest: 0,
    reportMonth: new Date(today.getFullYear(), today.getMonth(), 1),
    report: null,
    reportRequest: 0,
    reportFilter: 'All',
    reportQuery: '',
    personalMonth: new Date(today.getFullYear(), today.getMonth(), 1),
    personalReport: null,
    personalSubjects: [],
    personalSubjectNames: new Map(),
    personalChildren: [],
    personalChildIndex: 0,
    personalDate: null,
    personalRequest: 0,
  };

  function localDate(date) {
    return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;
  }

  function parseDate(value) {
    if (!value) return null;
    const [year, month, day] = String(value).slice(0, 10).split('-').map(Number);
    return year && month && day ? new Date(year, month - 1, day) : null;
  }

  function escapeHtml(value) {
    return String(value ?? '').replace(/[&<>"']/g, (character) => ({
      '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
    })[character]);
  }

  function showToast(message, type = 'success') {
    let container = document.querySelector('[data-toast-container]');
    if (!container) {
      container = document.createElement('div');
      container.dataset.toastContainer = 'true';
      container.className = 'attendance-toasts';
      document.body.append(container);
    }
    const toast = document.createElement('div');
    toast.className = `page-alert ${type}`;
    toast.textContent = message;
    container.append(toast);
    window.setTimeout(() => toast.remove(), 4500);
  }

  async function request(path, options = {}) {
    const response = await fetch(path, {
      credentials: 'same-origin',
      headers: { Accept: 'application/json', ...(options.body ? { 'Content-Type': 'application/json' } : {}), ...options.headers },
      ...options,
    });
    const payload = await response.json().catch(() => null);
    if (!response.ok || !payload || payload.success === false) {
      throw new Error(payload?.message || `Request failed (${response.status}).`);
    }
    return Object.prototype.hasOwnProperty.call(payload, 'data') ? payload.data : payload;
  }

  function listFrom(data) {
    if (Array.isArray(data)) return data;
    if (!data || typeof data !== 'object') return [];
    for (const key of ['students', 'subjects', 'reports', 'records', 'items', 'content', 'results']) {
      if (Array.isArray(data[key])) return data[key];
    }
    return [];
  }

  function setMessage(element, message, colspan = 3) {
    if (!element) return;
    element.replaceChildren();
    const row = document.createElement('tr');
    const cell = document.createElement('td');
    cell.colSpan = colspan;
    cell.className = 'text-center-hint';
    cell.textContent = message;
    row.append(cell);
    element.append(row);
  }

  function fullName(student) {
    return [student.first_name, student.middle_name, student.last_name]
      .filter(Boolean).join(' ').trim() || student.name || 'Student';
  }

  function monthLabel(date) {
    return date.toLocaleDateString(undefined, { month: 'long', year: 'numeric' });
  }

  function dayLabel(value, options = { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' }) {
    const date = parseDate(value);
    return date ? date.toLocaleDateString(undefined, options) : '';
  }

  function setModeVisibility() {
    const personal = mode === 'personal';
    const reports = mode === 'reports';
    app.querySelectorAll('[data-staff-navigation], [data-staff-controls]').forEach((element) => {
      element.hidden = personal || reports;
    });
    app.querySelector('[data-daily-view]').hidden = personal || reports;
    app.querySelector('[data-report-view]').hidden = personal || !reports;
    app.querySelector('[data-personal-view]').hidden = !personal;
    app.querySelector('[data-subject-filter]').hidden = mode !== 'subject';
    app.querySelectorAll('[data-attendance-tab]').forEach((tab) => {
      tab.classList.toggle('active', tab.dataset.attendanceTab === mode);
    });
    if (dateInput) dateInput.value = state.date;
    if (mode === 'subject') {
      app.querySelector('[data-workspace-title]').textContent = 'Subject Attendance';
      app.querySelector('[data-workspace-subtitle]').textContent = 'Mark subject-wise student attendance for specific subjects.';
    } else if (mode === 'class') {
      app.querySelector('[data-workspace-title]').textContent = 'Class Attendance';
      app.querySelector('[data-workspace-subtitle]').textContent = 'Mark daily general class attendance for all enrolled students.';
    }
  }

  function renderCalendar() {
    const container = app.querySelector('[data-attendance-calendar]');
    if (!container) return;
    app.querySelector('[data-calendar-month]').textContent = monthLabel(state.month);
    container.replaceChildren();
    const first = new Date(state.month.getFullYear(), state.month.getMonth(), 1);
    const offset = (first.getDay() + 6) % 7;
    const days = new Date(state.month.getFullYear(), state.month.getMonth() + 1, 0).getDate();
    const statusByDate = new Map();
    for (const record of state.monthRows) {
      const key = String(record.attendance_date || '').slice(0, 10);
      if (!key) continue;
      const aggregate = statusByDate.get(key) || { present: 0, absent: 0 };
      if (record.is_present) aggregate.present += 1;
      else aggregate.absent += 1;
      statusByDate.set(key, aggregate);
    }
    for (let index = 0; index < offset; index += 1) {
      const empty = document.createElement('span');
      empty.setAttribute('aria-hidden', 'true');
      container.append(empty);
    }
    for (let day = 1; day <= days; day += 1) {
      const key = localDate(new Date(state.month.getFullYear(), state.month.getMonth(), day));
      const status = statusByDate.get(key);
      const button = document.createElement('button');
      button.type = 'button';
      button.className = 'attendance-day';
      button.textContent = String(day);
      button.dataset.date = key;
      button.setAttribute('aria-label', `${dayLabel(key, { month: 'long', day: 'numeric' })}${status ? status.absent ? ', attendance marked' : ', attendance marked' : ''}`);
      if (status) button.classList.add(status.absent > 0 && status.present === 0 ? 'is-absent' : 'is-present');
      if (key === state.date) {
        button.classList.add('is-selected');
        button.setAttribute('aria-current', 'date');
      }
      if (!state.classId || (mode === 'subject' && !state.subjectId)) button.disabled = true;
      container.append(button);
    }
  }

  function updateDailyKpis() {
    const target = app.querySelector('[data-attendance-kpis]');
    if (!target) return;
    const rows = state.roster.filter((student) => !searchInput?.value || fullName(student).toLowerCase().includes(searchInput.value.toLowerCase()) || String(student.roll_number || '').toLowerCase().includes(searchInput.value.toLowerCase()));
    const present = rows.filter((student) => state.attendance.get(Number(student.id))?.present).length;
    const absent = rows.length - present;
    target.innerHTML = `
      <div class="attendance-kpi"><b>${state.roster.length}</b><span>Total Students</span></div>
      <div class="attendance-kpi present"><b>${present}</b><span>Present</span></div>
      <div class="attendance-kpi absent"><b>${absent}</b><span>Absent</span></div>`;
  }

  function renderRoster() {
    if (!rosterBody) return;
    const query = searchInput?.value.trim().toLowerCase() || '';
    const filtered = state.roster.filter((student) => fullName(student).toLowerCase().includes(query) || String(student.roll_number || '').toLowerCase().includes(query));
    filtered.sort((left, right) => {
      if (state.sort === 'firstName') return String(left.first_name || '').localeCompare(String(right.first_name || ''), undefined, { sensitivity: 'base' });
      if (state.sort === 'lastName') return String(left.last_name || '').localeCompare(String(right.last_name || ''), undefined, { sensitivity: 'base' });
      const leftRoll = Number(left.roll_number);
      const rightRoll = Number(right.roll_number);
      if (Number.isFinite(leftRoll) && Number.isFinite(rightRoll)) return leftRoll - rightRoll;
      return String(left.roll_number || '').localeCompare(String(right.roll_number || ''), undefined, { numeric: true, sensitivity: 'base' });
    });
    updateDailyKpis();
    const dateHeading = app.querySelector('[data-roster-date]');
    const summary = app.querySelector('[data-roster-summary]');
    if (dateHeading) dateHeading.textContent = dayLabel(state.date);
    if (summary) summary.textContent = `${filtered.length} of ${state.roster.length} students · ${state.classId ? (mode === 'subject' ? 'subject attendance' : 'class attendance') : 'select a class'}`;
    if (!state.classId) return setMessage(rosterBody, 'Select a class above to load its roster.');
    if (mode === 'subject' && !state.subjectId) return setMessage(rosterBody, 'Choose a subject for this class.');
    if (!state.roster.length) return setMessage(rosterBody, 'No active students are enrolled in this class.');
    if (!filtered.length) return setMessage(rosterBody, 'No students match your search.');

    rosterBody.replaceChildren();
    for (const student of filtered) {
      const studentId = Number(student.id);
      const current = state.attendance.get(studentId) || { present: true, reason: '' };
      const row = document.createElement('tr');
      row.innerHTML = `
        <td><b>${escapeHtml(student.roll_number || '—')}</b></td>
        <td><b>${escapeHtml(fullName(student))}</b></td>
        <td><div class="attendance-status-group" role="group" aria-label="Attendance for ${escapeHtml(fullName(student))}">
          <button type="button" class="attendance-status" data-status="present" data-student-id="${studentId}" aria-pressed="${current.present}">Present</button>
          <button type="button" class="attendance-status" data-status="absent" data-student-id="${studentId}" aria-pressed="${!current.present}">Absent</button>
        </div></td>`;
      rosterBody.append(row);
    }
  }

  function attendancePath() {
    return mode === 'subject'
      ? '/subject-attendance/getAttendanceByClassSubjectAndDate'
      : '/attendance/getAttendanceByClassIdandDate';
  }

  async function loadMonthRows(force = false) {
    if (!state.classId || (mode === 'subject' && !state.subjectId)) {
      state.monthRows = [];
      state.monthKey = '';
      renderCalendar();
      return;
    }
    const monthKey = `${state.classId}:${state.subjectId}:${state.month.getFullYear()}:${state.month.getMonth() + 1}`;
    if (!force && state.monthKey === monthKey) return;
    const start = localDate(state.month);
    const end = localDate(new Date(state.month.getFullYear(), state.month.getMonth() + 1, 0));
    const data = await request(attendancePath(), {
      method: 'POST',
      body: JSON.stringify({
        standard_id: Number(state.classId),
        ...(mode === 'subject' ? { subject_id: Number(state.subjectId) } : {}),
        startDate: start,
        endDate: end,
      }),
    });
    state.monthRows = listFrom(data);
    state.monthKey = monthKey;
    renderCalendar();
  }

  async function loadRoster() {
    const rosterKey = state.classId;
    if (!rosterKey) {
      state.roster = [];
      state.rosterKey = '';
      state.attendance.clear();
      renderRoster();
      return;
    }
    if (state.rosterKey === rosterKey) return;
    setMessage(rosterBody, 'Loading students…');
    const data = await request('/students/organization/all');
    state.roster = listFrom(data).filter((student) =>
      String(student.standard_id) === String(rosterKey) &&
      student.active !== false && student.is_active !== false &&
      String(student.status || 'ACTIVE').toUpperCase() === 'ACTIVE');
    state.rosterKey = rosterKey;
  }

  async function loadDaily(forceMonth = false) {
    const requestId = ++state.dailyRequest;
    state.classId = classSelect?.value || '';
    state.subjectId = mode === 'subject' ? subjectSelect?.value || '' : '';
    state.date = dateInput?.value || state.date;
    if (!state.classId || (mode === 'subject' && !state.subjectId)) {
      state.roster = [];
      state.attendance.clear();
      renderCalendar();
      renderRoster();
      return;
    }
    try {
      setMessage(rosterBody, 'Loading attendance…');
      const selectedMonth = new Date(`${state.date}T00:00:00`);
      if (selectedMonth.getMonth() !== state.month.getMonth() || selectedMonth.getFullYear() !== state.month.getFullYear()) {
        state.month = new Date(selectedMonth.getFullYear(), selectedMonth.getMonth(), 1);
        state.monthKey = '';
      }
      await Promise.all([loadRoster(), loadMonthRows(forceMonth)]);
      if (requestId !== state.dailyRequest) return;
      const rows = state.monthRows.filter((record) => String(record.attendance_date || '').slice(0, 10) === state.date);
      const byStudent = new Map(rows.map((record) => [Number(record.student_id), record]));
      state.attendance = new Map(state.roster.map((student) => {
        const record = byStudent.get(Number(student.id));
        return [Number(student.id), {
          present: record ? Boolean(record.is_present) : true,
          reason: record?.reason || '',
        }];
      }));
      renderCalendar();
      renderRoster();
    } catch (error) {
      if (requestId !== state.dailyRequest) return;
      setMessage(rosterBody, error.message || 'Could not load attendance.');
      showToast(error.message || 'Could not load attendance.', 'error');
    }
  }

  async function loadSubjects() {
    if (!subjectSelect) return;
    subjectSelect.replaceChildren(new Option('Select subject', ''));
    if (!state.classId) return;
    const payload = await request('/subjects');
    const subjects = listFrom(payload).filter((subject) =>
      String(subject.standard_id) === String(state.classId) && subject.active !== false && subject.is_active !== false);
    for (const subject of subjects) subjectSelect.add(new Option(subject.name, subject.id));
    if (subjects.length) {
      subjectSelect.value = String(subjects[0].id);
      state.subjectId = subjectSelect.value;
    } else {
      state.subjectId = '';
      state.roster = [];
      state.rosterKey = '';
      state.attendance.clear();
      renderRoster();
      renderCalendar();
      showToast('No subjects are assigned to this class.', 'error');
    }
  }

  function changeDailyMonth(delta) {
    state.month = new Date(state.month.getFullYear(), state.month.getMonth() + delta, 1);
    state.monthKey = '';
    const targetDay = Math.min(parseDate(state.date).getDate(), new Date(state.month.getFullYear(), state.month.getMonth() + 1, 0).getDate());
    state.date = localDate(new Date(state.month.getFullYear(), state.month.getMonth(), targetDay));
    if (dateInput) dateInput.value = state.date;
    loadDaily();
  }

  function saveData() {
    if (!state.classId || !state.date) {
      showToast('Please select a class and date first.', 'error');
      return null;
    }
    if (mode === 'subject' && !state.subjectId) {
      showToast('Please select a subject first.', 'error');
      return null;
    }
    if (!state.roster.length) {
      showToast('There are no students to mark.', 'error');
      return null;
    }
    return {
      standard_id: Number(state.classId),
      ...(mode === 'subject' ? { subject_id: Number(state.subjectId) } : {}),
      attendanceDate: state.date,
      attendanceRecords: state.roster.map((student) => ({
        student_id: Number(student.id),
        is_present: state.attendance.get(Number(student.id))?.present ?? true,
        reason: state.attendance.get(Number(student.id))?.reason || '',
      })),
    };
  }

  async function saveAttendance() {
    const body = saveData();
    if (!body) return;
    const button = app.querySelector('[data-save-attendance]');
    button.disabled = true;
    button.textContent = 'Saving…';
    try {
      await request(mode === 'subject' ? '/subject-attendance/bulk-mark' : '/attendance/bulk-mark', {
        method: 'POST',
        body: JSON.stringify(body),
      });
      showToast(`${mode === 'subject' ? 'Subject' : 'Class'} attendance saved successfully.`);
      state.monthKey = '';
      await loadDaily(true);
    } catch (error) {
      showToast(error.message || 'Could not save attendance.', 'error');
    } finally {
      button.disabled = false;
      button.textContent = 'Save Attendance';
    }
  }

  function initDailyView() {
    const todayString = localDate(today);
    if (dateInput) dateInput.value = todayString;
    if (!classSelect) return;
    const firstOption = classSelect.querySelector('option[value]:not([value=""])');
    if (firstOption && !classSelect.value) classSelect.value = firstOption.value;
    state.classId = classSelect.value;
    if (mode === 'subject') {
      loadSubjects().then(loadDaily).catch((error) => {
        showToast(error.message || 'Could not load subjects.', 'error');
      });
    } else {
      loadDaily();
    }
    classSelect.addEventListener('change', async () => {
      state.classId = classSelect.value;
      state.rosterKey = '';
      state.monthKey = '';
      state.attendance.clear();
      if (mode === 'subject') {
        try {
          await loadSubjects();
          await loadDaily();
        } catch (error) {
          showToast(error.message || 'Could not load subjects.', 'error');
        }
      } else {
        loadDaily();
      }
    });
    subjectSelect?.addEventListener('change', () => {
      state.subjectId = subjectSelect.value;
      state.monthKey = '';
      state.rosterKey = '';
      state.attendance.clear();
      loadDaily();
    });
    dateInput?.addEventListener('change', () => {
      state.date = dateInput.value;
      loadDaily();
    });
    searchInput?.addEventListener('input', renderRoster);
    app.querySelector('[data-student-sort]')?.addEventListener('change', (event) => {
      state.sort = event.target.value;
      renderRoster();
    });
    rosterBody?.addEventListener('click', (event) => {
      const button = event.target.closest('[data-student-id][data-status]');
      if (!button) return;
      const studentId = Number(button.dataset.studentId);
      const current = state.attendance.get(studentId) || { present: true, reason: '' };
      state.attendance.set(studentId, { ...current, present: button.dataset.status === 'present' });
      renderRoster();
    });
    app.querySelector('[data-mark-all-present]')?.addEventListener('click', () => setAllStatus(true));
    app.querySelector('[data-mark-all-absent]')?.addEventListener('click', () => setAllStatus(false));
    app.querySelector('[data-save-attendance]')?.addEventListener('click', saveAttendance);
    app.querySelector('[data-calendar-previous]')?.addEventListener('click', () => changeDailyMonth(-1));
    app.querySelector('[data-calendar-next]')?.addEventListener('click', () => changeDailyMonth(1));
    app.querySelector('[data-attendance-calendar]')?.addEventListener('click', (event) => {
      const button = event.target.closest('[data-date]');
      if (!button) return;
      state.date = button.dataset.date;
      if (dateInput) dateInput.value = state.date;
      loadDaily();
    });
  }

  function setAllStatus(present) {
    for (const student of state.roster) {
      const current = state.attendance.get(Number(student.id)) || { reason: '' };
      state.attendance.set(Number(student.id), { ...current, present });
    }
    renderRoster();
  }

  function initReports() {
    const classReportSelect = app.querySelector('[data-report-class-select]');
    const firstOption = classReportSelect?.querySelector('option[value]:not([value=""])');
    if (firstOption && !classReportSelect.value) classReportSelect.value = firstOption.value;
    const updateReportClass = () => {
      state.classId = classReportSelect?.value || '';
      state.report = null;
      loadMonthlyReport();
    };
    classReportSelect?.addEventListener('change', updateReportClass);
    app.querySelector('[data-report-previous]')?.addEventListener('click', () => shiftReportMonth(-1));
    app.querySelector('[data-report-next]')?.addEventListener('click', () => shiftReportMonth(1));
    app.querySelector('[data-report-filter]')?.parentElement?.addEventListener('click', (event) => {
      const filter = event.target.closest('[data-report-filter]');
      if (!filter) return;
      state.reportFilter = filter.dataset.reportFilter;
      app.querySelectorAll('[data-report-filter]').forEach((button) => button.classList.toggle('active', button === filter));
      renderMonthlyReport();
    });
    app.querySelector('[data-report-search]')?.addEventListener('input', (event) => {
      state.reportQuery = event.target.value.trim().toLowerCase();
      renderMonthlyReport();
    });
    app.querySelector('[data-export-report]')?.addEventListener('click', exportMonthlyReport);
    state.classId = classReportSelect?.value || '';
    loadMonthlyReport();
  }

  function shiftReportMonth(delta) {
    state.reportMonth = new Date(state.reportMonth.getFullYear(), state.reportMonth.getMonth() + delta, 1);
    loadMonthlyReport();
  }

  async function loadMonthlyReport() {
    const requestId = ++state.reportRequest;
    const monthText = app.querySelector('[data-report-month]');
    if (monthText) monthText.textContent = monthLabel(state.reportMonth);
    if (!state.classId) {
      state.report = null;
      app.querySelector('[data-report-matrix]').innerHTML = '<p class="text-center-hint">Select a class to view the monthly attendance summary.</p>';
      app.querySelector('[data-report-kpis]').replaceChildren();
      return;
    }
    const target = app.querySelector('[data-report-matrix]');
    target.innerHTML = '<p class="text-center-hint">Loading monthly attendance…</p>';
    const params = new URLSearchParams({
      standard_id: state.classId,
      month: String(state.reportMonth.getMonth() + 1),
      year: String(state.reportMonth.getFullYear()),
    });
    try {
      const report = await request(`/attendance/monthly-matrix?${params}`);
      if (requestId !== state.reportRequest) return;
      state.report = report;
      renderMonthlyReport();
    } catch (error) {
      if (requestId !== state.reportRequest) return;
      state.report = null;
      target.innerHTML = `<p class="text-center-hint">${escapeHtml(error.message || 'Could not load monthly attendance.')}</p>`;
      showToast(error.message || 'Could not load monthly attendance.', 'error');
    }
  }

  function renderMonthlyReport() {
    const matrix = state.report;
    const target = app.querySelector('[data-report-matrix]');
    const kpis = app.querySelector('[data-report-kpis]');
    if (!matrix || !target || !kpis) return;
    const students = matrix.students || [];
    const visible = students.filter((student) => {
      if (state.reportFilter === 'Defaulters' && !student.is_defaulter) return false;
      if (state.reportFilter === 'Exemplary' && !student.is_exemplary) return false;
      const query = state.reportQuery;
      return !query || String(student.name || '').toLowerCase().includes(query) || String(student.roll_number || '').toLowerCase().includes(query);
    });
    kpis.innerHTML = `
      <div class="attendance-kpi"><b>${matrix.working_days ?? 0}/${matrix.calendar_working_days ?? 0}</b><span>Working Days</span></div>
      <div class="attendance-kpi"><b>${matrix.class_average == null ? '—' : `${Number(matrix.class_average).toFixed(1)}%`}</b><span>Class Average</span></div>
      <div class="attendance-kpi"><b>${matrix.total_present_days ?? 0} / ${matrix.total_absent_days ?? 0}</b><span>Present / Absent student-days</span></div>
      <div class="attendance-kpi absent"><b>${matrix.defaulter_count ?? 0}</b><span>Defaulters (&lt;75%)</span></div>`;
    app.querySelector('[data-filter-count="All"]').textContent = students.length;
    app.querySelector('[data-filter-count="Defaulters"]').textContent = matrix.defaulter_count ?? 0;
    app.querySelector('[data-filter-count="Exemplary"]').textContent = matrix.exemplary_count ?? 0;
    if (!students.length) {
      target.innerHTML = '<p class="text-center-hint">No students are enrolled in this class.</p>';
      return;
    }
    if (!visible.length) {
      target.innerHTML = '<p class="text-center-hint">No students match the selected filter.</p>';
      return;
    }
    const daysInMonth = matrix.days_in_month || new Date(matrix.year, matrix.month, 0).getDate();
    const dayHeadings = Array.from({ length: daysInMonth }, (_, index) => `<th scope="col">${index + 1}</th>`).join('');
    const rows = visible.map((student) => {
      const days = Array.from({ length: daysInMonth }, (_, index) => {
        const status = student.days?.[index + 1];
        const className = status === 'P' ? 'matrix-present' : status === 'A' ? 'matrix-absent' : status === 'H' ? 'matrix-holiday' : '';
        return `<td class="${className}">${status === 'P' ? 'P' : status === 'A' ? 'A' : status === 'H' ? '·' : '—'}</td>`;
      }).join('');
      const percentage = student.percentage == null ? '—' : `${Number(student.percentage).toFixed(0)}%`;
      const standing = student.is_exemplary ? 'Exemplary' : student.is_defaulter ? 'Defaulter' : 'In range';
      return `<tr><td class="matrix-student">${escapeHtml(student.name)}<small>${escapeHtml(student.roll_number ? `#${student.roll_number}` : '')}</small></td>${days}<td class="matrix-present">${student.present_count ?? 0}</td><td class="matrix-absent">${student.absent_count ?? 0}</td><td>${percentage}</td><td>${standing}</td></tr>`;
    }).join('');
    target.innerHTML = `<table class="attendance-matrix"><thead><tr><th scope="col">Student</th>${dayHeadings}<th scope="col">Present</th><th scope="col">Absent</th><th scope="col">Rate</th><th scope="col">Status</th></tr></thead><tbody>${rows}</tbody></table>`;
  }

  async function exportMonthlyReport() {
    if (!state.classId) {
      showToast('Select a class before exporting.', 'error');
      return;
    }
    try {
      const data = await request('/reports/list');
      const reports = listFrom(data);
      const report = reports.find((item) => String(item.name || '').toLowerCase().includes('monthly attendance') && item.key);
      if (!report) throw new Error('Monthly Attendance Summary report is not available.');
      const params = new URLSearchParams({
        standard_id: state.classId,
        month: String(state.reportMonth.getMonth() + 1),
        year: String(state.reportMonth.getFullYear()),
      });
      if (app.dataset.academicYearId) params.set('academic_year_id', app.dataset.academicYearId);
      window.location.assign(`/reports/download/${encodeURIComponent(report.key)}?${params}`);
    } catch (error) {
      showToast(error.message || 'Could not export monthly attendance.', 'error');
    }
  }

  async function initPersonalView() {
    const details = app.querySelector('[data-personal-details]');
    details.innerHTML = '<p class="text-center-hint">Loading attendance…</p>';
    try {
      const dashboard = await request('/dashboard');
      const children = dashboard.children || [];
      const role = String(dashboard.role || '').toUpperCase();
      if (role === 'PARENT') {
        state.personalChildren = children;
        state.personalSubjectNames = subjectNames(children[0]?.subjects || []);
        renderChildSelector();
        if (!children.length) {
          details.innerHTML = '<p class="text-center-hint">No students are linked to this account.</p>';
          return;
        }
        await loadPersonalStudent(0);
      } else if (dashboard.student?.id) {
        state.personalChildren = [];
        state.personalSubjectNames = subjectNames(dashboard.subjects || []);
        await loadPersonalStudent(dashboard.student.id);
      } else {
        throw new Error('Student profile not found.');
      }
    } catch (error) {
      details.innerHTML = `<p class="text-center-hint">${escapeHtml(error.message || 'Could not load attendance.')}</p>`;
      showToast(error.message || 'Could not load attendance.', 'error');
    }
  }

  function personalStudentAt(index) {
    const child = state.personalChildren[index];
    return child?.student || child;
  }

  function subjectNames(rows) {
    return new Map(listFrom(rows).map((subject) => [String(subject.id), subject.name || `Subject ${subject.id}`]));
  }

  function renderChildSelector() {
    const selector = app.querySelector('[data-child-selector]');
    selector.replaceChildren();
    selector.hidden = state.personalChildren.length < 2;
    state.personalChildren.forEach((child, index) => {
      const student = child.student || child;
      const button = document.createElement('button');
      button.type = 'button';
      button.className = index === state.personalChildIndex ? 'active' : '';
      button.textContent = student.name || [student.first_name, student.last_name].filter(Boolean).join(' ') || `Student ${index + 1}`;
      button.addEventListener('click', () => loadPersonalStudent(index));
      selector.append(button);
    });
  }

  async function loadPersonalStudent(studentOrIndex) {
    const requestId = ++state.personalRequest;
    const byIndex = typeof studentOrIndex === 'number' && state.personalChildren.length > 0;
    const studentId = byIndex ? personalStudentAt(studentOrIndex)?.id : studentOrIndex;
    if (!studentId) throw new Error('Student profile not found.');
    if (byIndex) state.personalChildIndex = studentOrIndex;
    if (byIndex) state.personalSubjectNames = subjectNames(state.personalChildren[studentOrIndex]?.subjects || []);
    state.personalDate = null;
    app.querySelector('[data-personal-details]').innerHTML = '<p class="text-center-hint">Loading attendance details…</p>';
    try {
      const [report, subjects] = await Promise.all([
        request(`/attendance/report/student/${studentId}`),
        request(`/subject-attendance/student/${studentId}`).catch(() => []),
      ]);
      if (requestId !== state.personalRequest) return;
      state.personalReport = report;
      state.personalSubjects = listFrom(subjects);
      renderChildSelector();
      renderPersonal();
    } catch (error) {
      if (requestId !== state.personalRequest) return;
      app.querySelector('[data-personal-details]').innerHTML = `<p class="text-center-hint">${escapeHtml(error.message || 'Could not load attendance details.')}</p>`;
      showToast(error.message || 'Could not load attendance details.', 'error');
    }
  }

  function personalRecordsByDate() {
    const overall = new Map();
    const subject = new Map();
    for (const record of state.personalReport?.records || []) {
      const key = String(record.attendance_date || '').slice(0, 10);
      if (key) overall.set(key, record);
    }
    for (const record of state.personalSubjects) {
      const key = String(record.attendance_date || '').slice(0, 10);
      if (!key) continue;
      const records = subject.get(key) || [];
      records.push(record);
      subject.set(key, records);
    }
    return { overall, subject };
  }

  function renderPersonal() {
    const report = state.personalReport;
    const kpis = app.querySelector('[data-personal-kpis]');
    const calendar = app.querySelector('[data-personal-calendar]');
    const records = personalRecordsByDate();
    const present = report?.present_days ?? 0;
    const absent = report?.absent_days ?? 0;
    kpis.innerHTML = `
      <div class="attendance-kpi present"><b>${present}</b><span>Present</span></div>
      <div class="attendance-kpi absent"><b>${absent}</b><span>Absent</span></div>
      <div class="attendance-kpi"><b>${Number(report?.attendance_percentage || 0).toFixed(1)}%</b><span>Attendance</span></div>`;
    app.querySelector('[data-personal-month]').textContent = monthLabel(state.personalMonth);
    app.querySelector('[data-personal-next]').disabled =
      state.personalMonth.getFullYear() === today.getFullYear() && state.personalMonth.getMonth() === today.getMonth();
    calendar.replaceChildren();
    const first = new Date(state.personalMonth.getFullYear(), state.personalMonth.getMonth(), 1);
    const offset = (first.getDay() + 6) % 7;
    const dayCount = new Date(state.personalMonth.getFullYear(), state.personalMonth.getMonth() + 1, 0).getDate();
    for (let index = 0; index < offset; index += 1) calendar.append(document.createElement('span'));
    for (let day = 1; day <= dayCount; day += 1) {
      const key = localDate(new Date(state.personalMonth.getFullYear(), state.personalMonth.getMonth(), day));
      const record = records.overall.get(key);
      const hasSubject = records.subject.has(key);
      const button = document.createElement('button');
      button.type = 'button';
      button.className = 'attendance-day';
      button.textContent = String(day);
      button.disabled = !record && !hasSubject;
      button.dataset.personalDate = key;
      if (record) button.classList.add(record.is_present ? 'is-present' : 'is-absent');
      if (state.personalDate === key) button.classList.add('is-selected');
      calendar.append(button);
    }
    renderPersonalDetails(records);
  }

  function renderPersonalDetails(records = personalRecordsByDate()) {
    const details = app.querySelector('[data-personal-details]');
    if (!state.personalDate) {
      details.innerHTML = '<p class="text-center-hint">Select a marked day to view attendance details.</p>';
      return;
    }
    const overall = records.overall.get(state.personalDate);
    const subjects = records.subject.get(state.personalDate) || [];
    let content = `<h2>${escapeHtml(dayLabel(state.personalDate))}</h2>`;
    if (overall) content += detailRow('Overall', overall, overall.is_present);
    if (subjects.length) {
      content += '<h3 class="attendance-detail-heading">Subject-wise attendance</h3>';
      content += subjects.map((record) => detailRow(record.subject_name || state.personalSubjectNames.get(String(record.subject_id)) || `Subject ${record.subject_id || ''}`, record, record.is_present)).join('');
    }
    details.innerHTML = content;
  }

  function detailRow(label, record, present) {
    const markedAt = record.created_at ? new Date(record.created_at).toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' }) : '';
    const metadata = [
      record.reason ? escapeHtml(record.reason) : '',
      record.marked_by_name ? `By ${escapeHtml(record.marked_by_name)}` : '',
      markedAt,
    ].filter(Boolean).join(' · ');
    return `<div class="attendance-detail-row ${present ? '' : 'absent'}"><span class="attendance-detail-icon" aria-hidden="true">${present ? '✓' : '×'}</span><div><h4>${escapeHtml(label)}</h4><p>${present ? 'Present' : 'Absent'}</p>${metadata ? `<p>${metadata}</p>` : ''}</div></div>`;
  }

  function initPersonalControls() {
    app.querySelector('[data-personal-previous]')?.addEventListener('click', () => {
      state.personalDate = null;
      state.personalMonth = new Date(state.personalMonth.getFullYear(), state.personalMonth.getMonth() - 1, 1);
      renderPersonal();
    });
    app.querySelector('[data-personal-next]')?.addEventListener('click', () => {
      if (state.personalMonth.getFullYear() === today.getFullYear() && state.personalMonth.getMonth() === today.getMonth()) return;
      state.personalDate = null;
      state.personalMonth = new Date(state.personalMonth.getFullYear(), state.personalMonth.getMonth() + 1, 1);
      renderPersonal();
    });
    app.querySelector('[data-personal-calendar]')?.addEventListener('click', (event) => {
      const button = event.target.closest('[data-personal-date]');
      if (!button) return;
      state.personalDate = state.personalDate === button.dataset.personalDate ? null : button.dataset.personalDate;
      renderPersonal();
    });
    app.querySelector('[data-personal-refresh]')?.addEventListener('click', () => {
      state.personalChildren.length ? loadPersonalStudent(state.personalChildIndex) : initPersonalView();
    });
  }

  async function initializePage() {
    try {
      const [profile, schoolClasses, academicYear] = await Promise.all([
        request('/users/me'), request('/standards'), request('/academic-years/current/me').catch(() => null),
      ]);
      const role = String(profile?.role || '').toUpperCase();
      if (role === 'STUDENT' || role === 'PARENT') mode = 'personal';
      if (academicYear?.id) app.dataset.academicYearId = academicYear.id;
      for (const select of [classSelect, app.querySelector('[data-report-class-select]')]) {
        if (!select) continue;
        for (const schoolClass of listFrom(schoolClasses)) {
          const option = document.createElement('option');
          option.value = schoolClass.id;
          option.textContent = [schoolClass.class_name || schoolClass.className, schoolClass.section]
            .filter(Boolean).join(' - ');
          select.append(option);
        }
      }
      setModeVisibility();
      if (mode === 'personal') {
        initPersonalControls();
        initPersonalView();
      } else if (mode === 'reports') {
        initReports();
      } else {
        initDailyView();
      }
    } catch (error) {
      showToast(error.message || 'Could not load attendance page data.', 'error');
      setMessage(rosterBody, 'Could not load attendance data. Refresh the page to try again.');
    }
  }

  initializePage();
})();
