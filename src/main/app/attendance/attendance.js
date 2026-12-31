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
    slot: 1,
    periods: [],
    timetable: [],
    timetableClassId: '',
    rosterFilter: 'All',
    holidays: new Map(),
    weekOffDays: [],
    calendar: null,
    reportCalendar: null,
    personalCalendar: null,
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
    if (window.showToast) window.showToast(message, type);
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

  function setMessage(element, message) {
    if (!element) return;
    element.replaceChildren();
    const hint = document.createElement('p');
    hint.className = 'text-center-hint';
    hint.textContent = message;
    element.append(hint);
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
    app.querySelectorAll('[data-staff-controls]').forEach((element) => {
      element.hidden = personal || reports;
    });
    app.querySelector('[data-daily-view]').hidden = personal || reports;
    app.querySelector('[data-report-view]').hidden = personal || !reports;
    app.querySelector('[data-personal-view]').hidden = !personal;
    app.querySelector('[data-subject-filter]').hidden = mode !== 'subject';
    if (dateInput) dateInput.value = state.date;
    const workspaceTitle = app.querySelector('[data-workspace-title]');
    const workspaceSubtitle = app.querySelector('[data-workspace-subtitle]');
    if (mode === 'subject') {
      if (workspaceTitle) workspaceTitle.textContent = 'Subject Attendance';
      if (workspaceSubtitle) workspaceSubtitle.textContent = 'Mark subject-wise student attendance for specific subjects.';
    } else if (mode === 'class') {
      if (workspaceTitle) workspaceTitle.textContent = 'Class Attendance';
      if (workspaceSubtitle) workspaceSubtitle.textContent = 'Mark daily general class attendance for all enrolled students.';
    }
  }

  function attendanceStatusByDate() {
    const statusByDate = new Map();
    for (const record of state.monthRows) {
      const key = String(record.attendance_date || '').slice(0, 10);
      if (!key) continue;
      const aggregate = statusByDate.get(key) || { present: 0, absent: 0, slots: new Set() };
      if (record.is_present) aggregate.present += 1;
      else aggregate.absent += 1;
      aggregate.slots.add(Number(record.slot || 1));
      statusByDate.set(key, aggregate);
    }
    return statusByDate;
  }

  function isOffDay(date) {
    const key = localDate(date);
    const weekday = date.toLocaleDateString('en-US', { weekday: 'long' }).toUpperCase();
    return state.holidays.has(key) || state.weekOffDays.includes(weekday);
  }

  function subjectPeriodsOn(date) {
    if (mode !== 'subject' || !state.subjectId) return [];
    const dateKey = localDate(date);
    const weekday = date.toLocaleDateString('en-US', { weekday: 'long' }).toUpperCase();
    const replacedIds = new Set(state.timetable
      .filter((row) => String(row.override_date || '').slice(0, 10) === dateKey && row.override_of_id)
      .map((row) => Number(row.override_of_id)));
    let dayRows = state.timetable.filter((row) => {
      if (row.cancelled || row.is_cancelled || row.active === false || row.is_active === false) return false;
      if (row.specific_date) return String(row.specific_date).slice(0, 10) === dateKey;
      if (String(row.override_date || '').slice(0, 10) === dateKey && row.override_of_id) return true;
      if (replacedIds.has(Number(row.id))) return false;
      return String(row.day_of_week || '').toUpperCase() === weekday;
    });
    const overrideIds = new Set(dayRows.filter((row) => row.override_of_id).map((row) => Number(row.override_of_id)));
    dayRows = dayRows.filter((row) => !overrideIds.has(Number(row.id)));
    dayRows.sort((a, b) => String(a.start_time || '').localeCompare(String(b.start_time || '')));
    let periodNumber = 0;
    let slot = 0;
    return dayRows.flatMap((row) => {
      const type = String(row.type || '').toUpperCase();
      const subjectId = row.subject_id ?? row.Subject?.id;
      const subjectName = String(row.Subject?.name || '').toLowerCase();
      if (type === 'BREAK' || type === 'RECESS' || subjectName.includes('break') || subjectName.includes('recess')) return [];
      periodNumber += 1;
      if (String(subjectId) !== String(state.subjectId)) return [];
      slot += 1;
      const start = String(row.start_time || '').slice(0, 5);
      const end = String(row.end_time || '').slice(0, 5);
      const label = String(row.period_name || '').trim() || `P${periodNumber}`;
      const teacher = [row.User?.first_name, row.User?.last_name].filter(Boolean).join(' ')
        || [row.user?.first_name, row.user?.last_name].filter(Boolean).join(' ')
        || String(row.teacher_name || row.faculty_name || '').trim();
      const time = start ? `${formatLectureTime(start)}${end ? ` – ${formatLectureTime(end)}` : ''}` : '';
      const details = [time, teacher || 'Faculty not assigned'].filter(Boolean).join(' · ');
      return [{ slot, label, title: `${label}${details ? ` · ${details}` : ''}`, teacher, room: row.room_info || '' }];
    });
  }

  function formatLectureTime(value) {
    const match = String(value || '').match(/^(\d{1,2}):(\d{2})/);
    if (!match) return String(value || '').trim();
    const hour = Number(match[1]);
    const minute = match[2];
    if (hour > 23 || Number(minute) > 59) return String(value || '').trim();
    const meridiem = hour >= 12 ? 'PM' : 'AM';
    const displayHour = hour % 12 || 12;
    return `${displayHour}:${minute} ${meridiem}`;
  }

  function selectedDateStatus(statusByDate, date) {
    const key = localDate(date);
    const status = statusByDate.get(key);
    const future = key > localDate(today);
    if (mode === 'subject' && state.timetable.length) {
      const lectures = subjectPeriodsOn(date).length;
      const taken = status?.slots?.size || 0;
      if (lectures === 0) return taken ? 'present' : 'no-class';
      if (taken >= lectures) return 'present';
      if (isOffDay(date)) return taken ? 'pending' : 'off';
      return future && !taken ? 'future' : 'pending';
    }
    // A class date is "taken" once a roll call exists, regardless of how many
    // students were marked absent. This matches the Flutter month calendar.
    if (status) return 'present';
    if (isOffDay(date)) return 'off';
    return future ? 'future' : 'pending';
  }

  function renderCalendar() {
    const container = app.querySelector('[data-attendance-calendar]');
    if (!container) return;
    const monthHeading = app.querySelector('[data-calendar-month]');
    if (monthHeading) monthHeading.textContent = monthLabel(state.month);
    state.calendar?.destroy();
    state.calendar = null;
    const statusByDate = attendanceStatusByDate();
    if (!window.FullCalendar?.Calendar) {
      container.innerHTML = '<p class="text-center-hint">Calendar library could not be loaded.</p>';
      return;
    }
    state.calendar = new FullCalendar.Calendar(container, {
      initialView: 'dayGridMonth', initialDate: state.month, firstDay: 1, fixedWeekCount: false,
      height: 'auto', contentHeight: 'auto', headerToolbar: false, dayMaxEvents: false,
      dayCellClassNames: (arg) => {
        const key = localDate(arg.date);
        const classes = [`is-${selectedDateStatus(statusByDate, arg.date)}`];
        if (key === state.date) classes.push('is-selected');
        if (!state.classId || (mode === 'subject' && !state.subjectId)) classes.push('is-disabled');
        return classes;
      },
      dayCellDidMount: (arg) => {
        const key = localDate(arg.date);
        const status = statusByDate.get(key);
        const cell = arg.el;
        const count = status ? (mode === 'subject' ? `${status.slots.size} roll call${status.slots.size === 1 ? '' : 's'}` : `${status.present}/${status.present + status.absent} marked`) : '';
        cell.title = [state.holidays.get(key), count].filter(Boolean).join(' · ');
        const frame = cell.querySelector('.fc-daygrid-day-frame');
        if (frame) {
          frame.dataset.attendanceCount = count;
          const dayStatus = selectedDateStatus(statusByDate, arg.date);
          if (dayStatus === 'present') {
            cell.style.backgroundColor = 'var(--color-success-soft)';
            frame.style.backgroundColor = 'var(--color-success-soft)';
            frame.style.boxShadow = 'inset 0 0 0 1px var(--color-success-border)';
            frame.style.borderRadius = '8px';
          } else if (dayStatus === 'absent') {
            cell.style.backgroundColor = 'var(--color-danger-soft)';
            frame.style.backgroundColor = 'var(--color-danger-soft)';
            frame.style.boxShadow = 'inset 0 0 0 1px var(--color-danger-border)';
            frame.style.borderRadius = '8px';
          } else if (dayStatus === 'pending') {
            cell.style.backgroundColor = 'var(--color-warning-soft)';
            frame.style.backgroundColor = 'var(--color-warning-soft)';
            frame.style.boxShadow = 'inset 0 0 0 1px var(--color-warning-border)';
            frame.style.borderRadius = '8px';
          }
          if (key === state.date) {
            cell.style.backgroundColor = 'var(--color-blue-600)';
            frame.style.backgroundColor = 'var(--color-blue-600)';
            frame.style.boxShadow = 'inset 0 0 0 1px var(--color-blue-700)';
            frame.style.borderRadius = '9px';
            const number = frame.querySelector('.fc-daygrid-day-number');
            if (number) number.style.color = 'var(--color-white)';
          }
        }
      },
      dateClick: (info) => {
        if (!state.classId || (mode === 'subject' && !state.subjectId)) return;
        state.date = info.dateStr;
        state.slot = 1;
        if (dateInput) dateInput.value = state.date;
        loadDaily();
      },
    });
    state.calendar.render();
    window.EllifoCalendarLayout?.observe(state.calendar, container);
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
    const filtered = state.roster.filter((student) => {
      const record = state.attendance.get(Number(student.id));
      const matchesQuery = fullName(student).toLowerCase().includes(query) || String(student.roll_number || '').toLowerCase().includes(query);
      const matchesStatus = state.rosterFilter === 'All' || (state.rosterFilter === 'Present' ? record?.present !== false : record?.present === false);
      return matchesQuery && matchesStatus;
    });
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
    renderPeriodBar();
    if (!state.classId) return setMessage(rosterBody, 'Select a class above to load its roster.');
    if (mode === 'subject' && !state.subjectId) return setMessage(rosterBody, 'Choose a subject for this class.');
    if (!state.roster.length) return setMessage(rosterBody, 'No active students are enrolled in this class.');
    if (!filtered.length) return setMessage(rosterBody, 'No students match your search.');

    rosterBody.replaceChildren();
    for (const student of filtered) {
      const studentId = Number(student.id);
      const current = state.attendance.get(studentId) || { present: true, reason: '' };
      const name = fullName(student);
      const initials = name.split(/\s+/).filter(Boolean).slice(0, 2).map((part) => part[0]).join('').toUpperCase() || 'S';
      const row = document.createElement('article');
      row.className = `attendance-student-row ${current.present ? 'is-present' : 'is-absent'}`;
      row.innerHTML = `
        <span class="attendance-student-avatar" aria-hidden="true">${escapeHtml(initials)}</span>
        <span class="attendance-student-identity"><b>${escapeHtml(name)}</b><small>Roll No: ${escapeHtml(student.roll_number || 'N/A')}</small></span>
        <div class="attendance-status-group" role="group" aria-label="Attendance for ${escapeHtml(name)}">
          <button type="button" class="attendance-status" data-status="present" data-student-id="${studentId}" aria-pressed="${current.present}">Present</button>
          <button type="button" class="attendance-status" data-status="absent" data-student-id="${studentId}" aria-pressed="${!current.present}">Absent</button>
        </div>`;
      rosterBody.append(row);
    }
  }

  function renderPeriodBar() {
    const bar = app.querySelector('[data-period-bar]');
    const select = app.querySelector('[data-attendance-period]');
    const meta = app.querySelector('[data-period-meta]');
    if (!bar || !select) return;
    bar.hidden = mode !== 'subject' || !state.subjectId;
    if (bar.hidden) return;
    const periods = subjectPeriodsOn(parseDate(state.date) || today);
    const dateRows = state.monthRows.filter((row) => String(row.attendance_date || '').slice(0, 10) === state.date);
    const recordedSlots = [...new Set(dateRows.map((row) => Number(row.slot || 1)))].sort((a, b) => a - b);
    const options = periods.map((period) => ({ value: period.slot, label: period.title, meta: period.room }));
    for (const slot of recordedSlots) {
      if (!options.some((option) => option.value === slot)) options.push({ value: slot, label: `Extra roll call · Slot ${slot}`, meta: 'Not linked to a timetable lecture' });
    }
    if (state.slot > periods.length && !options.some((option) => option.value === state.slot)) {
      options.push({ value: state.slot, label: `Extra roll call · Slot ${state.slot}`, meta: 'Not linked to a timetable lecture' });
    }
    if (!options.length) options.push({ value: 1, label: 'Extra roll call · Slot 1', meta: 'No matching lecture in the timetable' });
    if (!options.some((option) => option.value === state.slot)) state.slot = options[0].value;
    select.replaceChildren(...options.map((option) => new Option(option.label, String(option.value))));
    select.value = String(state.slot);
    const selected = options.find((option) => option.value === state.slot);
    const trigger = select.parentElement?.querySelector('.ellifo-dropdown-trigger');
    if (trigger) trigger.title = selected?.label || '';
    if (meta) meta.textContent = selected?.meta || `${periods.length} scheduled lecture${periods.length === 1 ? '' : 's'} for this subject`;
  }

  async function loadTimetable() {
    if (mode !== 'subject' || !state.classId) { state.timetable = []; state.timetableClassId = ''; return; }
    if (state.timetableClassId === state.classId) return;
    try {
      const entries = await request(`/timetables/standard/${encodeURIComponent(state.classId)}?include_cancelled=true`);
      state.timetable = listFrom(entries);
      state.timetableClassId = state.classId;
    } catch (error) {
      state.timetable = [];
      state.timetableClassId = state.classId;
      showToast(`Timetable periods could not be loaded: ${error.message}`, 'error');
    }
  }

  async function loadCalendarMeta(year = today.getFullYear(), month = today.getMonth() + 1) {
    const academicYear = app.dataset.academicYearId ? `&academic_year_id=${encodeURIComponent(app.dataset.academicYearId)}` : '';
    try {
      const payload = await request(`/academic-planner/holidays/list?year=${year}&month=${month}${academicYear}`);
      const holidays = listFrom(payload);
      for (const key of [...state.holidays.keys()]) {
        const date = parseDate(key);
        if (date?.getFullYear() === year && date.getMonth() + 1 === month) state.holidays.delete(key);
      }
      for (const holiday of holidays) {
        const start = String(holiday.start_date || holiday.startDate || '').slice(0, 10);
        const end = String(holiday.end_date || holiday.endDate || start).slice(0, 10) || start;
        if (!start) continue;
        const startDate = parseDate(start), endDate = parseDate(end);
        for (let cursor = startDate; cursor && endDate && cursor <= endDate; cursor.setDate(cursor.getDate() + 1)) {
          state.holidays.set(localDate(cursor), holiday.title || holiday.name || 'Holiday');
        }
      }
    } catch (_) { /* calendar still works when holiday metadata is unavailable */ }
    try {
      const config = await request('/configs/type/weekday_config');
      const data = config?.config_data || config;
      if (Array.isArray(data?.week_off_days)) state.weekOffDays = data.week_off_days.map((day) => String(day).toUpperCase());
    } catch (_) { /* optional school configuration */ }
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
        loadCalendarMeta(state.month.getFullYear(), state.month.getMonth() + 1).then(renderCalendar);
      }
      await Promise.all([loadRoster(), loadMonthRows(forceMonth), loadTimetable()]);
      if (requestId !== state.dailyRequest) return;
      const rowsForDate = state.monthRows.filter((record) => String(record.attendance_date || '').slice(0, 10) === state.date);
      if (mode === 'subject') {
        const periods = subjectPeriodsOn(parseDate(state.date) || today);
        const takenSlots = [...new Set(rowsForDate.map((record) => Number(record.slot || 1)))].sort((a, b) => a - b);
        const availableSlots = [...periods.map((period) => period.slot), ...takenSlots.filter((slot) => !periods.some((period) => period.slot === slot))];
        if (state.slot > periods.length && !availableSlots.includes(state.slot)) availableSlots.push(state.slot);
        if (!availableSlots.includes(state.slot)) state.slot = availableSlots[0] || 1;
      } else state.slot = 1;
      const rows = mode === 'subject' ? rowsForDate.filter((record) => Number(record.slot || 1) === Number(state.slot)) : rowsForDate;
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
    const payload = await request('/subjects/list');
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
    loadCalendarMeta(state.month.getFullYear(), state.month.getMonth() + 1).then(renderCalendar);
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
      ...(mode === 'subject' ? { subject_id: Number(state.subjectId), slot: Number(state.slot) } : {}),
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
      state.timetableClassId = '';
      state.slot = 1;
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
      state.slot = 1;
      state.attendance.clear();
      loadDaily();
    });
    dateInput?.addEventListener('change', () => {
      state.date = dateInput.value;
      state.slot = 1;
      loadDaily();
    });
    app.querySelector('[data-attendance-period]')?.addEventListener('change', (event) => {
      state.slot = Number(event.target.value) || 1;
      loadDaily();
    });
    app.querySelector('[data-add-extra-period]')?.addEventListener('click', () => {
      const periods = subjectPeriodsOn(parseDate(state.date) || today);
      const existing = state.monthRows.filter((row) => String(row.attendance_date || '').slice(0, 10) === state.date).map((row) => Number(row.slot || 1));
      state.slot = Math.max(0, periods.length, ...existing) + 1;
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
    app.querySelector('[data-roster-filter-group]')?.addEventListener('click', (event) => {
      const filter = event.target.closest('[data-roster-filter]');
      if (!filter) return;
      state.rosterFilter = filter.dataset.rosterFilter;
      app.querySelectorAll('[data-roster-filter]').forEach((button) => button.classList.toggle('active', button === filter));
      renderRoster();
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
    const allCount = app.querySelector('[data-filter-count="All"]');
    const defaulterCount = app.querySelector('[data-filter-count="Defaulters"]');
    const exemplaryCount = app.querySelector('[data-filter-count="Exemplary"]');
    if (allCount) allCount.textContent = students.length;
    if (defaulterCount) defaulterCount.textContent = matrix.defaulter_count ?? 0;
    if (exemplaryCount) exemplaryCount.textContent = matrix.exemplary_count ?? 0;
    renderReportCalendar(matrix);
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

  function renderReportCalendar(matrix) {
    const target = app.querySelector('[data-report-calendar]');
    if (!target || !window.FullCalendar?.Calendar) return;
    state.reportCalendar?.destroy();
    const selected = new Date(matrix.year || state.reportMonth.getFullYear(), (matrix.month || state.reportMonth.getMonth() + 1) - 1, 1);
    const byDate = new Map();
    for (const student of matrix.students || []) {
      for (const [day, value] of Object.entries(student.days || {})) {
        const key = localDate(new Date(selected.getFullYear(), selected.getMonth(), Number(day)));
        const item = byDate.get(key) || { present: 0, absent: 0, holiday: 0 };
        if (value === 'P') item.present += 1;
        else if (value === 'A') item.absent += 1;
        else if (value === 'H') item.holiday += 1;
        byDate.set(key, item);
      }
    }
    state.reportCalendar = new FullCalendar.Calendar(target, {
      initialView: 'dayGridMonth', initialDate: selected, firstDay: 1, fixedWeekCount: false,
      height: 'auto', contentHeight: 'auto', headerToolbar: false,
      dayCellClassNames: (arg) => {
        const key = localDate(arg.date), item = byDate.get(key);
        if (!item || (!item.present && !item.absent)) return ['is-no-class'];
        return [item.present ? 'is-present' : 'is-absent'];
      },
      dayCellDidMount: (arg) => {
        const item = byDate.get(localDate(arg.date));
        const frame = arg.el.querySelector('.fc-daygrid-day-frame');
        if (frame && item) {
          frame.dataset.attendanceCount = item.holiday && !item.present && !item.absent ? 'Holiday' : `${item.present}P · ${item.absent}A`;
          const taken = item.present + item.absent > 0;
          const color = taken ? (item.absent && !item.present ? 'var(--color-danger-soft)' : 'var(--color-success-soft)') : null;
          if (color) {
            arg.el.style.backgroundColor = color;
            frame.style.backgroundColor = color;
            frame.style.boxShadow = `inset 0 0 0 1px ${taken && item.absent && !item.present ? 'var(--color-danger-border)' : 'var(--color-success-border)'}`;
            frame.style.borderRadius = '8px';
          }
        }
        if (item) arg.el.title = `${item.present} present · ${item.absent} absent`;
      },
    });
    state.reportCalendar.render();
    window.EllifoCalendarLayout?.observe(state.reportCalendar, target);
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
    if (!kpis || !calendar) return;
    kpis.innerHTML = `
      <div class="attendance-kpi present"><b>${present}</b><span>Present</span></div>
      <div class="attendance-kpi absent"><b>${absent}</b><span>Absent</span></div>
      <div class="attendance-kpi"><b>${Number(report?.attendance_percentage || 0).toFixed(1)}%</b><span>Attendance</span></div>`;
    const personalMonth = app.querySelector('[data-personal-month]');
    const personalNext = app.querySelector('[data-personal-next]');
    if (personalMonth) personalMonth.textContent = monthLabel(state.personalMonth);
    if (personalNext) personalNext.disabled =
      state.personalMonth.getFullYear() === today.getFullYear() && state.personalMonth.getMonth() === today.getMonth();
    state.personalCalendar?.destroy();
    state.personalCalendar = null;
    if (window.FullCalendar?.Calendar) {
      state.personalCalendar = new FullCalendar.Calendar(calendar, {
        initialView: 'dayGridMonth', initialDate: state.personalMonth, firstDay: 1, fixedWeekCount: false,
        height: 'auto', contentHeight: 'auto', headerToolbar: false,
        dayCellClassNames: (arg) => {
          const key = localDate(arg.date);
          const record = records.overall.get(key);
          const hasSubjectAttendance = (records.subject.get(key) || []).length > 0;
          const classes = [record || hasSubjectAttendance
            ? 'is-recorded'
            : 'is-no-class'];
          if (record) classes.push(record.is_present ? 'is-present' : 'is-absent');
          if (state.personalDate === localDate(arg.date)) classes.push('is-selected');
          return classes;
        },
        dayCellDidMount: (arg) => {
          const key = localDate(arg.date), record = records.overall.get(key);
          const subjectRecords = records.subject.get(key) || [];
          const frame = arg.el.querySelector('.fc-daygrid-day-frame');
          if (frame && (record || subjectRecords.length)) {
            frame.dataset.attendanceCount = record
              ? (record.is_present ? 'Present' : 'Absent')
              : `${subjectRecords.length} subject record${subjectRecords.length === 1 ? '' : 's'}`;
          }
          if (record || subjectRecords.length) {
            arg.el.title = [
              record ? (record.is_present ? 'Present' : 'Absent') : '',
              subjectRecords.length ? `${subjectRecords.length} subject attendance record${subjectRecords.length === 1 ? '' : 's'}` : '',
              record?.reason,
            ].filter(Boolean).join(' · ');
          }
        },
        dateClick: (info) => {
          if (!records.overall.has(info.dateStr) && !records.subject.has(info.dateStr)) return;
          state.personalDate = state.personalDate === info.dateStr ? null : info.dateStr;
          renderPersonal();
        },
      });
      state.personalCalendar.render();
    window.EllifoCalendarLayout?.observe(state.personalCalendar, calendar);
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
    app.querySelector('[data-personal-refresh]')?.addEventListener('click', () => {
      state.personalChildren.length ? loadPersonalStudent(state.personalChildIndex) : initPersonalView();
    });
  }

  async function initializePage() {
    try {
      const profile = await request('/users/me');
      const personalAccount = ['STUDENT', 'PARENT'].includes(String(profile?.role || '').toUpperCase());
      const [schoolClasses, academicYear] = await Promise.all([personalAccount ? Promise.resolve([]) : request('/standards/list'), request('/academic-years/current/me').catch(() => null)]);
      const role = String(profile?.role || '').toUpperCase();
      if (role === 'STUDENT' || role === 'PARENT') mode = 'personal';
      if (academicYear?.id) app.dataset.academicYearId = academicYear.id;
      for (const select of [classSelect, app.querySelector('[data-report-class-select]')]) {
        if (!select) continue;
        for (const schoolClass of listFrom(schoolClasses)) {
          const option = document.createElement('option');
          option.value = schoolClass.id;
          option.textContent = [schoolClass.class_name || schoolClass.className, schoolClass.section, schoolClass.stream]
            .filter(Boolean).join(' - ');
          select.append(option);
        }
      }
      setModeVisibility();
      await loadCalendarMeta(state.month.getFullYear(), state.month.getMonth() + 1).catch(() => {});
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
