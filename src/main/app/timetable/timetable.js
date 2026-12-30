 (async () => {
  const root = document.querySelector('[data-timetable-root]');
  if (!root) return;
  const readApi = async (path) => {
    const response = await fetch(path, {
      credentials: 'same-origin',
      headers: { Accept: 'application/json' },
      signal: AbortSignal.timeout(10000),
    });
    const payload = await response.json().catch(() => null);
    if (!response.ok || !payload || payload.success === false) throw new Error(payload?.message || `Could not load ${path}.`);
    return Object.prototype.hasOwnProperty.call(payload, 'data') ? payload.data : payload;
  };
  const setupResults = await Promise.allSettled([
    readApi('/users/me'),
    readApi('/standards/list'),
    readApi('/users/list'),
    readApi('/academic-years/current/me'),
  ]);
  const [profileResult, classesResult, teachersResult, yearResult] = setupResults;
  const profile = profileResult.status === 'fulfilled' ? profileResult.value || {} : {};
  let classes = classesResult.status === 'fulfilled' ? classesResult.value : [];
  let teachers = teachersResult.status === 'fulfilled' ? teachersResult.value : [];
  const yearId = yearResult.status === 'fulfilled' ? yearResult.value?.id || '' : '';
  const setupErrors = setupResults.slice(0, 3)
    .map((result, index) => result.status === 'rejected'
      ? `${['profile', 'classes', 'teachers'][index]}: ${result.reason?.name === 'TimeoutError' ? 'request timed out' : result.reason?.message || 'request failed'}`
      : '')
    .filter(Boolean);
  if (setupErrors.length) {
    const loading = document.querySelector('[data-calendar-loading]');
    if (loading) {
      loading.classList.add('calendar-loading-error');
      loading.replaceChildren(document.createTextNode(`Timetable setup could not load (${setupErrors.join('; ')}). `));
      const retry = document.createElement('button');
      retry.type = 'button';
      retry.className = 'btn btn-outline-secondary secondary-button';
      retry.textContent = 'Retry';
      retry.addEventListener('click', () => window.location.reload());
      loading.append(retry);
    }
  }
  const lectureMode = window.location.pathname === '/lecture-timetable';
  const permissions = Array.isArray(profile?.permissions) ? profile.permissions : [];
  const hasPermission = (name) => String(profile.role || '').toUpperCase() === 'ADMIN'
    || permissions.some((item) => {
      const grant = String(typeof item === 'string' ? item : item?.permission || item?.name || item?.key || '').toUpperCase();
      return grant === name || ['_CLASS_SCOPE', '_SUBJECT_SCOPE', '_OWN_SCOPE'].some((suffix) => grant === `${name}${suffix}`);
    });
  const canAdd = hasPermission('ADD_TIMETABLE');
  const canEdit = hasPermission('EDIT_TIMETABLE');
  const canDelete = hasPermission('DELETE_TIMETABLE');
  classes = (Array.isArray(classes) ? classes : []).map((item) => ({ id: String(item.id), label: [item.class_name || item.className, item.section].filter(Boolean).join(' - ') }));
  teachers = (Array.isArray(teachers) ? teachers : [])
    .filter((item) => Boolean(item.active ?? item.is_active)
      && String(item.role || item.userType || item.user_type || '').toUpperCase() === 'TEACHER')
    .map((item) => ({
      id: String(item.id),
      label: `${item.first_name || item.firstName || ''} ${item.last_name || item.lastName || ''}`.trim(),
    }));
  const addOptions = (select, placeholder, values) => {
    if (!select) return;
    select.replaceChildren(new Option(placeholder, ''));
    values.forEach((item) => select.add(new Option(item.label, item.id)));
  };
  const populateChecks = (target, name, values) => {
    if (!target) return;
    target.replaceChildren();
    values.forEach((item) => {
      const label = document.createElement('label'); label.className = 'filter-option';
      const input = document.createElement('input'); input.type = 'checkbox'; input.name = name; input.value = item.id;
      const text = document.createElement('span'); text.textContent = item.label;
      label.append(input, text); target.append(label);
    });
    if (!values.length) { const empty = document.createElement('p'); empty.className = 'filter-no-options'; empty.textContent = 'No options are available.'; target.append(empty); }
  };
  populateChecks(document.querySelector('[data-class-options]'), 'standardIds', classes);
  populateChecks(document.querySelector('[data-teacher-options]'), 'teacherIds', teachers);
  addOptions(document.querySelector('[data-palette-class]'), 'Choose a class', classes);
  addOptions(document.querySelector('[data-form-class]'), 'Select class', classes);
  document.querySelectorAll('[data-timetable-tab]').forEach((tab) => {
    const active = tab.dataset.timetableTab === (lectureMode ? 'lecture' : 'class');
    tab.classList.toggle('active', active);
    if (active) tab.setAttribute('aria-current', 'page'); else tab.removeAttribute('aria-current');
  });
  document.querySelectorAll('[data-open-palette], [data-new-entry], [data-empty-add]').forEach((button) => { button.hidden = !canAdd; });
  document.querySelector('[data-schedule-eyebrow]').textContent = lectureMode ? 'DATED SCHEDULE' : 'WEEKLY SCHEDULE';
  document.querySelector('[data-schedule-title]').textContent = lectureMode ? 'Schedule lectures' : 'Build class timetable';
  const pageTitle = document.querySelector('.page-heading h1'); if (pageTitle) pageTitle.textContent = lectureMode ? 'Lecture Timetable' : 'Class Timetable';
  const days = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];
  const dayNames = ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sunday'];
  const startMinute = 6 * 60;
  const endMinute = 22 * 60;
  let mode = 'week';
  let lastCalendarView = 'week';
  let selectedDate = parseDate(root.dataset.initialDate) || new Date();
  let entries = [];
  let assignments = [];
  let subjects = [];
  let assignmentLoadPromise = null;
  let selectedClassIds = classes.length ? [classes[0].id] : [];
  let selectedTeacherIds = [];
  let filterMode = 'class';
  let searchQuery = '';
  let periodMinutes = 60;
  let selectedSlot = null;
  let activeEntry = null;
  let activeOccurrenceDate = null;
  let weekOffDays = ['SUNDAY'];
  let loading = false;
  let bulkMode = false;
  let selectedBulkIds = new Set();
  let copiedDay = null;
  let fetchSequence = 0;
  if (selectedClassIds.length) {
    const firstClass = document.querySelector(`[data-class-filter] input[value="${CSS.escape(selectedClassIds[0])}"]`);
    if (firstClass) firstClass.checked = true;
  }

  const content = document.querySelector('[data-calendar-content]');
  const loadingState = document.querySelector('[data-calendar-loading]');
  const emptyState = document.querySelector('[data-calendar-empty]');
  const title = document.querySelector('[data-calendar-title]');
  const entryDialog = document.querySelector('[data-entry-dialog]');
  const entryForm = document.querySelector('[data-entry-form]');
  const detailDialog = document.querySelector('[data-details-dialog]');
  const schedulePanel = document.querySelector('[data-schedule-panel]');
  let fullCalendar = null;
  let externalDraggable = null;
  const toast = (message, type = 'success') => {
    let box = document.querySelector('[data-timetable-toast]');
    if (!box) { box = document.createElement('div'); box.dataset.timetableToast = ''; box.className = 'timetable-toast-stack'; document.body.append(box); }
    const item = document.createElement('div'); item.className = `timetable-toast ${type}`; item.textContent = message; box.append(item);
    window.setTimeout(() => { item.classList.add('leaving'); window.setTimeout(() => item.remove(), 220); }, 3600);
  };
  if (setupErrors.length) toast(`Timetable setup could not load: ${setupErrors.join('; ')}`, 'error');
  const pad = (number) => String(number).padStart(2, '0');
  const iso = (date) => `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
  function parseDate(value) {
    if (!value) return null;
    const parts = value.split('-').map(Number);
    return parts.length === 3 && parts.every(Number.isFinite) ? new Date(parts[0], parts[1] - 1, parts[2]) : null;
  }
  const addDays = (date, amount) => { const next = new Date(date); next.setDate(next.getDate() + amount); return next; };
  const mondayOf = (date) => { const value = new Date(date.getFullYear(), date.getMonth(), date.getDate()); value.setDate(value.getDate() - ((value.getDay() + 6) % 7)); return value; };
  const timeLabel = (value) => {
    const [hour, minute] = String(value || '00:00').split(':').map(Number);
    const suffix = hour >= 12 ? 'PM' : 'AM';
    return `${hour % 12 || 12}:${pad(minute || 0)} ${suffix}`;
  };
  const shortDate = (date, options = { month: 'short', day: 'numeric' }) => new Intl.DateTimeFormat(undefined, options).format(date);
  const fullDate = (date) => new Intl.DateTimeFormat(undefined, { weekday: 'long', month: 'long', day: 'numeric', year: 'numeric' }).format(date);
  const tooltipText = (entry, date) => {
    const subject = entry.Subject?.name || entry.period_name || entry.type || 'Period';
    const className = entry.Standard ? `${entry.Standard.class_name || ''}${entry.Standard.section ? ` ${entry.Standard.section}` : ''}`.trim() : 'Class not set';
    const teacher = entry.User ? `${entry.User.first_name || ''} ${entry.User.last_name || ''}`.trim() : 'No teacher assigned';
    const schedule = entry.specific_date ? fullDate(date) : `Every ${dayNames[(date.getDay() + 6) % 7]}`;
    return [subject, className, schedule, `${timeLabel(entry.start_time)} – ${timeLabel(entry.end_time)}`, teacher, entry.room_info ? `Room: ${entry.room_info}` : '', entry.type ? `Type: ${entry.type}` : '', entry.is_cancelled ? 'Cancelled' : ''].filter(Boolean).join(' · ');
  };
  const minutes = (time) => { const [h, m] = String(time || '00:00').split(':').map(Number); return h * 60 + m; };
  const currentFilters = () => ({
    classes: selectedClassIds,
    teachers: selectedTeacherIds
  });

  function rangeForView() {
    if (mode === 'day') return [new Date(selectedDate.getFullYear(), selectedDate.getMonth(), selectedDate.getDate()), new Date(selectedDate.getFullYear(), selectedDate.getMonth(), selectedDate.getDate())];
    if (mode === 'month') {
      const first = new Date(selectedDate.getFullYear(), selectedDate.getMonth(), 1);
      const start = mondayOf(first);
      return [start, addDays(start, 41)];
    }
    const start = mondayOf(selectedDate);
    return [start, addDays(start, 6)];
  }

  function rangeTitle() {
    if (mode === 'month') return new Intl.DateTimeFormat(undefined, { month: 'long', year: 'numeric' }).format(selectedDate);
    if (mode === 'day') return fullDate(selectedDate);
    const [first, last] = rangeForView();
    if (first.getMonth() === last.getMonth()) return `${shortDate(first)} – ${new Intl.DateTimeFormat(undefined, { day: 'numeric', year: 'numeric' }).format(last)}`;
    return `${shortDate(first)} – ${shortDate(last, { month: 'short', day: 'numeric', year: 'numeric' })}`;
  }

  function checkedIds(selector) {
    return [...document.querySelectorAll(`${selector} input[type="checkbox"]:checked`)].map((input) => input.value);
  }

  function updateFilterLabels() {
    const classLabel = document.querySelector('[data-class-filter-label]');
    const teacherLabel = document.querySelector('[data-teacher-filter-label]');
    if (classLabel) classLabel.textContent = selectedClassIds.length === 0 ? 'Choose classes' : selectedClassIds.length === 1 ? classes.find((item) => item.id === selectedClassIds[0])?.label || '1 class' : `${selectedClassIds.length} classes selected`;
    if (teacherLabel) teacherLabel.textContent = selectedTeacherIds.length === 0 ? 'Choose teachers' : selectedTeacherIds.length === 1 ? teachers.find((item) => item.id === selectedTeacherIds[0])?.label || '1 teacher' : `${selectedTeacherIds.length} teachers selected`;
  }

  async function fetchEntries() {
    const sequence = ++fetchSequence;
    if (!selectedClassIds.length && !selectedTeacherIds.length) {
      entries = [];
      loading = false;
      render();
      return;
    }
    loading = true;
    render();
    const [from, to] = rangeForView();
    const params = new URLSearchParams({ academic_year_id: yearId, from: iso(from), to: iso(to), include_cancelled: String(lectureMode) });
    if (!lectureMode) params.set('kind', 'weekly');
    let path;
    if (selectedClassIds.length) {
      path = `/timetables/standard/${selectedClassIds.join(',')}`;
      if (selectedTeacherIds.length) params.set('teacher_ids', selectedTeacherIds.join(','));
    } else {
      path = `/timetables/teacher/${selectedTeacherIds.join(',')}`;
    }
    try {
      const response = await fetch(`${path}?${params}`, {
        credentials: 'same-origin',
        headers: { Accept: 'application/json' },
        signal: AbortSignal.timeout(10000),
      });
      const payload = await response.json().catch(() => ({}));
      if (!response.ok || payload.success === false) throw new Error(payload.message || 'Could not load the timetable.');
      if (sequence === fetchSequence) entries = Array.isArray(payload.data) ? payload.data : [];
    } catch (error) {
      if (sequence === fetchSequence) { entries = []; toast(error.message || 'Could not load the timetable.', 'error'); }
    } finally {
      if (sequence === fetchSequence) { loading = false; render(); }
    }
  }

  function visibleDates() {
    const [from] = rangeForView();
    if (mode === 'day') return [from];
    if (mode === 'month') return Array.from({ length: 42 }, (_, index) => addDays(from, index));
    return Array.from({ length: mode === 'week' ? 7 : 1 }, (_, index) => addDays(from, index));
  }

  function occurrences() {
    const dates = visibleDates();
    const replaced = new Set(entries.filter((entry) => entry.override_of_id != null && entry.override_date).map((entry) => `${entry.override_of_id}|${entry.override_date}`));
    const result = [];
    for (const date of dates) {
      for (const entry of entries) {
        if (entry.specific_date) {
          if (entry.specific_date === iso(date)) result.push({ entry, date });
          continue;
        }
        const index = days.indexOf(String(entry.day_of_week || '').toUpperCase());
        if (index < 0 || index !== ((date.getDay() + 6) % 7)) continue;
        if (replaced.has(`${entry.id}|${iso(date)}`)) continue;
        result.push({ entry, date });
      }
    }
    return result.filter(({ entry }) => {
      if (!searchQuery) return true;
      const text = [entry.Subject?.name, entry.User?.first_name, entry.User?.last_name, entry.Standard?.class_name, entry.Standard?.section, entry.room_info, entry.period_name, entry.type].join(' ').toLowerCase();
      return text.includes(searchQuery);
    });
  }

  function displayName(entry) {
    const subject = entry.Subject?.name || entry.period_name || entry.type || 'Period';
    if (filterMode === 'teacher' && entry.Standard) return `${entry.Standard.class_name || ''}${entry.Standard.section ? ` ${entry.Standard.section}` : ''} · ${subject}`;
    return subject;
  }

  const subjectColorPalette = ['event-blue', 'event-teal', 'event-violet', 'event-amber', 'event-rose', 'event-cyan', 'event-green', 'event-orange', 'event-pink', 'event-indigo'];
  const subjectColors = new Map();
  function subjectColorKey(entry) {
    const subject = subjects.find(item => String(item.id) === String(entry.subject_id));
    return String(entry.Subject?.name || subject?.name || entry.period_name || entry.type || 'period').trim().replace(/\s+/g, ' ').toLocaleLowerCase();
  }
  function assignSubjectColor(key) {
    if (subjectColors.has(key)) return subjectColors.get(key);
    let hash = 0; for (const char of key) hash = (hash * 31 + char.charCodeAt(0)) | 0;
    const used = new Set(subjectColors.values());
    const start = Math.abs(hash) % subjectColorPalette.length;
    let color = subjectColorPalette[start];
    for (let offset = 0; offset < subjectColorPalette.length; offset++) {
      const candidate = subjectColorPalette[(start + offset) % subjectColorPalette.length];
      if (!used.has(candidate)) { color = candidate; break; }
    }
    subjectColors.set(key, color);
    return color;
  }
  function eventColor(entry) {
    if (entry.type === 'BREAK') return 'event-break';
    if (entry.subject_id || entry.Subject?.name) return assignSubjectColor(subjectColorKey(entry));
    if (entry.type === 'ACTIVITY') return 'event-activity';
    if (entry.type === 'LAB') return 'event-lab';
    return assignSubjectColor(subjectColorKey(entry));
  }

  function isReadonlyWeekly(entry) { return lectureMode && !entry.specific_date; }
  function eventMarkup(occurrence, compact = false) {
    const { entry, date } = occurrence;
    const start = timeLabel(entry.start_time);
    const end = timeLabel(entry.end_time);
    const teacher = entry.User ? `${entry.User.first_name || ''} ${entry.User.last_name || ''}`.trim() : '';
    const clazz = entry.Standard ? `${entry.Standard.class_name || ''}${entry.Standard.section ? ` · ${entry.Standard.section}` : ''}` : '';
    const meta = lectureMode ? clazz : teacher;
    const classes = ['calendar-event', eventColor(entry), entry.is_cancelled ? 'cancelled' : '', isReadonlyWeekly(entry) ? 'readonly' : ''].filter(Boolean).join(' ');
    const button = document.createElement('button');
    button.type = 'button';
    button.className = classes;
    button.dataset.entryId = entry.id;
    button.dataset.occurrenceDate = iso(date);
    button.draggable = canEdit && !(isReadonlyWeekly(entry) && !lectureMode);
    button.title = tooltipText(entry, date);
    button.setAttribute('aria-label', button.title);
    const time = document.createElement('span'); time.className = 'calendar-event-time'; time.textContent = `${start} – ${end}`;
    const name = document.createElement('strong'); name.className = 'calendar-event-name'; name.textContent = displayName(entry);
    button.append(time, name);
    if (!compact && meta) { const sub = document.createElement('span'); sub.className = 'calendar-event-meta'; sub.textContent = meta; button.append(sub); }
    if (!compact && entry.room_info) { const room = document.createElement('span'); room.className = 'calendar-event-room'; room.textContent = entry.room_info; button.append(room); }
    if (entry.is_cancelled) { const badge = document.createElement('span'); badge.className = 'cancelled-badge'; badge.textContent = 'Cancelled'; button.append(badge); }
    if (canEdit) {
      const resize = document.createElement('span'); resize.className = 'event-resize-handle'; resize.setAttribute('aria-label', 'Resize timetable period');
      resize.addEventListener('pointerdown', (event) => {
        event.preventDefault(); event.stopPropagation(); resize.setPointerCapture(event.pointerId);
        const originY = event.clientY; const originalEnd = minutes(entry.end_time);
        const originalHeight = button.getBoundingClientRect().height;
        let latestY = originY;
        button.draggable = false;
        button.classList.add('is-resizing');
        resize.onpointermove = (move) => {
          if (move.pointerId !== event.pointerId) return;
          latestY = move.clientY;
          const delta = Math.round((latestY - originY) / 44) * 44;
          const minHeight = Math.max(22, (15 / 30) * 44);
          const maxHeight = Math.max(minHeight, ((endMinute - minutes(entry.start_time)) / 30) * 44 - 4);
          button.style.height = `${Math.max(minHeight, Math.min(maxHeight, originalHeight + delta))}px`;
        };
        resize.onpointerup = async (up) => {
          up.preventDefault(); up.stopPropagation();
          resize.onpointerup = null; resize.onpointermove = null; resize.onpointercancel = null;
          button.classList.remove('is-resizing'); button.draggable = canEdit && !(isReadonlyWeekly(entry) && !lectureMode);
          const durationDelta = Math.round((latestY - originY) / 44) * 30;
          const nextEnd = Math.max(minutes(entry.start_time) + 15, Math.min(endMinute, originalEnd + durationDelta));
          if (nextEnd === originalEnd) { button.style.height = `${originalHeight}px`; return; }
          const body = { ...entryBodyFrom(entry), id: entry.id, end_time: `${pad(Math.floor(nextEnd / 60))}:${pad(nextEnd % 60)}` };
          if (lectureMode && !entry.specific_date) { delete body.id; body.override_of_id = entry.id; body.override_date = iso(date); body.specific_date = iso(date); body.day_of_week = days[(date.getDay() + 6) % 7]; }
          else if (entry.specific_date) body.specific_date = iso(date);
          else body.day_of_week = days[(date.getDay() + 6) % 7];
          if (!await saveEntry(body, false)) button.style.height = `${originalHeight}px`;
        };
        resize.onpointercancel = () => {
          resize.onpointerup = null; resize.onpointermove = null; resize.onpointercancel = null;
          button.classList.remove('is-resizing'); button.draggable = canEdit && !(isReadonlyWeekly(entry) && !lectureMode); button.style.height = `${originalHeight}px`;
        };
      });
      resize.addEventListener('click', (event) => { event.preventDefault(); event.stopPropagation(); });
      button.append(resize);
    }
    button.addEventListener('click', (event) => { event.stopPropagation(); openDetails(entry, date); });
    button.addEventListener('dragstart', (event) => {
      const payload = JSON.stringify({ source: 'entry', id: entry.id, date: iso(date) });
      event.dataTransfer?.setData('application/x-timetable-entry', payload);
      event.dataTransfer?.setData('text/plain', payload);
      if (event.dataTransfer) event.dataTransfer.effectAllowed = 'move';
    });
    button.addEventListener('dragend', () => document.querySelectorAll('.calendar-drop-target').forEach((node) => node.classList.remove('calendar-drop-target')));
    return button;
  }

  function dateTime(date, time) {
    const [hour, minute] = String(time || '00:00').split(':').map(Number);
    return new Date(date.getFullYear(), date.getMonth(), date.getDate(), hour || 0, minute || 0);
  }

  function dateTimeValue(date) {
    return `${pad(date.getHours())}:${pad(date.getMinutes())}`;
  }

  function calendarEvents() {
    return occurrences().map(({ entry, date }) => ({
      id: `${entry.id}-${iso(date)}`,
      title: displayName(entry),
      start: dateTime(date, entry.start_time),
      end: dateTime(date, entry.end_time),
      classNames: ['calendar-event', eventColor(entry), entry.is_cancelled ? 'cancelled' : '', isReadonlyWeekly(entry) ? 'readonly' : ''].filter(Boolean),
      editable: mode !== 'month' && canEdit && !(lectureMode && !entry.specific_date),
      startEditable: mode !== 'month' && canEdit && !(lectureMode && !entry.specific_date),
      durationEditable: mode !== 'month' && canEdit && !(lectureMode && !entry.specific_date),
      extendedProps: { entry, occurrenceDate: iso(date), teacher: entry.User ? `${entry.User.first_name || ''} ${entry.User.last_name || ''}`.trim() : '', className: entry.Standard ? `${entry.Standard.class_name || ''}${entry.Standard.section ? ` · ${entry.Standard.section}` : ''}` : '' },
    }));
  }

  function renderFullCalendar() {
    if (!window.FullCalendar?.Calendar) {
      if (mode === 'month') renderMonth(); else renderWeek();
      return;
    }
    if (!fullCalendar) {
      content.replaceChildren();
      fullCalendar = new FullCalendar.Calendar(content, {
        initialView: mode === 'day' ? 'timeGridDay' : mode === 'month' ? 'dayGridMonth' : 'timeGridWeek',
        initialDate: selectedDate,
        headerToolbar: false,
        firstDay: 1,
        nowIndicator: true,
        allDaySlot: false,
        slotMinTime: '06:00:00',
        slotMaxTime: '22:00:00',
        slotDuration: '00:30:00',
        snapDuration: '00:30:00',
        slotLabelInterval: '01:00:00',
        height: 'auto',
        expandRows: false,
        stickyHeaderDates: true,
        dayMaxEvents: 3,
        eventTimeFormat: { hour: 'numeric', minute: '2-digit', hour12: true },
        slotLabelFormat: { hour: 'numeric', minute: '2-digit', hour12: true },
        eventDisplay: 'block',
        selectable: canAdd,
        droppable: canAdd,
        selectMirror: true,
        editable: canEdit,
        eventStartEditable: canEdit,
        eventDurationEditable: canEdit,
        eventResizableFromStart: false,
        dayHeaderFormat: { weekday: 'short', day: 'numeric' },
        views: { dayGridMonth: { fixedWeekCount: true, showNonCurrentDates: true }, listWeek: { buttonText: 'List' } },
        events: [],
      eventDidMount(info) {
        const entry = info.event.extendedProps.entry;
        const date = parseDate(info.event.extendedProps.occurrenceDate);
        if (!entry || !date) return;
        info.el.title = tooltipText(entry, date);
        info.el.setAttribute('aria-label', info.el.title);
      },
        select(info) {
          const date = new Date(info.start.getFullYear(), info.start.getMonth(), info.start.getDate());
          if (iso(date) !== iso(info.end)) {
            fullCalendar.unselect();
            toast('Select a time range on one day.', 'error');
            return;
          }
          const start = info.start.getHours() * 60 + info.start.getMinutes();
          const endDate = info.end;
          const end = endDate.getHours() * 60 + endDate.getMinutes();
          fullCalendar.unselect();
          if (mode === 'month') return;
          slotClick(date, start, end || Math.min(start + periodMinutes, endMinute))();
        },
        dateClick(info) {
          if (mode === 'month') {
            selectedDate = new Date(info.date.getFullYear(), info.date.getMonth(), info.date.getDate());
            setView('day');
            fetchEntries();
          }
        },
        eventClick(info) {
          info.jsEvent.preventDefault();
          openDetails(info.event.extendedProps.entry, parseDate(info.event.extendedProps.occurrenceDate));
        },
        eventContent(info) {
          const entry = info.event.extendedProps.entry;
          const box = document.createElement('div'); box.className = 'fc-event-content';
          const time = document.createElement('span'); time.className = 'calendar-event-time'; time.textContent = `${timeLabel(entry.start_time)} – ${timeLabel(entry.end_time)}`;
          const name = document.createElement('strong'); name.className = 'calendar-event-name'; name.textContent = displayName(entry);
          box.append(time, name);
          const metaText = lectureMode ? info.event.extendedProps.className : info.event.extendedProps.teacher;
          if (metaText && info.view.type !== 'dayGridMonth') { const meta = document.createElement('span'); meta.className = 'calendar-event-meta'; meta.textContent = metaText; box.append(meta); }
          if (entry.room_info && info.view.type !== 'dayGridMonth') { const room = document.createElement('span'); room.className = 'calendar-event-room'; room.textContent = entry.room_info; box.append(room); }
          if (entry.is_cancelled) { const badge = document.createElement('span'); badge.className = 'cancelled-badge'; badge.textContent = 'Cancelled'; box.append(badge); }
          return { domNodes: [box] };
        },
        eventDrop: (info) => persistCalendarMove(info),
        eventResize: (info) => persistCalendarMove(info),
        eventReceive(info) {
          const item = info.event.extendedProps.paletteItem || {};
          const startDate = info.event.start;
          const start = startDate.getHours() * 60 + startDate.getMinutes();
          info.event.remove();
          openEntryForm(null, { date: new Date(startDate.getFullYear(), startDate.getMonth(), startDate.getDate()), start, end: Math.min(start + periodMinutes, endMinute), standardId: item.standardId || document.querySelector('[data-palette-class]')?.value || selectedClassIds[0], subjectId: item.subjectId, teacherId: item.teacherId, type: item.type || 'LECTURE', periodName: item.periodName });
        },
        datesSet(info) {
          const current = info.view.currentStart;
          selectedDate = mode === 'month' ? new Date(current.getFullYear(), current.getMonth(), 1) : new Date(current.getFullYear(), current.getMonth(), current.getDate());
          title.textContent = rangeTitle();
        },
      });
      fullCalendar.render();
      if (window.FullCalendar.Draggable && schedulePanel && !externalDraggable) {
        externalDraggable = new FullCalendar.Draggable(schedulePanel, {
          itemSelector: '.palette-item',
          eventData(element) {
            const hours = Math.floor(periodMinutes / 60);
            const remainder = periodMinutes % 60;
            return { title: element.querySelector('span')?.textContent || 'Period', duration: `${pad(hours)}:${pad(remainder)}:00`, extendedProps: { paletteItem: { standardId: element.dataset.paletteClass, subjectId: element.dataset.paletteSubject, teacherId: element.dataset.paletteTeacher, type: element.dataset.paletteType || 'LECTURE', periodName: element.dataset.paletteName || '' } } };
          },
        });
      }
    }
    const wantedView = mode === 'day' ? 'timeGridDay' : mode === 'month' ? 'dayGridMonth' : 'timeGridWeek';
    if (fullCalendar.view.type !== wantedView) fullCalendar.changeView(wantedView, selectedDate);
    else if (iso(fullCalendar.getDate()) !== iso(selectedDate)) fullCalendar.gotoDate(selectedDate);
    fullCalendar.removeAllEvents();
    fullCalendar.addEventSource(calendarEvents());
    if (weekOffDays.length) {
      content.querySelectorAll('.fc-daygrid-day, .fc-timegrid-col').forEach((cell) => {
        const date = parseDate(cell.dataset.date);
        if (date) cell.classList.toggle('week-off', weekOffDays.includes(days[(date.getDay() + 6) % 7]));
      });
    }
  }

  async function persistCalendarMove(info) {
    const event = info.event;
    const entry = event.extendedProps.entry;
    const date = new Date(event.start.getFullYear(), event.start.getMonth(), event.start.getDate());
    const end = event.end || new Date(event.start.getTime() + periodMinutes * 60000);
    const body = { ...entryBodyFrom(entry), id: entry.id, start_time: dateTimeValue(event.start), end_time: dateTimeValue(end) };
    if (lectureMode && !entry.specific_date) {
      delete body.id;
      body.override_of_id = entry.id;
      body.override_date = iso(date);
      body.specific_date = iso(date);
      body.day_of_week = days[(date.getDay() + 6) % 7];
    } else if (entry.specific_date) body.specific_date = iso(date);
    else body.day_of_week = days[(date.getDay() + 6) % 7];
    if (!await saveEntry(body, false)) info.revert();
  }

  function slotClick(date, start, end) {
    return () => {
      if (schedulePanel && !schedulePanel.hidden) {
        selectedSlot = { date, start, end };
        const banner = document.querySelector('[data-selected-slot]');
        banner.hidden = false;
        document.querySelector('[data-selected-slot-label]').textContent = `${lectureMode ? shortDate(date, { weekday: 'short', month: 'short', day: 'numeric' }) : `Every ${dayNames[(date.getDay() + 6) % 7]}`} · ${timeLabel(`${pad(Math.floor(start / 60))}:${pad(start % 60)}`)} – ${timeLabel(`${pad(Math.floor(end / 60))}:${pad(end % 60)}`)}`;
        return;
      }
      openEntryForm(null, { date, start, end });
    };
  }

  function dayEntries(date) {
    const dateKey = iso(date);
    const weekday = days[(date.getDay() + 6) % 7];
    return entries.filter((entry) => entry.is_active !== false && !entry.is_cancelled && (
      entry.specific_date ? entry.specific_date === dateKey : String(entry.day_of_week || '').toUpperCase() === weekday
    ));
  }

  function selectCalendarDay(date) {
    selectedDate = new Date(date.getFullYear(), date.getMonth(), date.getDate());
    render();
  }

  function copySelectedDay() {
    const source = dayEntries(selectedDate);
    if (!source.length) { toast('There are no timetable entries on this day to copy.', 'error'); return; }
    copiedDay = { date: iso(selectedDate), entries: source.map((entry) => ({ ...entry })) };
    const pasteButton = document.querySelector('[data-paste-day]');
    if (pasteButton) pasteButton.disabled = false;
    toast(`Copied ${source.length} timetable ${source.length === 1 ? 'entry' : 'entries'}. Select a day and press Ctrl+V.`);
  }

  async function pasteCopiedDay() {
    if (!copiedDay?.entries?.length) { toast('Copy a timetable day first with Ctrl+C.', 'error'); return; }
    const targetDate = new Date(selectedDate.getFullYear(), selectedDate.getMonth(), selectedDate.getDate());
    const targetKey = iso(targetDate);
    if (targetKey === copiedDay.date) { toast('Choose a different day before pasting.', 'error'); return; }
    const weekday = days[(targetDate.getDay() + 6) % 7];
    const payloadEntries = copiedDay.entries.map((entry) => {
      const body = entryBodyFrom(entry);
      delete body.override_of_id;
      delete body.override_date;
      delete body.is_cancelled;
      if (lectureMode) {
        body.specific_date = targetKey;
        body.day_of_week = weekday;
      } else {
        body.specific_date = null;
        body.day_of_week = weekday;
      }
      return body;
    });
    const saveButton = document.querySelector('[data-paste-day]');
    const saveLabel = saveButton?.querySelector('span');
    if (saveButton) { saveButton.disabled = true; if (saveLabel) saveLabel.textContent = 'Pasting…'; }
    try {
      const groups = new Map();
      payloadEntries.forEach((body) => {
        const key = String(body.standard_id);
        if (!groups.has(key)) groups.set(key, []);
        groups.get(key).push(body);
      });
      for (const [standardId, group] of groups) {
        const response = await fetch('/timetables/bulk-upsert', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
          credentials: 'same-origin',
          body: JSON.stringify({ standard_id: Number(standardId), academic_year_id: Number(yearId), continue_on_error: false, entries: group }),
        });
        const payload = await response.json().catch(() => ({}));
        if (!response.ok || payload.success === false) throw new Error(payload.message || 'Could not paste the timetable day.');
      }
      toast(`Added ${payloadEntries.length} timetable ${payloadEntries.length === 1 ? 'entry' : 'entries'} to ${fullDate(targetDate)}.`);
      await fetchEntries();
    } catch (error) {
      toast(error.message || 'Could not paste the timetable day.', 'error');
    } finally {
      if (saveButton) { saveButton.disabled = false; if (saveLabel) saveLabel.textContent = 'Paste day'; }
    }
  }

  function renderWeek() {
    const dates = visibleDates();
    const all = occurrences();
    const grid = document.createElement('div'); grid.className = `week-calendar ${mode === 'day' ? 'day-calendar' : ''}`;
    const header = document.createElement('div'); header.className = 'week-header';
    const corner = document.createElement('div'); corner.className = 'week-corner'; header.append(corner);
    for (const date of dates) {
      const day = document.createElement('div'); day.className = `week-day-heading ${iso(date) === iso(new Date()) ? 'is-today' : ''}`;
      day.innerHTML = `<span>${new Intl.DateTimeFormat(undefined, { weekday: 'short' }).format(date)}</span><b>${date.getDate()}</b>${weekOffDays.includes(days[(date.getDay() + 6) % 7]) ? '<small>Week off</small>' : ''}`;
      day.tabIndex = 0; day.setAttribute('role', 'button'); day.setAttribute('aria-label', `Select ${fullDate(date)} for copy or paste`);
      day.classList.toggle('is-selected-day', iso(date) === iso(selectedDate));
      day.addEventListener('click', () => selectCalendarDay(date));
      day.addEventListener('keydown', (event) => { if (event.key === 'Enter' || event.key === ' ') { event.preventDefault(); selectCalendarDay(date); } });
      header.append(day);
    }
    grid.append(header);
    const body = document.createElement('div'); body.className = 'week-body';
    const timeAxis = document.createElement('div'); timeAxis.className = 'week-time-axis';
    for (let minute = startMinute; minute < endMinute; minute += 30) {
      const label = document.createElement('span'); label.className = 'time-tick';
      if (minute % 60 === 0) label.textContent = timeLabel(`${pad(Math.floor(minute / 60))}:00`);
      timeAxis.append(label);
    }
    body.append(timeAxis);
    for (const date of dates) {
      const column = document.createElement('div'); column.className = `week-day-column ${weekOffDays.includes(days[(date.getDay() + 6) % 7]) ? 'week-off' : ''}`;
      column.dataset.date = iso(date);
      for (let minute = startMinute; minute < endMinute; minute += 30) {
        const slot = document.createElement('button'); slot.type = 'button'; slot.className = `time-slot ${minute % 60 === 0 ? 'hour-slot' : ''}`;
        slot.style.top = `${((minute - startMinute) / 30) * 44}px`;
        slot.style.height = '44px'; slot.setAttribute('aria-label', `${fullDate(date)}, ${timeLabel(`${pad(Math.floor(minute / 60))}:${pad(minute % 60)}`)}`);
        slot.addEventListener('click', slotClick(date, minute, Math.min(minute + periodMinutes, endMinute)));
        column.append(slot);
      }
      const daily = all.filter((item) => iso(item.date) === iso(date)).sort((a, b) => minutes(a.entry.start_time) - minutes(b.entry.start_time));
      daily.forEach((occurrence) => {
        const top = (minutes(occurrence.entry.start_time) - startMinute) / 30 * 44;
        const duration = Math.max(30, minutes(occurrence.entry.end_time) - minutes(occurrence.entry.start_time));
        const event = eventMarkup(occurrence);
        event.style.top = `${Math.max(0, top) + 2}px`;
        event.style.height = `${Math.max(40, duration / 30 * 44 - 4)}px`;
        event.style.left = '3px'; event.style.right = '3px';
        column.append(event);
      });
      column.addEventListener('dragover', (event) => {
        const types = Array.from(event.dataTransfer?.types || [], (type) => String(type).toLowerCase());
        if (types.includes('application/x-timetable-palette') || types.includes('application/x-timetable-entry') || types.includes('text/plain')) {
          event.preventDefault();
          if (event.dataTransfer) event.dataTransfer.dropEffect = types.includes('application/x-timetable-palette') ? 'copy' : 'move';
          column.classList.add('calendar-drop-target');
        }
      });
      column.addEventListener('dragleave', (event) => { if (!column.contains(event.relatedTarget)) column.classList.remove('calendar-drop-target'); });
      column.addEventListener('drop', (event) => handleCalendarDrop(event, column, date));
      body.append(column);
    }
    grid.append(body); content.replaceChildren(grid);
  }

  function renderMonth() {
    const dates = visibleDates(); const all = occurrences();
    const grid = document.createElement('div'); grid.className = 'month-calendar';
    for (const name of dayNames) { const heading = document.createElement('div'); heading.className = 'month-weekday'; heading.textContent = name; grid.append(heading); }
    for (const date of dates) {
      const cell = document.createElement('section'); cell.className = `month-day ${date.getMonth() !== selectedDate.getMonth() ? 'outside-month' : ''} ${iso(date) === iso(new Date()) ? 'is-today' : ''}`;
      const dayButton = document.createElement('button'); dayButton.type = 'button'; dayButton.className = 'month-date'; dayButton.textContent = String(date.getDate()); dayButton.title = `Show ${fullDate(date)}`;
      dayButton.classList.toggle('is-selected-day', iso(date) === iso(selectedDate));
      dayButton.addEventListener('click', () => { selectedDate = date; setView('day'); fetchEntries(); }); cell.append(dayButton);
      const items = all.filter((item) => iso(item.date) === iso(date)).sort((a, b) => minutes(a.entry.start_time) - minutes(b.entry.start_time));
      items.slice(0, 3).forEach((item) => cell.append(eventMarkup(item, true)));
      if (items.length > 3) { const more = document.createElement('button'); more.type = 'button'; more.className = 'month-more'; more.textContent = `+${items.length - 3} more`; more.addEventListener('click', () => { selectedDate = date; setView('day'); fetchEntries(); }); cell.append(more); }
      grid.append(cell);
    }
    content.replaceChildren(grid);
  }

  function renderList() {
    const items = occurrences().sort((a, b) => a.date - b.date || minutes(a.entry.start_time) - minutes(b.entry.start_time));
    const list = document.createElement('div'); list.className = 'timetable-list';
    const grouped = new Map();
    items.forEach((item) => { const key = iso(item.date); if (!grouped.has(key)) grouped.set(key, { date: item.date, items: [] }); grouped.get(key).items.push(item); });
    grouped.forEach((group) => {
      const section = document.createElement('section'); section.className = 'timetable-list-day';
      const head = document.createElement('header'); head.className = 'timetable-list-day-heading'; head.innerHTML = `<b>${fullDate(group.date)}</b><span>${group.items.length} ${group.items.length === 1 ? 'period' : 'periods'}</span>`; section.append(head);
      group.items.forEach(({ entry, date }) => {
        const protectedEntry = lectureMode && (!entry.specific_date || entry.is_cancelled);
        const row = document.createElement('div'); row.className = `timetable-list-row ${bulkMode ? 'bulk-mode' : ''}`;
        if (bulkMode) {
          const select = document.createElement('input'); select.type = 'checkbox'; select.className = 'bulk-row-check'; select.checked = selectedBulkIds.has(String(entry.id)); select.disabled = protectedEntry;
          select.setAttribute('aria-label', `Select ${entry.Subject?.name || entry.period_name || 'timetable entry'}`);
          select.dataset.entryId = String(entry.id);
          select.addEventListener('change', () => { if (select.checked) selectedBulkIds.add(String(entry.id)); else selectedBulkIds.delete(String(entry.id)); document.querySelectorAll(`.bulk-row-check[data-entry-id="${CSS.escape(String(entry.id))}"]`).forEach((box) => { box.checked = select.checked; }); updateBulkControls(); });
          row.append(select);
        }
        row.addEventListener('click', (event) => { if (bulkMode) { if (event.target.matches('input')) return; const input = row.querySelector('.bulk-row-check'); if (input && !input.disabled) { input.checked = !input.checked; input.dispatchEvent(new Event('change')); } return; } openDetails(entry, date); });
        const time = document.createElement('span'); time.className = 'list-time'; time.innerHTML = `<b>${timeLabel(entry.start_time)}</b><small>${timeLabel(entry.end_time)}</small>`;
        const color = document.createElement('i'); color.className = `list-color ${eventColor(entry)}`;
        const detail = document.createElement('span'); detail.className = 'list-main';
        const name = document.createElement('b'); name.textContent = displayName(entry);
        const meta = document.createElement('small'); meta.textContent = [entry.Standard?.class_name, entry.Standard?.section, entry.User ? `${entry.User.first_name || ''} ${entry.User.last_name || ''}`.trim() : '', entry.room_info].filter(Boolean).join(' · ');
        detail.append(name, meta); row.append(time, color, detail); section.append(row);
      }); list.append(section);
    });
    content.replaceChildren(list);
  }

  function render() {
    title.textContent = rangeTitle();
    loadingState.hidden = !loading;
    const hasSelection = selectedClassIds.length > 0 || selectedTeacherIds.length > 0;
    const data = occurrences();
    const showEmptyState = !hasSelection || (mode === 'list' && data.length === 0);
    emptyState.hidden = loading || !showEmptyState;
    content.hidden = loading || showEmptyState;
    const bulkStart = document.querySelector('[data-bulk-start]');
    const bulkControls = document.querySelector('[data-bulk-controls]');
    if (bulkStart) bulkStart.hidden = !canDelete || mode !== 'list' || bulkMode;
    if (bulkControls) bulkControls.hidden = !canDelete || mode !== 'list' || !bulkMode;
    updateBulkControls();
    if (!hasSelection) document.querySelector('[data-empty-message]').textContent = 'Select a class or teacher to view its timetable.';
    else document.querySelector('[data-empty-message]').textContent = 'No periods are scheduled in this date range. Add a timetable entry to get started.';
    if (loading || !hasSelection) return;
    if (mode === 'list') {
      if (fullCalendar) { fullCalendar.destroy(); fullCalendar = null; }
      renderList();
    } else {
      renderFullCalendar();
    }
  }

  function updateBulkControls() {
    const count = document.querySelector('[data-bulk-count]');
    const remove = document.querySelector('[data-bulk-delete]');
    if (count) count.textContent = `${selectedBulkIds.size} selected`;
    if (remove) remove.disabled = selectedBulkIds.size === 0;
  }

  async function deleteBulkEntries() {
    const ids = [...selectedBulkIds];
    if (!ids.length || !window.confirm(`Delete ${ids.length} selected timetable ${ids.length === 1 ? 'entry' : 'entries'}?`)) return;
    const button = document.querySelector('[data-bulk-delete]');
    if (button) { button.disabled = true; button.textContent = 'Deleting…'; }
    const results = await Promise.allSettled(ids.map(async (id) => {
      const response = await fetch(`/timetables/${id}`, { method: 'DELETE' });
      const payload = await response.json().catch(() => ({}));
      if (!response.ok || payload.success === false) throw new Error(payload.message || `Could not delete entry ${id}`);
    }));
    const failed = results.filter((result) => result.status === 'rejected').length;
    selectedBulkIds.clear();
    if (failed) toast(`${ids.length - failed} deleted, ${failed} could not be deleted.`, 'error');
    else toast(`${ids.length} timetable ${ids.length === 1 ? 'entry' : 'entries'} deleted.`);
    bulkMode = false;
    if (button) button.textContent = 'Delete selected';
    await fetchEntries();
  }

  function setView(next) {
    if (next === 'calendar') next = lastCalendarView;
    mode = next;
    if (next !== 'list') lastCalendarView = next;
    document.querySelectorAll('[data-view]').forEach((button) => {
      const active = button.dataset.view === 'calendar' ? next !== 'list' : button.dataset.view === next;
      button.classList.toggle('active', active);
      button.setAttribute('aria-pressed', String(active));
    });
    render();
  }

  function selectFilterMode(next) {
    filterMode = next;
    document.querySelectorAll('[data-filter-mode]').forEach((button) => { const active = button.dataset.filterMode === next; button.classList.toggle('active', active); button.setAttribute('aria-pressed', String(active)); });
    render();
  }

  function openPalette() {
    schedulePanel.hidden = false; schedulePanel.classList.add('open');
    const selected = document.querySelector('[data-palette-class]');
    if (selected && !selected.value && selectedClassIds.length) selected.value = selectedClassIds[0];
    renderPalette();
  }

  async function loadAssignments() {
    const [assignmentResult, subjectResult] = await Promise.allSettled([
      readApi('/teacher-standard-subjects/list'),
      readApi('/subjects/list'),
    ]);
    assignments = assignmentResult.status === 'fulfilled' && Array.isArray(assignmentResult.value) ? assignmentResult.value : [];
    subjects = subjectResult.status === 'fulfilled' && Array.isArray(subjectResult.value) ? subjectResult.value : [];
    subjectColors.clear();
    [...new Set(subjects.map(item => String(item.name || '').trim().replace(/\s+/g, ' ').toLocaleLowerCase()).filter(Boolean))].sort().forEach(assignSubjectColor);
    renderPalette();
    render();
  }

  function renderPalette() {
    const target = document.querySelector('[data-palette-subjects]');
    if (!target) return;
    const classId = document.querySelector('[data-palette-class]')?.value;
    if (!classId) { target.innerHTML = '<p class="palette-hint">Choose a class to load its subjects.</p>'; return; }
    const classSubjects = subjects.filter((item) => String(item.standard_id) === String(classId) && item.active !== false && item.is_active !== false);
    if (!classSubjects.length) { target.innerHTML = '<p class="palette-hint">No subjects are available for this class.</p>'; return; }
    const pairs = classSubjects.flatMap((subject) => {
      const teacherRows = assignments.filter((item) => String(item.standard_id) === String(classId)
        && String(item.subject_id) === String(subject.id) && item.user_id && item.type === 'SUBJECT_TEACHER');
      const uniqueTeachers = [...new Map(teacherRows.map((row) => [String(row.user_id), row])).values()];
      return uniqueTeachers.length ? uniqueTeachers.map((assignment) => ({ subject, assignment })) : [{ subject, assignment: null }];
    });
    target.replaceChildren(...pairs.map(({ subject: subjectRow, assignment }) => {
      const button = document.createElement('button'); button.type = 'button'; button.className = 'palette-item'; button.draggable = true;
      button.dataset.paletteSubject = subjectRow.id; button.dataset.paletteTeacher = assignment?.user_id || ''; button.dataset.paletteClass = classId;
      const subject = subjectRow.name || 'Subject'; const teacher = assignment?.teacher_name || 'No teacher assigned';
      const icon = document.createElement('i'); icon.className = 'iconsax icon-book-copy'; icon.setAttribute('aria-hidden', 'true');
      const name = document.createElement('span'); name.textContent = subject;
      const owner = document.createElement('small'); owner.textContent = teacher;
      button.append(icon, name, owner);
      button.addEventListener('dragstart', (event) => {
        const payload = JSON.stringify({ source: 'palette', standard_id: classId, subject_id: subjectRow.id, user_id: assignment?.user_id || null, label: subject, type: 'LECTURE' });
        event.dataTransfer?.setData('application/x-timetable-palette', payload);
        event.dataTransfer?.setData('text/plain', payload);
        if (event.dataTransfer) event.dataTransfer.effectAllowed = 'copy';
      });
      button.addEventListener('click', () => { if (selectedSlot) openEntryForm(null, { ...selectedSlot, standardId: classId, subjectId: subjectRow.id, teacherId: assignment?.user_id || '', type: 'LECTURE' }); else openEntryForm(null, { standardId: classId, subjectId: subjectRow.id, teacherId: assignment?.user_id || '' }); });
      return button;
    }));
  }

  function handleCalendarDrop(event, column, date) {
    event.preventDefault(); column.classList.remove('calendar-drop-target');
    const bounds = column.getBoundingClientRect();
    const elapsed = Math.max(0, Math.min(endMinute - startMinute - 30, Math.floor((event.clientY - bounds.top) / 44) * 30));
    const start = startMinute + elapsed;
    const raw = event.dataTransfer?.getData('application/x-timetable-palette')
      || event.dataTransfer?.getData('application/x-timetable-entry')
      || event.dataTransfer?.getData('text/plain');
    if (!raw) return;
    try {
      const data = JSON.parse(raw);
      if (data.source === 'palette' || (data.standard_id && !data.id)) {
        openEntryForm(null, { date, start, end: Math.min(start + periodMinutes, endMinute), standardId: data.standard_id, subjectId: data.subject_id, teacherId: data.user_id, type: data.type || 'LECTURE' });
        return;
      }
      const entry = entries.find((item) => String(item.id) === String(data.id)); if (!entry) return;
      const duration = Math.max(30, minutes(entry.end_time) - minutes(entry.start_time));
      const body = { ...entryBodyFrom(entry), id: entry.id, start_time: `${pad(Math.floor(start / 60))}:${pad(start % 60)}`, end_time: `${pad(Math.floor(Math.min(start + duration, endMinute) / 60))}:${pad(Math.min(start + duration, endMinute) % 60)}` };
      if (lectureMode && !entry.specific_date) { delete body.id; body.override_of_id = entry.id; body.override_date = iso(date); body.specific_date = iso(date); body.day_of_week = days[(date.getDay() + 6) % 7]; }
      else if (entry.specific_date) body.specific_date = iso(date);
      else body.day_of_week = days[(date.getDay() + 6) % 7];
      saveEntry(body, false);
    } catch (_) { toast('Could not move this timetable entry.', 'error'); }
  }

  function entryBodyFrom(entry) {
    return { academic_year_id: entry.academic_year_id || yearId, standard_id: entry.standard_id, subject_id: entry.subject_id, user_id: entry.user_id, specific_date: entry.specific_date, day_of_week: entry.day_of_week, start_time: entry.start_time, end_time: entry.end_time, period_name: entry.period_name, type: entry.type || 'LECTURE', room_info: entry.room_info, is_active: entry.is_active !== false, is_cancelled: entry.is_cancelled || false, override_of_id: entry.override_of_id, override_date: entry.override_date };
  }

  function fillDependentFields(standardId, subjectId, teacherId) {
    const subjectSelect = entryForm.elements.subject_id;
    const teacherSelect = entryForm.elements.user_id;
    const classSubjects = subjects.filter((item) => String(item.standard_id) === String(standardId) && item.active !== false && item.is_active !== false);
    subjectSelect.replaceChildren(new Option('No subject / period', ''), ...classSubjects.map((item) => new Option(item.name || 'Subject', item.id)));
    if (subjectId) subjectSelect.value = String(subjectId);
    updateTeachers(teacherId);
  }

  function updateTeachers(preferredId) {
    const standardId = entryForm.elements.standard_id.value;
    const subjectId = entryForm.elements.subject_id.value;
    const rows = assignments.filter((item) => String(item.standard_id) === String(standardId) && item.subject_id && String(item.subject_id) === String(subjectId) && item.user_id && item.type === 'SUBJECT_TEACHER');
    const select = entryForm.elements.user_id;
    const uniqueRows = [...new Map(rows.map((item) => [String(item.user_id), item])).values()];
    select.replaceChildren(new Option('No teacher', ''), ...uniqueRows.map((item) => new Option(item.teacher_name || `Teacher ${item.user_id}`, item.user_id)));
    if (preferredId) select.value = String(preferredId);
  }

  function timeInput(value) { const [h, m] = String(value || '09:00').split(':'); return `${pad(Number(h) || 0)}:${pad(Number(m) || 0)}`; }

  async function openEntryForm(entry = null, options = {}) {
    if (assignmentLoadPromise) await assignmentLoadPromise;
    if (!entryDialog || !entryForm) return;
    entryForm.reset();
    const form = entryForm.elements;
    form.id.value = options.overrideOfId ? '' : (entry?.id || '');
    form.override_of_id.value = options.overrideOfId || entry?.override_of_id || '';
    form.override_date.value = options.overrideDate ? iso(options.overrideDate) : (entry?.override_date || '');
    const defaultClass = options.standardId || entry?.standard_id || selectedClassIds[0] || classes[0]?.id || '';
    form.standard_id.value = String(defaultClass);
    fillDependentFields(defaultClass, options.subjectId || entry?.subject_id, options.teacherId || entry?.user_id);
    form.type.value = options.type || entry?.type || 'LECTURE';
    form.period_name.value = entry?.period_name || options.periodName || '';
    form.room_info.value = entry?.room_info || '';
    const starts = entry?.start_time || (options.start != null ? `${pad(Math.floor(options.start / 60))}:${pad(options.start % 60)}` : '09:00');
    const ends = entry?.end_time || (options.end != null ? `${pad(Math.floor(options.end / 60))}:${pad(options.end % 60)}` : `${pad(Math.floor((minutes(starts) + periodMinutes) / 60))}:${pad((minutes(starts) + periodMinutes) % 60)}`);
    form.start_time.value = timeInput(starts); form.end_time.value = timeInput(ends);
    const date = options.date || parseDate(entry?.specific_date) || selectedDate;
    form.specific_date.value = iso(date);
    const day = entry?.day_of_week || days[(date.getDay() + 6) % 7];
    document.querySelectorAll('[data-week-days] input').forEach((input) => { input.checked = input.value === day || Boolean(options.days?.includes(input.value)); });
    const titleNode = document.querySelector('[data-entry-title]');
    titleNode.textContent = options.repeat ? (lectureMode ? 'Repeat lecture' : 'Repeat on other days') : entry ? (lectureMode && !entry.specific_date ? 'Change this date' : 'Edit timetable entry') : (lectureMode ? 'New lecture' : 'New timetable entry');
    document.querySelector('[data-specific-date-field]').hidden = !lectureMode;
    document.querySelector('[data-week-days]').hidden = lectureMode || (Boolean(entry) && !options.repeat);
    document.querySelector('[data-save-entry]').textContent = options.repeat ? (lectureMode ? 'Create lecture' : 'Add periods') : entry ? 'Save changes' : 'Save entry';
    const error = document.querySelector('[data-form-error]'); error.hidden = true; error.textContent = '';
    entryDialog.showModal();
  }

  async function saveEntry(body, closeOnSuccess = true) {
    const submit = document.querySelector('[data-save-entry]');
    const previous = submit?.textContent;
    if (submit) { submit.disabled = true; submit.textContent = 'Saving…'; }
    try {
      const response = await fetch('/timetables/upsert', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) });
      const payload = await response.json().catch(() => ({}));
      if (!response.ok || payload.success === false) {
        const message = payload.message || 'Could not save the timetable entry.';
        if (/conflict|overlap|already scheduled/i.test(message) && !body.allow_conflict && window.confirm(`${message}\n\nSave anyway and allow the conflict?`)) return saveEntry({ ...body, allow_conflict: true }, closeOnSuccess);
        throw new Error(message);
      }
      if (closeOnSuccess) entryDialog?.close();
      toast(payload.message || 'Timetable entry saved.');
      await fetchEntries();
      return true;
    } catch (error) {
      const message = error.message || 'Could not save the timetable entry.';
      const formError = document.querySelector('[data-form-error]');
      if (entryDialog?.open && formError) { formError.textContent = message; formError.hidden = false; }
      else toast(message, 'error');
      return false;
    } finally {
      if (submit) { submit.disabled = false; submit.textContent = previous || 'Save entry'; }
    }
  }

  function openDetails(entry, date) {
    activeEntry = entry; activeOccurrenceDate = date;
    document.querySelector('[data-detail-title]').textContent = entry.Subject?.name || entry.period_name || entry.type || 'Timetable entry';
    document.querySelector('[data-detail-subtitle]').textContent = `${timeLabel(entry.start_time)} – ${timeLabel(entry.end_time)} · ${fullDate(date)}`;
    const badgeTarget = document.querySelector('[data-detail-badges]'); badgeTarget.replaceChildren();
    const changed = entry.override_of_id != null && !entry.is_cancelled;
    const weeklyHere = lectureMode && !entry.specific_date;
    const badges = [entry.type, entry.is_cancelled ? 'Cancelled for this date' : changed ? 'Changed for this date only' : weeklyHere ? 'Repeats weekly' : entry.specific_date ? 'One-time lecture' : 'Repeats weekly'];
    badges.filter(Boolean).forEach((text) => { const badge = document.createElement('span'); badge.className = `detail-badge ${text === 'Cancelled' ? 'cancelled' : ''}`; badge.textContent = text; badgeTarget.append(badge); });
    const facts = document.querySelector('[data-detail-facts]'); facts.replaceChildren();
    const teacher = entry.User ? `${entry.User.first_name || ''} ${entry.User.last_name || ''}`.trim() : 'Not assigned';
    const clazz = entry.Standard ? `${entry.Standard.class_name || ''}${entry.Standard.section ? ` · ${entry.Standard.section}` : ''}` : 'No class';
    const values = [['Class', clazz], ['Teacher', teacher], ['Room', entry.room_info || 'Not set'], ['Period', entry.period_name || entry.type || 'Lesson']];
    values.forEach(([label, value]) => { const dt = document.createElement('dt'); dt.textContent = label; const dd = document.createElement('dd'); dd.textContent = value; facts.append(dt, dd); });
    const actions = document.querySelector('[data-detail-actions]'); actions.replaceChildren();
    const addAction = (label, cls, action) => { const button = document.createElement('button'); button.type = 'button'; button.className = cls; button.textContent = label; button.addEventListener('click', action); actions.append(button); };
    if (entry.is_cancelled && entry.override_of_id != null) {
      if (canDelete) addAction('Restore weekly period', 'primary-button', () => restoreOverride(entry));
      addAction('Close', 'secondary-button', () => detailDialog.close());
    } else if (weeklyHere) {
      const override = { overrideOfId: entry.id, overrideDate: date };
      if (canEdit) addAction('Change this date', 'primary-button', () => { detailDialog.close(); openEntryForm(entry, override); });
      if (canDelete) addAction('Cancel this date', 'secondary-button', () => updateOccurrence(entry, date, true));
      addAction('Close', 'secondary-button', () => detailDialog.close());
    } else {
      if (canEdit) addAction('Edit entry', 'primary-button', () => { detailDialog.close(); openEntryForm(entry); });
      if (changed && canDelete) addAction('Undo change · restore weekly period', 'secondary-button', () => restoreOverride(entry));
      else if (canDelete) addAction('Delete entry', 'danger-button', () => deleteEntry(entry));
      if (canAdd && !changed) addAction(lectureMode ? 'Repeat next week' : 'Repeat on other days', 'secondary-button', () => {
        const repeated = { ...entry, id: null };
        const nextDate = lectureMode ? addDays(date, 7) : date;
        if (lectureMode) repeated.specific_date = iso(nextDate);
        detailDialog.close();
        openEntryForm(repeated, { date: nextDate, repeat: true });
      });
      addAction('Close', 'secondary-button', () => detailDialog.close());
    }
    detailDialog.showModal();
  }

  async function updateOccurrence(entry, date, cancelled) {
    if (cancelled && !window.confirm(`Cancel the weekly period on ${fullDate(date)} only? Other weeks will remain unchanged.`)) return;
    const body = { ...entryBodyFrom(entry), id: entry.override_of_id ? entry.id : undefined, override_of_id: entry.override_of_id || entry.id, override_date: iso(date), specific_date: iso(date), day_of_week: days[(date.getDay() + 6) % 7], is_cancelled: cancelled };
    const ok = await saveEntry(body, false);
    if (ok) detailDialog.close();
  }

  async function deleteEntry(entry) {
    const message = `Delete ${entry.Subject?.name || entry.period_name || 'this timetable entry'}?`;
    if (!window.confirm(message)) return;
    try {
      const response = await fetch(`/timetables/${entry.id}`, { method: 'DELETE' });
      const payload = await response.json().catch(() => ({}));
      if (!response.ok || payload.success === false) throw new Error(payload.message || 'Could not delete entry.');
      detailDialog.close(); toast('Timetable entry deleted.'); await fetchEntries();
    } catch (error) { document.querySelector('[data-detail-error]').textContent = error.message || 'Could not delete entry.'; document.querySelector('[data-detail-error]').hidden = false; }
  }

  async function restoreOverride(entry) {
    if (!window.confirm('Restore the original weekly period for this date?')) return;
    try {
      const response = await fetch(`/timetables/${entry.id}`, { method: 'DELETE' });
      const payload = await response.json().catch(() => ({}));
      if (!response.ok || payload.success === false) throw new Error(payload.message || 'Could not restore the weekly period.');
      detailDialog.close(); toast('Weekly period restored.'); await fetchEntries();
    } catch (error) {
      const target = document.querySelector('[data-detail-error]'); target.textContent = error.message || 'Could not restore this date.'; target.hidden = false;
    }
  }

  async function copyWeek() {
    const from = mondayOf(selectedDate); const to = addDays(from, 7);
    const body = { from_date: iso(from), to_date: iso(to) };
    if (selectedClassIds.length) body.standard_ids = selectedClassIds.map(Number);
    if (selectedTeacherIds.length) body.teacher_ids = selectedTeacherIds.map(Number);
    const button = document.querySelector('[data-copy-week]');
    if (button) { button.disabled = true; button.textContent = 'Copying…'; }
    try {
      const response = await fetch('/timetables/copy-week', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) });
      const payload = await response.json().catch(() => ({}));
      if (!response.ok || payload.success === false) throw new Error(payload.message || 'Could not copy the week.');
      selectedDate = to; toast(payload.message || 'Week copied to the next week.'); await fetchEntries();
    } catch (error) { toast(error.message || 'Could not copy the week.', 'error'); }
    finally { if (button) { button.disabled = false; button.textContent = 'Copy week to next'; } }
  }

  function addPaletteItem(options) {
    if (selectedSlot) { openEntryForm(null, { ...selectedSlot, ...options, standardId: options.standardId || document.querySelector('[data-palette-class]')?.value || selectedClassIds[0] }); return; }
    toast('Select a time in the calendar first.', 'error');
  }

  document.querySelectorAll('[data-filter-mode]').forEach((button) => button.addEventListener('click', () => selectFilterMode(button.dataset.filterMode)));
  document.querySelectorAll('[data-class-filter] input[name="standardIds"]').forEach((input) => input.addEventListener('change', () => { selectedClassIds = checkedIds('[data-class-filter]'); updateFilterLabels(); fetchEntries(); }));
  document.querySelectorAll('[data-teacher-filter] input[name="teacherIds"]').forEach((input) => input.addEventListener('change', () => { selectedTeacherIds = checkedIds('[data-teacher-filter]'); updateFilterLabels(); fetchEntries(); }));
  document.querySelector('[data-select-classes]')?.addEventListener('click', () => { document.querySelectorAll('[data-class-filter] input').forEach((input) => { input.checked = true; }); selectedClassIds = checkedIds('[data-class-filter]'); updateFilterLabels(); fetchEntries(); });
  document.querySelector('[data-clear-classes]')?.addEventListener('click', () => { document.querySelectorAll('[data-class-filter] input').forEach((input) => { input.checked = false; }); selectedClassIds = []; updateFilterLabels(); fetchEntries(); });
  document.querySelector('[data-select-teachers]')?.addEventListener('click', () => { document.querySelectorAll('[data-teacher-filter] input').forEach((input) => { input.checked = true; }); selectedTeacherIds = checkedIds('[data-teacher-filter]'); updateFilterLabels(); fetchEntries(); });
  document.querySelector('[data-clear-teachers]')?.addEventListener('click', () => { document.querySelectorAll('[data-teacher-filter] input').forEach((input) => { input.checked = false; }); selectedTeacherIds = []; updateFilterLabels(); fetchEntries(); });
  document.querySelector('[data-timetable-search]')?.addEventListener('input', (event) => { searchQuery = event.target.value.trim().toLowerCase(); document.querySelector('[data-clear-search]').hidden = !searchQuery; render(); });
  document.querySelector('[data-clear-search]')?.addEventListener('click', () => { document.querySelector('[data-timetable-search]').value = ''; searchQuery = ''; document.querySelector('[data-clear-search]').hidden = true; render(); });
  document.querySelectorAll('[data-view]').forEach((button) => button.addEventListener('click', () => { setView(button.dataset.view); fetchEntries(); }));
  document.querySelector('[data-previous]')?.addEventListener('click', () => { if (mode === 'month') selectedDate = new Date(selectedDate.getFullYear(), selectedDate.getMonth() - 1, 1); else if (mode === 'day') selectedDate = addDays(selectedDate, -1); else selectedDate = addDays(selectedDate, -7); fetchEntries(); });
  document.querySelector('[data-next]')?.addEventListener('click', () => { if (mode === 'month') selectedDate = new Date(selectedDate.getFullYear(), selectedDate.getMonth() + 1, 1); else if (mode === 'day') selectedDate = addDays(selectedDate, 1); else selectedDate = addDays(selectedDate, 7); fetchEntries(); });
  document.querySelector('[data-today]')?.addEventListener('click', () => { selectedDate = new Date(); fetchEntries(); });
  document.querySelector('[data-new-entry]')?.addEventListener('click', () => openEntryForm());
  document.querySelector('[data-empty-add]')?.addEventListener('click', () => openEntryForm());
  document.querySelectorAll('[data-close-entry]').forEach((button) => button.addEventListener('click', () => entryDialog.close()));
  document.querySelectorAll('[data-close-details]').forEach((button) => button.addEventListener('click', () => detailDialog.close()));
  entryForm?.elements.standard_id.addEventListener('change', () => fillDependentFields(entryForm.elements.standard_id.value));
  entryForm?.elements.subject_id.addEventListener('change', () => updateTeachers());
  entryForm?.addEventListener('submit', async (event) => {
    event.preventDefault();
    const form = entryForm.elements;
    const standardId = Number(form.standard_id.value);
    const date = form.specific_date.value || iso(selectedDate);
    const base = { academic_year_id: Number(yearId), standard_id: standardId, subject_id: form.subject_id.value ? Number(form.subject_id.value) : null, user_id: form.user_id.value ? Number(form.user_id.value) : null, start_time: form.start_time.value, end_time: form.end_time.value, period_name: form.period_name.value.trim() || null, type: form.type.value, room_info: form.room_info.value.trim() || null, is_active: true, is_cancelled: false };
    if (form.id.value) base.id = Number(form.id.value);
    if (form.override_of_id.value) { base.override_of_id = Number(form.override_of_id.value); base.override_date = form.override_date.value || date; base.specific_date = date; base.day_of_week = days[(parseDate(date).getDay() + 6) % 7]; }
    else if (lectureMode) base.specific_date = date;
    else base.day_of_week = document.querySelector('[data-week-days] input:checked')?.value || days[(selectedDate.getDay() + 6) % 7];
    const daySelection = !lectureMode && !form.id.value && !form.override_of_id.value ? checkedIds('[data-week-days]') : [];
    if (daySelection.length > 1) {
      const saveButton = document.querySelector('[data-save-entry]');
      saveButton.disabled = true; saveButton.textContent = 'Saving…';
      try {
        const response = await fetch('/timetables/bulk-upsert', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ standard_id: standardId, academic_year_id: Number(yearId), continue_on_error: false, entries: daySelection.map((day) => ({ ...base, day_of_week: day })) }) });
        const payload = await response.json().catch(() => ({}));
        if (!response.ok || payload.success === false) throw new Error(payload.message || 'Could not save the repeated periods.');
        entryDialog.close(); toast(payload.message || `Added period to ${daySelection.length} days.`); await fetchEntries();
      } catch (error) {
        const target = document.querySelector('[data-form-error]'); target.textContent = error.message || 'Could not save repeated periods.'; target.hidden = false;
      } finally { saveButton.disabled = false; saveButton.textContent = 'Add periods'; }
    } else {
      await saveEntry(base);
    }
  });
  document.querySelector('[data-open-palette]')?.addEventListener('click', openPalette);
  document.querySelector('[data-close-palette]')?.addEventListener('click', () => { schedulePanel.hidden = true; schedulePanel.classList.remove('open'); });
  document.querySelector('[data-palette-class]')?.addEventListener('change', renderPalette);
  document.querySelector('[data-panel-open-form]')?.addEventListener('click', () => openEntryForm(null, selectedSlot || {}));
  document.querySelector('[data-clear-slot]')?.addEventListener('click', () => { selectedSlot = null; document.querySelector('[data-selected-slot]').hidden = true; });
  document.querySelectorAll('[data-period-length]').forEach((button) => button.addEventListener('click', () => { periodMinutes = Number(button.dataset.periodLength); document.querySelectorAll('[data-period-length]').forEach((item) => item.classList.toggle('active', item === button)); }));
  document.querySelector('[data-custom-length]')?.addEventListener('click', () => document.querySelector('[data-length-dialog]').showModal());
  document.querySelector('[data-close-length]')?.addEventListener('click', () => document.querySelector('[data-length-dialog]').close());
  document.querySelector('[data-length-form]')?.addEventListener('submit', (event) => { event.preventDefault(); const form = event.currentTarget.elements; const result = Number(form.hours.value) * 60 + Number(form.minutes.value); if (result < 5) return; periodMinutes = result; document.querySelectorAll('[data-period-length]').forEach((button) => button.classList.remove('active')); document.querySelector('[data-custom-length]').classList.add('active'); document.querySelector('[data-length-dialog]').close(); });
  document.querySelectorAll('[data-palette-type]').forEach((button) => button.addEventListener('click', () => addPaletteItem({ type: button.dataset.paletteType, periodName: button.dataset.paletteName })));
  document.querySelector('[data-print-calendar]')?.addEventListener('click', () => window.print());
  document.querySelector('[data-copy-week]')?.addEventListener('click', copyWeek);
  if (canAdd) {
    document.querySelector('[data-copy-day]')?.addEventListener('click', copySelectedDay);
    document.querySelector('[data-paste-day]')?.addEventListener('click', pasteCopiedDay);
    document.addEventListener('keydown', (event) => {
      if (!(event.ctrlKey || event.metaKey) || event.altKey) return;
      const target = event.target;
      if (target instanceof Element && (target.closest('input, textarea, select, [contenteditable="true"]') || target.closest('dialog[open]'))) return;
      const key = event.key.toLowerCase();
      if (key === 'c') { event.preventDefault(); copySelectedDay(); }
      if (key === 'v') { event.preventDefault(); pasteCopiedDay(); }
    });
  }
  document.querySelector('[data-bulk-start]')?.addEventListener('click', () => { bulkMode = true; selectedBulkIds.clear(); render(); });
  document.querySelector('[data-bulk-cancel]')?.addEventListener('click', () => { bulkMode = false; selectedBulkIds.clear(); render(); });
  document.querySelector('[data-bulk-all]')?.addEventListener('click', () => {
    const selectable = occurrences().filter(({ entry }) => !(lectureMode && (!entry.specific_date || entry.is_cancelled))).map(({ entry }) => String(entry.id));
    if (selectable.length && selectable.every((id) => selectedBulkIds.has(id))) selectedBulkIds.clear();
    else selectedBulkIds = new Set(selectable);
    render(); updateBulkControls();
  });
  document.querySelector('[data-bulk-delete]')?.addEventListener('click', deleteBulkEntries);

  fetch('/configs/type/weekday_config').then((response) => response.json()).then((payload) => { const weekOff = payload.data?.config_data?.week_off_days || payload.config_data?.week_off_days; if (Array.isArray(weekOff) && weekOff.length) { weekOffDays = weekOff.map((day) => String(day).toUpperCase()); render(); } }).catch(() => {});
  updateFilterLabels();
  assignmentLoadPromise = loadAssignments();
  const moreMenu = document.querySelector('[data-calendar-more-menu]');
  if (moreMenu && !canAdd) moreMenu.querySelectorAll('[data-copy-day], [data-paste-day], [data-copy-week]').forEach((button) => button.hidden = true);
  if (moreMenu && !lectureMode) moreMenu.querySelector('[data-copy-week]')?.setAttribute('hidden', '');
  moreMenu?.querySelectorAll('[role="menuitem"]').forEach((item) => item.addEventListener('click', () => { moreMenu.open = false; }));
  document.addEventListener('click', (event) => { if (moreMenu?.open && !moreMenu.contains(event.target)) moreMenu.open = false; });
  fetchEntries();
})();
