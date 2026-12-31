(() => {
  const page = document.querySelector('[data-api-path]');
  const section = page?.querySelector('[data-lesson-plan-view]');
  if (!page || !section) return;

  const calendarEl = section.querySelector('[data-lesson-plan-calendar]');
  const listEl = section.querySelector('[data-lesson-plan-list]');
  const calendarTitle = section.querySelector('[data-lesson-plan-calendar-title]');
  const classFilter = page.querySelector('[data-lesson-plan-class]');
  const subjectFilter = page.querySelector('[data-lesson-plan-subject]');
  const teacherFilter = page.querySelector('[data-lesson-plan-teacher]');
  const statusFilter = page.querySelector('[data-lesson-plan-status]');
  const detailDialog = document.querySelector('[data-module-details-dialog]');
  const coverageDialog = document.querySelector('[data-module-coverage-dialog]');
  const coverageForm = coverageDialog?.querySelector('[data-module-coverage-form]');
  const planFormDialog = document.querySelector('[data-lesson-plan-form-dialog]');
  const planFormFrame = planFormDialog?.querySelector('[data-lesson-plan-form-frame]');
  const feedback = page.querySelector('[data-module-feedback]');
  const loading = page.querySelector('[data-module-loading]');
  let plans = [];
  let activePlan = null;
  let viewMode = 'calendar';
  let calendarMode = 'week';
  let calendar;
  let search = '';
  let standards = [];
  let subjectOptions = [];
  let teacherOptions = [];
  let timetableEntries = [];
  let coverageTarget = null;
  let weekOffDays = ['SUNDAY'];

  const escapeHtml = (value) => String(value ?? '').replace(/[&<>"']/g, (char) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[char]);
  const label = (value) => String(value ?? '').replaceAll('_', ' ').toLowerCase().replace(/\b\w/g, (char) => char.toUpperCase());
  const nameOf = (plan, key, fallback) => {
    const object = plan[key];
    return object ? [object.first_name, object.last_name, object.class_name, object.section, object.name].filter(Boolean).join(' ') : (plan[fallback] ?? '');
  };
  const className = (plan) => plan.Standard ? [plan.Standard.class_name, plan.Standard.section, plan.Standard.stream].filter(Boolean).join(' - ') : (plan.standard_name || plan.standard_id || '');
  const subjectName = (plan) => plan.Subject?.name || plan.subject_name || (plan.subject_id ? `Subject ${plan.subject_id}` : '');
  const teacherName = (plan) => plan.Teacher ? [plan.Teacher.first_name, plan.Teacher.last_name].filter(Boolean).join(' ') : (plan.teacher_name || '');
  const statusClass = (status) => `lesson-plan-${String(status || 'draft').toLowerCase()}`;
  const localDate = (date) => {
    const value = date instanceof Date ? date : new Date(date);
    return `${value.getFullYear()}-${String(value.getMonth() + 1).padStart(2, '0')}-${String(value.getDate()).padStart(2, '0')}`;
  };
  const localTime = (date) => `${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}:00`;
  const rowsFrom = (value) => Array.isArray(value) ? value : Array.isArray(value?.items) ? value.items : Array.isArray(value?.content) ? value.content : [];

  async function request(url, options = {}) {
    const isFormData = options.body instanceof FormData;
    const response = await fetch(url, { credentials: 'same-origin', headers: { Accept: 'application/json', ...(options.body && !isFormData ? { 'Content-Type': 'application/json' } : {}) }, ...options });
    const result = await response.json().catch(() => null);
    if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`);
    return result?.data ?? result;
  }
  function notify(message, error = false) {
    if (window.showToast) {
      window.showToast(message, error ? 'error' : 'success');
      return;
    }
    if (!feedback) return;
    feedback.textContent = message;
    feedback.classList.toggle('error', error);
    feedback.hidden = false;
    window.setTimeout(() => { feedback.hidden = true; }, 4000);
  }
  function filteredPlans() {
    const classId = classFilter.value;
    const subjectId = subjectFilter.value;
    const teacherId = teacherFilter.value;
    const status = statusFilter.value;
    return plans.filter((plan) => {
      if (classId && String(plan.standard_id) !== classId) return false;
      if (subjectId && String(plan.subject_id) !== subjectId) return false;
      if (teacherId && String(plan.teacher_id) !== teacherId) return false;
      if (status && String(plan.status || '').toUpperCase() !== status) return false;
      if (search) return [plan.title, plan.description, className(plan), subjectName(plan), teacherName(plan), plan.status].join(' ').toLowerCase().includes(search);
      return true;
    });
  }
  function populateFilters() {
    const populate = (select, values, placeholder) => {
      const chosen = select.value;
      select.replaceChildren(new Option(placeholder, ''));
      [...values.entries()].sort((a, b) => a[1].localeCompare(b[1])).forEach(([id, text]) => select.add(new Option(text, id)));
      if ([...select.options].some((option) => option.value === chosen)) select.value = chosen;
    };
    const classes = new Map(standards.map((standard) => [String(standard.id), [standard.class_name || standard.className || `Class ${standard.id}`, standard.section, standard.stream].filter(Boolean).join(' - ')]));
    const subjects = new Map(subjectOptions.map((subject) => [String(subject.id), subject.name || `Subject ${subject.id}`]));
    const teachers = new Map(teacherOptions.map((teacher) => [String(teacher.id), [teacher.first_name, teacher.last_name].filter(Boolean).join(' ') || teacher.name || `Teacher ${teacher.id}`]));
    plans.forEach((plan) => {
      if (plan.standard_id != null) classes.set(String(plan.standard_id), className(plan));
      if (plan.subject_id != null) subjects.set(String(plan.subject_id), subjectName(plan));
      if (plan.teacher_id != null) teachers.set(String(plan.teacher_id), teacherName(plan));
    });
    populate(classFilter, classes, 'All classes');
    populate(subjectFilter, subjects, 'All subjects');
    populate(teacherFilter, teachers, 'All teachers');
  }
  function eventFor(plan) {
    const startTime = String(plan.start_time || '06:00:00').slice(0, 8);
    const start = `${String(plan.planned_date).slice(0, 10)}T${startTime}`;
    const startDate = new Date(start);
    const end = plan.end_time
      ? `${String(plan.planned_date).slice(0, 10)}T${String(plan.end_time).slice(0, 8)}`
      : new Date(startDate.getTime() + (Number(plan.planned_duration_minutes) || 30) * 60000);
    return { id: String(plan.id), title: plan.title || 'Lesson plan', start, end, allDay: false, editable: window.EllifoPermissions.can('EDIT_LESSON_PLAN') && String(plan.status || '').toUpperCase() === 'DRAFT' && !plan.timetable_id, durationEditable: window.EllifoPermissions.can('EDIT_LESSON_PLAN') && String(plan.status || '').toUpperCase() === 'DRAFT' && !plan.timetable_id, classNames: [statusClass(plan.status)], extendedProps: { plan } };
  }
  function lessonPlanDayHeader(info) {
    if (info.view.type === 'dayGridMonth') return { text: new Intl.DateTimeFormat(undefined, { weekday: 'short' }).format(info.date) };
    const weekdayNames = ['SUNDAY', 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'];
    const header = document.createElement('span'); header.className = 'lesson-plan-day-header';
    const weekday = document.createElement('span'); weekday.className = 'lesson-plan-day-name'; weekday.textContent = new Intl.DateTimeFormat(undefined, { weekday: 'short' }).format(info.date);
    const day = document.createElement('span'); day.className = 'lesson-plan-day-number'; day.textContent = String(info.date.getDate());
    header.append(weekday, day);
    if (weekOffDays.includes(weekdayNames[info.date.getDay()])) { const off = document.createElement('small'); off.className = 'lesson-plan-week-off'; off.textContent = 'Week off'; header.append(off); }
    return { domNodes: [header] };
  }
  function applyWeekOffColumns() {
    if (!calendarEl) return;
    const weekdays = ['SUNDAY', 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'];
    calendarEl.querySelectorAll('.fc-daygrid-day, .fc-timegrid-col').forEach((cell) => {
      const date = cell.dataset.date ? new Date(`${cell.dataset.date}T12:00:00`) : null;
      if (date && !Number.isNaN(date.getTime())) cell.classList.toggle('week-off', weekOffDays.includes(weekdays[date.getDay()]));
    });
  }
  function eventTime(start, end) {
    if (!start || start.length === 10) return '';
    const format = (value) => new Intl.DateTimeFormat(undefined, { hour: 'numeric', minute: '2-digit' }).format(value);
    return `${format(start)}${end ? ` – ${format(end)}` : ''}`;
  }
  function timetableEvents() {
    if (!calendar || !timetableEntries.length) return [];
    const start = calendar.view.activeStart; const end = calendar.view.activeEnd;
    const weekdays = { SUNDAY: 0, MONDAY: 1, TUESDAY: 2, WEDNESDAY: 3, THURSDAY: 4, FRIDAY: 5, SATURDAY: 6 };
    const events = [];
    for (const entry of timetableEntries) {
      if (entry.subject_id == null) continue;
      if ((entry.is_active ?? entry.active ?? true) === false || (entry.is_cancelled ?? entry.cancelled ?? false) || (classFilter.value && String(entry.standard_id) !== classFilter.value)) continue;
      const specificDate = entry.specific_date || entry.override_date;
      for (let date = new Date(start); date < end; date.setDate(date.getDate() + 1)) {
        const day = localDate(date);
        if (specificDate && String(specificDate).slice(0, 10) !== day) continue;
        if (!specificDate && weekdays[String(entry.day_of_week || '').toUpperCase()] !== date.getDay()) continue;
        if (plans.some((plan) => String(plan.timetable_id) === String(entry.id) && String(plan.planned_date).slice(0, 10) === day)) continue;
        const from = String(entry.start_time || '09:00').slice(0, 8); const to = String(entry.end_time || '10:00').slice(0, 8);
        events.push({ id: `timetable-${entry.id}-${day}`, title: entry.subject?.name || entry.Subject?.name || entry.period_name || 'Timetable period', start: `${day}T${from}`, end: `${day}T${to}`, classNames: ['lesson-plan-timetable-slot'], editable: false, extendedProps: { timetableEntry: entry } });
      }
    }
    return events;
  }
  function renderList(items) {
    const slotRows = timetableEvents().map((event) => {
      const entry = event.extendedProps.timetableEntry;
      const classLabel = [entry.Standard?.class_name, entry.Standard?.section, entry.Standard?.stream].filter(Boolean).join(' - ') || `Class ${entry.standard_id}`;
      const subject = entry.Subject?.name || entry.subject?.name || entry.period_name || 'Timetable period';
      const date = String(event.start).slice(0, 10);
      return `<tr class="lesson-plan-unplanned-row"><td>${escapeHtml(date)}<small>${escapeHtml(String(entry.start_time || '').slice(0, 5))} – ${escapeHtml(String(entry.end_time || '').slice(0, 5))}</small></td><td><span class="lesson-plan-title-link">${escapeHtml(subject)}</span><small>Timetable period · no lesson plan attached</small></td><td>${escapeHtml(classLabel)}</td><td>${escapeHtml(entry.Subject?.name || entry.subject?.name || '—')}</td><td>${escapeHtml([entry.User?.first_name, entry.User?.last_name].filter(Boolean).join(' ') || '—')}</td><td><span class="lesson-plan-status lesson-plan-timetable">Unplanned</span></td><td><button class="lesson-plan-row-action" type="button" data-plan-timetable="${escapeHtml(entry.id)}" data-timetable-date="${escapeHtml(date)}">Attach lesson plan</button></td></tr>`;
    }).join('');
    if (!items.length && !slotRows) { listEl.innerHTML = '<div class="syllabus-plan-empty">No lesson plans or timetable periods match these filters.</div>'; return; }
    listEl.innerHTML = `<div class="syllabus-plan-list-wrap"><table class="syllabus-plan-list"><thead><tr><th>Date and time</th><th>Lesson plan / period</th><th>Class</th><th>Subject</th><th>Teacher</th><th>Status</th><th>Actions</th></tr></thead><tbody>${items.map((plan) => {
      const draft = String(plan.status || '').toUpperCase() === 'DRAFT';
      return `<tr><td>${escapeHtml(plan.planned_date)}${plan.start_time ? `<small>${escapeHtml(String(plan.start_time).slice(0, 5))}${plan.end_time ? ` – ${escapeHtml(String(plan.end_time).slice(0, 5))}` : ''}</small>` : ''}</td><td><button class="lesson-plan-title-link" type="button" data-plan-open="${escapeHtml(plan.id)}">${escapeHtml(plan.title)}</button><small>${escapeHtml(plan.description || '')}</small></td><td>${escapeHtml(className(plan))}</td><td>${escapeHtml(subjectName(plan) || '—')}</td><td>${escapeHtml(teacherName(plan) || '—')}</td><td><span class="lesson-plan-status ${statusClass(plan.status)}">${escapeHtml(label(plan.status))}</span></td><td><button class="lesson-plan-row-action" type="button" data-plan-open="${escapeHtml(plan.id)}">View</button>${draft ? `<button data-permission="EDIT_LESSON_PLAN" class="lesson-plan-row-action" type="button" data-plan-edit="${escapeHtml(plan.id)}">Edit</button><button data-permission="DELETE_LESSON_PLAN" class="lesson-plan-row-action danger" type="button" data-plan-delete="${escapeHtml(plan.id)}">Delete</button>` : ''}</td></tr>`;
    }).join('')}${slotRows}</tbody></table></div>`;
  }
  function render() {
    const items = filteredPlans();
    section.hidden = false;
    page.querySelector('[data-module-data-view]').hidden = false;
    page.querySelector('[data-module-empty]').hidden = true;
    if (calendar) {
      calendar.removeAllEvents();
      calendar.addEventSource([...items.map(eventFor), ...timetableEvents()]);
      calendar.updateSize();
    }
    renderList(items);
    page.querySelector('[data-module-table-wrap]').hidden = true;
    page.querySelector('[data-module-pagination]').hidden = true;
  }
  function initCalendar() {
    if (!window.FullCalendar) {
      calendarEl.innerHTML = '<div class="syllabus-plan-empty">Calendar could not load. Refresh the page to try again.</div>';
      return;
    }
    calendar = new FullCalendar.Calendar(calendarEl, {
      initialView: 'timeGridWeek',
      height: 'auto',
      expandRows: false,
      dayMaxEvents: 3,
      nowIndicator: true,
      headerToolbar: false,
      allDaySlot: false,
      eventDisplay: 'block',
      firstDay: 1,
      slotMinTime: '06:00:00',
      slotMaxTime: '22:00:00',
      slotDuration: '00:30:00',
      snapDuration: '00:30:00',
      slotLabelInterval: '01:00:00',
      stickyHeaderDates: true,
      dayHeaderFormat: { weekday: 'short', day: 'numeric' },
      eventTimeFormat: { hour: 'numeric', minute: '2-digit', hour12: true },
      slotLabelFormat: { hour: 'numeric', minute: '2-digit', hour12: true },
      views: { dayGridMonth: { fixedWeekCount: true, showNonCurrentDates: true } },
      dayHeaderContent: lessonPlanDayHeader,
      selectable: window.EllifoPermissions.can('ADD_LESSON_PLAN'),
      selectMirror: true,
      select(info) {
        const selectedEnd = new Date(info.end.getTime() - 1);
        if (localDate(info.start) !== localDate(selectedEnd)) {
          calendar.unselect(); notify('Select a lesson time within one day.', true); return;
        }
        calendar.unselect(); openPlan(null, info.start, null, info.end);
      },
      dateClick(info) {
        if (info.view.type === 'dayGridMonth') {
          calendar.changeView('timeGridDay', info.date);
          return;
        }
        openPlan(null, info.date);
      },
      eventClick(info) { info.jsEvent.preventDefault(); const plan = info.event.extendedProps.plan; if (plan) openDetails(plan); else if (info.event.extendedProps.timetableEntry) openPlan(null, info.event.start, info.event.extendedProps.timetableEntry); },
      eventDrop(info) { saveSchedule(info); },
      eventResize(info) { saveSchedule(info); },
      eventContent(info) {
        const content = document.createElement('div'); content.className = 'lesson-plan-event-content';
        const time = document.createElement('span'); time.className = 'calendar-event-time';
        const plan = info.event.extendedProps.plan; const entry = info.event.extendedProps.timetableEntry;
        time.textContent = plan
          ? eventTime(plan.start_time ? new Date(`1970-01-01T${String(plan.start_time).slice(0, 8)}`) : null, plan.end_time ? new Date(`1970-01-01T${String(plan.end_time).slice(0, 8)}`) : null)
          : (entry ? `${String(entry.start_time || '').slice(0, 5)} – ${String(entry.end_time || '').slice(0, 5)}` : '');
        if (time.textContent) content.append(time);
        const title = document.createElement('strong'); title.textContent = info.event.title;
        content.append(title);
        const meta = document.createElement('small'); meta.textContent = plan ? [subjectName(plan), className(plan), teacherName(plan)].filter(Boolean).join(' · ') : [entry?.Standard?.class_name, entry?.Subject?.name, entry?.period_name].filter(Boolean).join(' · ');
        if (meta.textContent) content.append(meta);
        return { domNodes: [content] };
      },
      eventDidMount(info) {
        const plan = info.event.extendedProps.plan;
        const entry = info.event.extendedProps.timetableEntry;
        info.el.title = plan
          ? `${plan.title || 'Lesson plan'} · ${label(plan.status)}${subjectName(plan) ? ` · ${subjectName(plan)}` : ''}${className(plan) ? ` · ${className(plan)}` : ''}`
          : `${entry?.period_name || entry?.Subject?.name || 'Unplanned timetable slot'} · No lesson plan`;
      },
      datesSet(info) {
        calendarMode = info.view.type === 'dayGridMonth' ? 'month' : info.view.type === 'timeGridDay' ? 'day' : 'week';
        calendarTitle.textContent = info.view.title;
        applyWeekOffColumns();
        document.querySelectorAll('[data-module-calendar-view="day"], [data-module-calendar-view="week"], [data-module-calendar-view="month"]').forEach((button) => {
          const active = button.dataset.moduleCalendarView === calendarMode;
          button.classList.toggle('active', active); button.setAttribute('aria-pressed', String(active));
        });
        loadTimetableSlots();
      },
    });
    calendar.render();
    window.EllifoCalendarLayout?.observe(calendar, calendarEl);
  }
  async function loadOptions() {
    const [classResult, subjectResult, teacherResult] = await Promise.allSettled([
      request('/api/standards/list'), request('/api/subjects/list'), window.EllifoPermissions.can('VIEW_TEACHER') ? request('/api/teachers/list') : Promise.resolve([]),
    ]);
    standards = classResult.status === 'fulfilled' ? rowsFrom(classResult.value) : [];
    subjectOptions = subjectResult.status === 'fulfilled' ? rowsFrom(subjectResult.value) : [];
    teacherOptions = teacherResult.status === 'fulfilled' ? rowsFrom(teacherResult.value).filter((teacher) => !teacher.role || String(teacher.role).toUpperCase() === 'TEACHER') : [];
    populateFilters();
  }
  async function loadTimetableSlots() {
    if (!calendar) return;
    const params = new URLSearchParams({ from: localDate(calendar.view.activeStart), to: localDate(calendar.view.activeEnd), include_cancelled: 'false' });
    const classIds = classFilter.value ? [classFilter.value] : standards.map((standard) => String(standard.id));
    try {
      const results = await Promise.allSettled(classIds.map((id) => request(`/api/timetables/standard/${encodeURIComponent(id)}?${params}`)));
      const seen = new Set();
      timetableEntries = results.filter((result) => result.status === 'fulfilled').flatMap((result) => rowsFrom(result.value)).filter((entry) => {
        if (entry.subject_id == null) return false;
        const key = String(entry.id);
        if (seen.has(key)) return false;
        seen.add(key); return true;
      });
      render();
    } catch (_) { timetableEntries = []; render(); }
  }
  async function saveSchedule(info) {
    const plan = info.event.extendedProps.plan;
    if (String(plan.status || '').toUpperCase() !== 'DRAFT' || plan.timetable_id) {
      info.revert(); notify(plan.timetable_id ? 'Timetable-linked lesson plans stay on their timetable slot.' : 'Only draft lesson plans can be moved.', true); return;
    }
    const start = info.event.start; const end = info.event.end;
    const duration = end ? Math.max(1, Math.round((end - start) / 60000)) : Number(plan.planned_duration_minutes) || null;
    try {
      await request(`/api/lesson-plans/${encodeURIComponent(plan.id)}`, { method: 'PUT', body: JSON.stringify({ planned_date: localDate(start), start_time: info.event.allDay ? null : localTime(start), end_time: !info.event.allDay && end ? localTime(end) : null, planned_duration_minutes: duration }) });
      notify('Lesson plan schedule updated.'); await loadPlans();
    } catch (error) { info.revert(); notify(error.message, true); }
  }
  function openPlan(plan, prefilledDate = null, timetableEntry = null, selectionEnd = null) {
    if (!window.EllifoPermissions.can(plan?.id ? 'EDIT_LESSON_PLAN' : 'ADD_LESSON_PLAN')) return;
    const query = new URLSearchParams();
    if (plan?.id) query.set('id', plan.id);
    else {
      if (prefilledDate) {
        query.set('date', localDate(prefilledDate));
        if (prefilledDate.getHours() || prefilledDate.getMinutes()) {
          const end = selectionEnd || new Date(prefilledDate.getTime() + 30 * 60000);
          query.set('start_time', localTime(prefilledDate).slice(0, 5));
          query.set('end_time', localTime(end).slice(0, 5));
          query.set('planned_duration_minutes', String(Math.max(1, Math.round((end - prefilledDate) / 60000))));
        }
      }
      if (timetableEntry?.standard_id) query.set('standard_id', timetableEntry.standard_id);
      else if (classFilter.value) query.set('standard_id', classFilter.value);
      if (timetableEntry?.subject_id) query.set('subject_id', timetableEntry.subject_id);
      if (timetableEntry?.user_id) query.set('teacher_id', timetableEntry.user_id);
      if (timetableEntry?.id) query.set('timetable_id', timetableEntry.id);
      if (timetableEntry?.period_name) query.set('period_name', timetableEntry.period_name);
      if (timetableEntry?.Standard?.class_name) query.set('class_name', timetableEntry.Standard.class_name);
      if (timetableEntry?.Subject?.name) query.set('subject_name', timetableEntry.Subject.name);
      if (timetableEntry?.User) query.set('teacher_name', [timetableEntry.User.first_name, timetableEntry.User.last_name].filter(Boolean).join(' '));
      if (timetableEntry?.start_time) query.set('start_time', String(timetableEntry.start_time).slice(0, 5));
      if (timetableEntry?.end_time) query.set('end_time', String(timetableEntry.end_time).slice(0, 5));
      if (timetableEntry?.start_time && timetableEntry?.end_time) {
        const start = new Date(`1970-01-01T${timetableEntry.start_time}`);
        const end = new Date(`1970-01-01T${timetableEntry.end_time}`);
        query.set('planned_duration_minutes', Math.max(1, Math.round((end - start) / 60000)));
      }
    }
    query.set('embedded', 'true');
    const frameStatus = planFormDialog.querySelector('[data-lesson-plan-frame-status]');
    if (frameStatus) { frameStatus.textContent = 'Loading lesson plan form…'; frameStatus.hidden = false; }
    planFormFrame.hidden = true;
    planFormFrame.src = `/lesson-plans/form?${query}`;
    planFormDialog.showModal();
  }
  function detailsRow(title, content) { return `<div class="lesson-plan-detail-row"><dt>${escapeHtml(title)}</dt><dd>${content || '—'}</dd></div>`; }
  async function openDetails(plan) {
    try { plan = await request(`/api/lesson-plans/${encodeURIComponent(plan.id)}`); }
    catch (error) { notify(error.message, true); return; }
    activePlan = plan;
    detailDialog.querySelector('[data-module-details-title]').textContent = plan.title || 'Lesson plan';
    const body = detailDialog.querySelector('[data-module-details-body]');
    const items = Array.isArray(plan.items) ? plan.items : [];
    const resources = [...(Array.isArray(plan.attachments) ? plan.attachments : []), ...(Array.isArray(plan.references) ? plan.references : [])];
    const notes = Array.isArray(plan.notes) ? plan.notes : [];
    const topicsMarkup = items.length ? `<section class="lesson-plan-detail-section"><h3>Topics and coverage</h3>${items.map((item) => `<article class="lesson-plan-topic"><div><b>${escapeHtml(item.title)}</b>${item.description ? `<p>${escapeHtml(item.description)}</p>` : ''}</div><span class="lesson-plan-status">${escapeHtml(label(item.coverage_status || 'NOT_STARTED'))}</span><button data-permission="RECORD_LESSON_PLAN_COVERAGE" type="button" class="lesson-plan-row-action" data-coverage-item="${escapeHtml(item.id)}">Record coverage</button></article>`).join('')}</section>` : '';
    const resourcesMarkup = resources.length ? `<section class="lesson-plan-detail-section"><h3>Study references and attachments</h3>${resources.map((item) => `<div class="lesson-plan-resource">${item.url ? `<a href="${escapeHtml(item.url)}" target="_blank" rel="noopener">${escapeHtml(item.title || item.file_name || item.url)}</a>` : `<span>${escapeHtml(item.title || item.file_name || 'Attachment')}</span>`}${item.description ? `<small>${escapeHtml(item.description)}</small>` : ''}</div>`).join('')}</section>` : '';
    const notesMarkup = notes.length ? `<section class="lesson-plan-detail-section"><h3>Notes</h3>${notes.map((item) => `<p class="lesson-plan-note">${escapeHtml(item.content)}</p>`).join('')}</section>` : '';
    body.innerHTML = `<span class="lesson-plan-status ${statusClass(plan.status)}">${escapeHtml(label(plan.status))}</span><dl class="lesson-plan-details-grid">${detailsRow('Date', escapeHtml(plan.planned_date))}${detailsRow('Time', escapeHtml([plan.start_time, plan.end_time].filter(Boolean).map((value) => String(value).slice(0, 5)).join(' – ')))}${detailsRow('Class', escapeHtml(className(plan)))}${detailsRow('Subject', escapeHtml(subjectName(plan)))}${detailsRow('Teacher', escapeHtml(teacherName(plan)))}${detailsRow('Description', escapeHtml(plan.description))}${detailsRow('Learning objectives', escapeHtml(plan.learning_objectives))}${detailsRow('Learning outcomes', escapeHtml(plan.learning_outcomes))}</dl>${topicsMarkup}${resourcesMarkup}${notesMarkup}`;
    const footer = detailDialog.querySelector('.module-details footer');
    const draft = String(plan.status || '').toUpperCase() === 'DRAFT';
    const published = String(plan.status || '').toUpperCase() === 'PUBLISHED';
    footer.innerHTML = `<button type="button" class="btn btn-outline-secondary secondary-button" data-detail-close>Close</button>${draft ? '<button type="button" class="btn btn-outline-secondary secondary-button" data-permission="EDIT_LESSON_PLAN" data-detail-edit>Edit</button><button type="button" class="btn btn-primary primary-button" data-permission="PUBLISH_LESSON_PLAN" data-detail-publish>Publish</button><button type="button" class="btn btn-outline-secondary secondary-button danger" data-permission="DELETE_LESSON_PLAN" data-detail-delete>Delete</button>' : ''}${published ? '<button type="button" class="btn btn-primary primary-button" data-permission="EDIT_LESSON_PLAN" data-detail-complete>Mark complete</button>' : ''}`;
    footer.querySelector('[data-detail-close]').addEventListener('click', () => detailDialog.close());
    footer.querySelector('[data-detail-edit]')?.addEventListener('click', () => { detailDialog.close(); openPlan(plan); });
    footer.querySelector('[data-detail-publish]')?.addEventListener('click', () => changeStatus(plan, 'publish'));
    footer.querySelector('[data-detail-complete]')?.addEventListener('click', () => changeStatus(plan, 'complete'));
    footer.querySelector('[data-detail-delete]')?.addEventListener('click', () => deletePlan(plan));
    body.querySelectorAll('[data-coverage-item]').forEach((button) => button.addEventListener('click', () => openCoverage(plan, items.find((item) => String(item.id) === button.dataset.coverageItem))));
    detailDialog.showModal();
  }
  function openCoverage(plan, item) {
    if (!coverageForm || !item) return;
    coverageTarget = { plan, item };
    coverageDialog.querySelector('[data-module-coverage-title]').textContent = `Record coverage · ${item.title || 'Topic'}`;
    coverageForm.elements.namedItem('coverage_status').value = item.coverage_status || 'NOT_STARTED';
    coverageForm.elements.namedItem('covered_minutes').value = item.covered_minutes ?? '';
    coverageForm.elements.namedItem('coverage_notes').value = item.coverage_notes || '';
    coverageForm.querySelector('[data-module-coverage-error]').hidden = true;
    coverageDialog.showModal();
  }
  async function changeStatus(plan, action) {
    try { await request(`/api/lesson-plans/${encodeURIComponent(plan.id)}/${action}`, { method: 'POST' }); detailDialog.close(); notify(action === 'publish' ? 'Lesson plan published.' : 'Lesson plan marked complete.'); await loadPlans(); }
    catch (error) { notify(error.message, true); }
  }
  async function deletePlan(plan) {
    if (!window.confirm(`Delete lesson plan “${plan.title}”?`)) return;
    try { await request(`/api/lesson-plans/${encodeURIComponent(plan.id)}`, { method: 'DELETE' }); detailDialog.close(); notify('Lesson plan deleted.'); await loadPlans(); }
    catch (error) { notify(error.message, true); }
  }
  async function loadPlans() {
    loading.hidden = false;
    try {
      plans = [];
      for (let pageNumber = 1; pageNumber <= 100; pageNumber += 1) {
        const result = await request(`/api/lesson-plans/list?page=${pageNumber}&limit=100`);
        const batch = Array.isArray(result) ? result : Array.isArray(result?.content) ? result.content : Array.isArray(result?.items) ? result.items : [];
        plans.push(...batch);
        if (batch.length < 100) break;
      }
      populateFilters(); render();
    } catch (error) { notify(error.message, true); }
    finally { loading.hidden = true; }
  }

  initCalendar();
  const add = page.querySelector('[data-module-add]');
  add.hidden = false; add.textContent = 'Add lesson plan'; add.addEventListener('click', () => openPlan());
  page.querySelectorAll('[data-module-refresh]').forEach((button) => button.addEventListener('click', loadPlans));
  detailDialog.querySelector('[data-module-details-close]')?.addEventListener('click', () => detailDialog.close());
  detailDialog.querySelector('[data-module-details-dismiss]')?.addEventListener('click', () => detailDialog.close());  document.querySelectorAll('[data-module-calendar-view]').forEach((button) => button.addEventListener('click', () => {
    const mode = button.dataset.moduleCalendarView;
    if (mode === 'list') {
      viewMode = 'list'; calendarEl.hidden = true; listEl.hidden = false;
      section.querySelector('[data-lesson-plan-calendar-navigation]').hidden = true;
    } else if (mode === 'calendar') {
      viewMode = 'calendar'; calendarEl.hidden = false; listEl.hidden = true;
      section.querySelector('[data-lesson-plan-calendar-navigation]').hidden = false;
    } else {
      viewMode = 'calendar'; calendarEl.hidden = false; listEl.hidden = true;
      section.querySelector('[data-lesson-plan-calendar-navigation]').hidden = false;
      calendarMode = mode; calendar?.changeView({ day: 'timeGridDay', week: 'timeGridWeek', month: 'dayGridMonth' }[mode]);
    }
    document.querySelectorAll('[data-module-calendar-view="calendar"], [data-module-calendar-view="list"]').forEach((item) => { const active = item.dataset.moduleCalendarView === viewMode; item.classList.toggle('active', active); item.setAttribute('aria-pressed', String(active)); });
    if (mode === 'day' || mode === 'week' || mode === 'month') document.querySelectorAll('[data-module-calendar-view="day"], [data-module-calendar-view="week"], [data-module-calendar-view="month"]').forEach((item) => { const active = item === button; item.classList.toggle('active', active); item.setAttribute('aria-pressed', String(active)); });
    calendar?.updateSize();
  }));
  planFormFrame?.addEventListener('load', () => {
    if (!planFormDialog.open || planFormFrame.getAttribute('src') === 'about:blank') return;
    const status = planFormDialog.querySelector('[data-lesson-plan-frame-status]');
    const form = planFormFrame.contentDocument?.querySelector('[data-plan-form]');
    planFormFrame.hidden = !form;
    if (!status) return;
    status.hidden = Boolean(form);
    if (!form) {
      status.textContent = 'The lesson plan form could not load. ';
      const retry = document.createElement('button'); retry.type = 'button'; retry.className = 'btn secondary-button'; retry.textContent = 'Retry';
      retry.addEventListener('click', () => { status.textContent = 'Loading lesson plan form…'; planFormFrame.contentWindow.location.reload(); });
      const link = document.createElement('a'); link.href = planFormFrame.src.replace(/([?&])embedded=true(&|$)/, '$1').replace(/[?&]$/, ''); link.textContent = 'Open full page';
      status.append(retry, document.createTextNode(' '), link);
    }
  });
  planFormDialog?.querySelector('[data-lesson-plan-form-close]')?.addEventListener('click', () => planFormDialog.close());
  planFormDialog?.addEventListener('close', () => {
    planFormFrame.src = 'about:blank';
    planFormDialog.querySelector('[data-lesson-plan-form-close]').hidden = false;
  });
  window.addEventListener('message', (event) => {
    if (event.origin !== window.location.origin || event.source !== planFormFrame?.contentWindow) return;
    if (event.data?.type === 'lesson-plan-library-state') {
      planFormDialog.querySelector('[data-lesson-plan-form-close]').hidden = event.data.open === true;
    }
    if (event.data?.type === 'lesson-plan-saved') { planFormDialog.close(); notify('Lesson plan saved.'); loadPlans(); }
    if (event.data?.type === 'lesson-plan-close') planFormDialog.close();
  });
  coverageDialog?.querySelector('[data-module-coverage-close]')?.addEventListener('click', () => coverageDialog.close());
  coverageForm?.querySelector('[data-module-coverage-cancel]')?.addEventListener('click', () => coverageDialog.close());
  coverageForm?.addEventListener('submit', async (event) => {
    event.preventDefault(); if (!coverageTarget) return;
    const save = coverageForm.querySelector('[data-module-coverage-save]'); const errorBox = coverageForm.querySelector('[data-module-coverage-error]'); save.disabled = true;
    try {
      const values = Object.fromEntries(new FormData(coverageForm).entries());
      values.covered_minutes = values.covered_minutes ? Number(values.covered_minutes) : null;
      await request(`/api/lesson-plans/${encodeURIComponent(coverageTarget.plan.id)}/items/${encodeURIComponent(coverageTarget.item.id)}/coverage`, { method: 'POST', body: JSON.stringify(values) });
      const targetPlan = coverageTarget.plan;
      coverageDialog.close();
      if (detailDialog.open) detailDialog.close();
      notify('Lesson coverage recorded.'); await loadPlans(); await openDetails(targetPlan);
    } catch (error) { errorBox.textContent = error.message; errorBox.hidden = false; }
    finally { save.disabled = false; }
  });
  section.querySelector('[data-lesson-plan-today]').addEventListener('click', () => calendar?.today());
  section.querySelector('[data-lesson-plan-previous]').addEventListener('click', () => calendar?.prev());
  section.querySelector('[data-lesson-plan-next]').addEventListener('click', () => calendar?.next());
  [subjectFilter, teacherFilter, statusFilter].forEach((select) => select.addEventListener('change', render));
  classFilter.addEventListener('change', () => { render(); loadTimetableSlots(); });
  page.querySelector('[data-module-search]')?.addEventListener('input', (event) => { search = event.target.value.trim().toLowerCase(); render(); });
  listEl.addEventListener('click', (event) => {
    const timetableButton = event.target.closest('[data-plan-timetable]');
    if (timetableButton) {
      const entry = timetableEntries.find((row) => String(row.id) === timetableButton.dataset.planTimetable);
      if (entry) openPlan(null, new Date(`${timetableButton.dataset.timetableDate}T${String(entry.start_time || '09:00').slice(0, 8)}`), entry);
      return;
    }
    const target = event.target.closest('[data-plan-open], [data-plan-edit], [data-plan-delete]'); if (!target) return;
    const plan = plans.find((item) => String(item.id) === (target.dataset.planOpen || target.dataset.planEdit || target.dataset.planDelete));
    if (!plan) return;
    if (target.hasAttribute('data-plan-edit')) openPlan(plan); else if (target.hasAttribute('data-plan-delete')) deletePlan(plan); else openDetails(plan);
  });
  loadOptions().then(async () => { await loadPlans(); await loadTimetableSlots(); }).catch((error) => notify(error.message, true));
  request('/configs/type/weekday_config').then((result) => {
    const configured = result?.data?.config_data?.week_off_days || result?.config_data?.week_off_days;
    if (Array.isArray(configured) && configured.length) {
      weekOffDays = configured.map((day) => String(day).toUpperCase());
      calendar?.rerenderDates();
      applyWeekOffColumns();
    }
  }).catch(() => {});
  if (new URLSearchParams(window.location.search).get('saved') === '1') {
    notify('Lesson plan saved.');
    window.history.replaceState({}, '', '/lesson-plans');
  }
})();
