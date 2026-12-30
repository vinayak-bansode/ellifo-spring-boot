(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;

  const $ = (selector) => page.querySelector(selector);
  const head = $('[data-module-head]');
  const body = $('[data-module-body]');
  const loading = $('[data-module-loading]');
  const empty = $('[data-module-empty]');
  const emptyTitle = $('[data-module-empty-title]');
  const emptyCopy = $('[data-module-empty-copy]');
  const tableWrap = $('[data-module-table-wrap]');
  const pagination = $('[data-module-pagination]');
  const calendar = $('[data-module-calendar]');
  const calendarGrid = $('[data-module-calendar-grid]');
  const calendarTitle = $('[data-module-calendar-title]');
  const calendarButtons = [...document.querySelectorAll('[data-assessment-view]')];
  const calendarModeButtons = [...page.querySelectorAll('[data-module-calendar-mode]')];
  const calendarControls = $('[data-module-calendar-controls]');
  const classFilter = $('[data-module-class-filter]');
  const subjectFilter = $('[data-module-subject-filter]');
  const search = $('[data-module-search]');
  const pageSize = $('[data-module-page-size]');
  const pageSizeControl = pageSize?.closest('.module-page-size');
  const exportButton = $('[data-module-export]');
  const pageSummary = $('[data-module-page-summary]');
  const pageLabel = $('[data-module-page-label]');
  const previousButton = $('[data-module-previous]');
  const nextButton = $('[data-module-next]');
  const feedback = $('[data-module-feedback]');
  const dialog = document.querySelector('[data-module-dialog]');
  const form = dialog?.querySelector('[data-module-form]');
  const addButton = $('[data-module-add]');

  let exams = [];
  let editingId = null;
  let calendarInstance = null;
  let currentView = 'calendar';
  let currentPage = 1;

  async function request(url, options = {}) {
    const response = await fetch(url, {
      credentials: 'same-origin',
      headers: {
        Accept: 'application/json',
        ...(options.body ? { 'Content-Type': 'application/json' } : {}),
      },
      ...options,
    });
    const result = await response.json().catch(() => null);
    if (!response.ok || result?.success === false) {
      throw new Error(result?.message || `Request failed (${response.status}).`);
    }
    return result?.data ?? result;
  }

  function notify(message, isError = false) {
    if (typeof window.showToast === 'function') {
      window.showToast(message, isError ? 'error' : 'success');
      return;
    }
    feedback.textContent = message;
    feedback.classList.toggle('error', isError);
    feedback.hidden = false;
  }

  function readable(value) {
    return String(value ?? '—').replaceAll('_', ' ');
  }

  function dateValue(value) {
    return String(value ?? '').slice(0, 10);
  }

  function dateLabel(value) {
    const date = dateValue(value);
    const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(date);
    if (!match) return '—';
    return new Intl.DateTimeFormat(undefined, {
      month: 'short',
      day: 'numeric',
      year: 'numeric',
    }).format(new Date(Number(match[1]), Number(match[2]) - 1, Number(match[3])));
  }

  function shiftDate(value, amount) {
    const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(dateValue(value));
    if (!match) return dateValue(value);
    const date = new Date(Number(match[1]), Number(match[2]) - 1, Number(match[3]));
    date.setDate(date.getDate() + amount);
    return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;
  }

  function examStatusKind(exam) {
    const status = String(exam.status ?? '').toLowerCase();
    if (status.includes('draft')) return 'draft';
    if (status.includes('complete')) return 'completed';
    if (status.includes('publish')) return 'published';
    return 'active';
  }

  function syncFilters() {
    const selectedClass = classFilter.value;
    const classOptions = new Map();
    exams.forEach((exam) => {
      if (exam.standard_id != null) {
        classOptions.set(String(exam.standard_id), exam.standard_name || `Class ${exam.standard_id}`);
      }
    });
    classFilter.replaceChildren(new Option('All classes', ''));
    [...classOptions.entries()]
      .sort((a, b) => a[1].localeCompare(b[1]))
      .forEach(([id, name]) => classFilter.add(new Option(name, id)));
    classFilter.value = classOptions.has(selectedClass) ? selectedClass : '';

    const selectedSubject = subjectFilter.value;
    const subjectOptions = new Map();
    exams
      .filter((exam) => classFilter.value && String(exam.standard_id) === classFilter.value)
      .forEach((exam) => {
        if (exam.subject_id != null) {
          subjectOptions.set(String(exam.subject_id), exam.subject_name || `Subject ${exam.subject_id}`);
        }
      });
    subjectFilter.replaceChildren(
      new Option(classFilter.value ? 'All subjects' : 'Select a class first', ''),
    );
    [...subjectOptions.entries()]
      .sort((a, b) => a[1].localeCompare(b[1]))
      .forEach(([id, name]) => subjectFilter.add(new Option(name, id)));
    subjectFilter.disabled = !classFilter.value;
    subjectFilter.value = subjectOptions.has(selectedSubject) ? selectedSubject : '';
    calendarControls.hidden = false;
  }

  function visibleExams() {
    const query = search.value.trim().toLocaleLowerCase();
    return exams.filter((exam) => {
      if (classFilter.value && String(exam.standard_id) !== classFilter.value) return false;
      if (subjectFilter.value && String(exam.subject_id) !== subjectFilter.value) return false;
      const content = [
        exam.title,
        exam.exam_code,
        exam.exam_type,
        exam.standard_name,
        exam.subject_name,
        exam.status,
      ].join(' ').toLocaleLowerCase();
      return !query || content.includes(query);
    });
  }

  async function editExam(item) {
    if (!form || !dialog) return;
    editingId = item?.id ?? null;
    form.reset();
    if (item) {
      for (const key of [
        'standard_id', 'subject_id', 'title', 'exam_code',
        'exam_type', 'description', 'max_marks', 'start_date', 'end_date',
        'result_publish_date', 'status',
      ]) {
        const input = form.elements.namedItem(key);
        if (input) input.value = item[key] ?? '';
      }
    }
    form.querySelector('[data-module-dialog-error]').hidden = true;
    dialog.querySelector('[data-module-dialog-title]').textContent = item ? 'Edit exam' : 'Add exam';
    dialog.showModal();
    const save = form.querySelector('[data-module-dialog-save]');
    save.textContent = item ? 'Save changes' : 'Create exam';
    const selectionError = dialog.querySelector('[data-module-dialog-error]');
    selectionError.hidden = true;
    save.disabled = true;
    try {
      await window.EllifoAcademicSelections.prepare(form, item || {});
      save.disabled = false;
    } catch (error) {
      selectionError.textContent = error.message;
      selectionError.hidden = false;
    }
  }

  async function publishExam(item, button) {
    if (!window.confirm(`Publish results for “${item.title}”?`)) return;
    button.disabled = true;
    try {
      await request(`/api/exams/${encodeURIComponent(item.id)}/publish-results`, { method: 'POST' });
      notify('Exam results published.');
      await loadExams();
    } catch (error) {
      notify(error.message, true);
    } finally {
      button.disabled = false;
    }
  }

  async function deleteExam(item, button) {
    if (!window.confirm(`Delete exam “${item.title}”? This cannot be undone.`)) return;
    button.disabled = true;
    try {
      await request(`/api/exams/${encodeURIComponent(item.id)}`, { method: 'DELETE' });
      notify('Exam deleted.');
      await loadExams();
    } catch (error) {
      notify(error.message, true);
    } finally {
      button.disabled = false;
    }
  }

  function renderRows(items) {
    const perPage = Math.max(1, Number(pageSize.value) || 10);
    const pageCount = Math.max(1, Math.ceil(items.length / perPage));
    currentPage = Math.min(currentPage, pageCount);
    const start = (currentPage - 1) * perPage;
    const pageItems = items.slice(start, start + perPage);
    head.innerHTML = '<tr><th>Exam</th><th>Class</th><th>Subject</th><th>Type</th><th>Dates</th><th>Max marks</th><th>Status</th><th>Actions</th></tr>';
    body.replaceChildren();
    pageItems.forEach((item) => {
      const row = document.createElement('tr');
      const examCell = document.createElement('td');
      examCell.className = 'exam-title-cell';
      const title = document.createElement('button');
      title.type = 'button';
      title.className = 'exam-title-link';
      title.textContent = item.title || 'Untitled exam';
      title.addEventListener('click', () => editExam(item));
      examCell.append(title);
      if (item.exam_code) {
        const code = document.createElement('small');
        code.textContent = item.exam_code;
        examCell.append(code);
      }
      row.append(examCell);
      [
        item.standard_name || item.standard_id || '—',
        item.subject_name || item.subject_id || '—',
        readable(item.exam_type),
        `${dateLabel(item.start_date)} – ${dateLabel(item.end_date)}`,
        item.max_marks ?? '—',
      ].forEach((value) => {
        const cell = document.createElement('td');
        cell.textContent = value;
        row.append(cell);
      });
      const statusCell = document.createElement('td');
      const status = document.createElement('span');
      status.className = `exam-status ${examStatusKind(item)}`;
      status.textContent = readable(item.status);
      statusCell.append(status);
      row.append(statusCell);
      const actions = document.createElement('td');
      const actionGroup = document.createElement('div');
      actionGroup.className = 'module-row-actions exam-row-actions';
      const edit = document.createElement('button'); window.EllifoPermissions.guard(edit, 'EDIT_EXAM');
      edit.type = 'button';
      edit.className = 'exam-icon-action';
      edit.title = 'Edit exam';
      edit.setAttribute('aria-label', 'Edit exam');
      edit.innerHTML = '<i class="iconsax icon-edit-copy" aria-hidden="true"></i>';
      edit.addEventListener('click', () => editExam(item));
      const results = document.createElement('a'); window.EllifoPermissions.guard(results, 'VIEW_EXAM_RESULT');
      results.className = 'exam-icon-action';
      results.href = `/exams/${encodeURIComponent(item.id)}/results`;
      results.title = window.EllifoPermissions.restricted ? 'View my results' : 'Enter student results';
      results.setAttribute('aria-label', results.title);
      results.innerHTML = '<i class="iconsax icon-document-text-copy" aria-hidden="true"></i>';
      const publish = document.createElement('button'); window.EllifoPermissions.guard(publish, 'EDIT_EXAM');
      publish.type = 'button';
      publish.className = 'exam-icon-action';
      publish.title = 'Publish results';
      publish.setAttribute('aria-label', 'Publish results');
      publish.innerHTML = '<i class="iconsax icon-send-copy" aria-hidden="true"></i>';
      publish.addEventListener('click', () => publishExam(item, publish));
      const remove = document.createElement('button'); window.EllifoPermissions.guard(remove, 'DELETE_EXAM');
      remove.type = 'button';
      remove.className = 'exam-icon-action danger';
      remove.title = 'Delete exam';
      remove.setAttribute('aria-label', 'Delete exam');
      remove.innerHTML = '<i class="iconsax icon-trash-copy" aria-hidden="true"></i>';
      remove.addEventListener('click', () => deleteExam(item, remove));
      actionGroup.append(edit, results, publish, remove);
      actions.append(actionGroup);
      row.append(actions);
      body.append(row);
    });
    pageSummary.textContent = items.length
      ? `Showing ${start + 1}–${Math.min(start + perPage, items.length)} of ${items.length} exams`
      : 'No exams match these filters';
    pageLabel.textContent = `Page ${currentPage} of ${pageCount}`;
    previousButton.disabled = currentPage <= 1;
    nextButton.disabled = currentPage >= pageCount;
  }

  function examEvents(items) {
    return items.flatMap((exam) => {
      const start = dateValue(exam.start_date);
      if (!/^\d{4}-\d{2}-\d{2}$/.test(start)) return [];
      return [{
        id: String(exam.id),
        title: exam.title || 'Exam',
        start,
        allDay: true,
        extendedProps: { exam, kind: examStatusKind(exam) },
      }];
    });
  }

  function eventContent(info) {
    const exam = info.event.extendedProps.exam;
    const card = document.createElement('div');
    card.className = `exam-calendar-card ${info.event.extendedProps.kind}`;
    card.title = [
      exam.title || 'Exam',
      `Dates: ${dateLabel(exam.start_date)} – ${dateLabel(exam.end_date || exam.start_date)}`,
      `Class: ${exam.standard_name || '—'}`,
      `Subject: ${exam.subject_name || '—'}`,
      `Type: ${readable(exam.exam_type)}`,
      `Maximum marks: ${exam.max_marks ?? '—'}`,
      `Status: ${readable(exam.status)}`,
      exam.description || '',
    ].filter(Boolean).join('\n');
    const top = document.createElement('div');
    top.className = 'exam-calendar-card-top';
    const type = document.createElement('span');
    type.className = 'exam-calendar-time';
    type.textContent = readable(exam.exam_type);
    top.append(type);
    const status = document.createElement('span');
    status.className = 'exam-calendar-class';
    status.textContent = readable(exam.status);
    top.append(status);
    const actions = document.createElement('div');
    actions.className = 'exam-calendar-actions';
    const edit = document.createElement('button'); window.EllifoPermissions.guard(edit, 'EDIT_EXAM');
    edit.type = 'button';
    edit.className = 'exam-calendar-action';
    edit.title = `Edit ${exam.title || 'exam'}`;
    edit.setAttribute('aria-label', edit.title);
    edit.innerHTML = '<i class="iconsax icon-edit-copy" aria-hidden="true"></i>';
    edit.addEventListener('click', (event) => {
      event.preventDefault();
      event.stopPropagation();
      editExam(exam);
    });
    const remove = document.createElement('button'); window.EllifoPermissions.guard(remove, 'DELETE_EXAM');
    remove.type = 'button';
    remove.className = 'exam-calendar-action danger';
    remove.title = `Delete ${exam.title || 'exam'}`;
    remove.setAttribute('aria-label', remove.title);
    remove.innerHTML = '<i class="iconsax icon-trash-copy" aria-hidden="true"></i>';
    remove.addEventListener('click', (event) => {
      event.preventDefault();
      event.stopPropagation();
      deleteExam(exam, remove);
    });
    actions.append(edit, remove);
    top.append(actions);
    const title = document.createElement('span');
    title.className = 'exam-calendar-title';
    title.textContent = info.event.title;
    card.append(top, title);
    if (exam.standard_name || exam.subject_name) {
      const context = document.createElement('small');
      context.className = 'exam-calendar-context';
      context.textContent = [exam.standard_name, exam.subject_name].filter(Boolean).join(' · ');
      card.append(context);
    }
    return { domNodes: [card] };
  }

  function syncCalendar(items) {
    const showCalendar = currentView === 'calendar';
    const hasItems = items.length > 0;
    calendar.hidden = !showCalendar;
    tableWrap.hidden = showCalendar || !hasItems;
    pagination.hidden = showCalendar || !hasItems;
    pageSizeControl.hidden = showCalendar;
    exportButton.hidden = showCalendar;
    empty.hidden = showCalendar || hasItems;
    calendarButtons.forEach((button) => {
      const active = button.dataset.assessmentView === currentView;
      button.classList.toggle('active', active);
      button.setAttribute('aria-pressed', String(active));
    });
    if (!showCalendar) return;
    if (!window.FullCalendar?.Calendar) {
      notify('The exam calendar could not load. Refresh the page to try again.', true);
      return;
    }
    const events = examEvents(items);
    if (!calendarInstance) {
      calendarInstance = new window.FullCalendar.Calendar(calendarGrid, {
        initialView: 'dayGridMonth',
        headerToolbar: false,
        height: 'auto',
        dayMaxEvents: true,
        editable: true,
        eventDurationEditable: false,
        eventContent,
        events,
        eventClick: (info) => {
          info.jsEvent.preventDefault();
          window.location.assign(`/exams/${encodeURIComponent(info.event.id)}/results`);
        },
        eventDrop: async (info) => {
          const exam = info.event.extendedProps.exam;
          const movedDays = Number(info.delta?.days) || 0;
          const start = shiftDate(dateValue(exam.start_date), movedDays);
          const end = shiftDate(dateValue(exam.end_date || exam.start_date), movedDays);
          try {
            await request(`/api/exams/${encodeURIComponent(exam.id)}`, {
              method: 'PUT',
              body: JSON.stringify({
                standard_id: exam.standard_id,
                subject_id: exam.subject_id,
                title: exam.title,
                exam_code: exam.exam_code,
                exam_type: exam.exam_type,
                description: exam.description,
                max_marks: exam.max_marks,
                start_date: start,
                end_date: end,
                result_publish_date: exam.result_publish_date,
                status: exam.status,
              }),
            });
            notify('Exam dates updated.');
            await loadExams();
          } catch (error) {
            info.revert();
            notify(error.message || 'Could not move this exam.', true);
          }
        },
        datesSet: (info) => {
          calendarTitle.textContent = info.view.title;
          const activeMode = info.view.type === 'timeGridDay'
            ? 'day'
            : info.view.type === 'timeGridWeek' ? 'week' : 'month';
          calendarModeButtons.forEach((button) => {
            const active = button.dataset.moduleCalendarMode === activeMode;
            button.classList.toggle('active', active);
            button.setAttribute('aria-pressed', String(active));
          });
        },
      });
      calendarInstance.render();
      window.EllifoCalendarLayout?.observe(calendarInstance, calendarGrid);
    } else {
      calendarInstance.removeAllEvents();
      calendarInstance.addEventSource(events);
      calendarInstance.updateSize();
    }
  }

  function render() {
    // FullCalendar must measure a visible host; initializing under the hidden
    // data view collapses its header and day columns until a hard refresh.
    page.querySelector('[data-module-data-view]').hidden = false;
    const items = visibleExams();
    renderRows(items);
    syncCalendar(items);
    requestAnimationFrame(() => calendarInstance?.updateSize());
  }

  async function loadExams() {
    loading.hidden = false;
    feedback.hidden = true;
    try {
      const data = await request('/api/exams/list');
      exams = Array.isArray(data) ? data : [];
      syncFilters();
      render();
    } catch (error) {
      notify(error.message, true);
      tableWrap.hidden = true;
      calendar.hidden = true;
      empty.hidden = false;
      page.querySelector('[data-module-data-view]').hidden = false;
    } finally {
      loading.hidden = true;
    }
  }

  function exportExams(items) {
    if (!items.length) return;
    const columns = ['Exam', 'Code', 'Class', 'Subject', 'Type', 'Start date', 'End date', 'Max marks', 'Status'];
    const escapeCell = (value) => `"${String(value ?? '').replaceAll('"', '""')}"`;
    const lines = [columns, ...items.map((exam) => [
      exam.title, exam.exam_code, exam.standard_name || exam.standard_id,
      exam.subject_name || exam.subject_id, exam.exam_type, exam.start_date,
      exam.end_date, exam.max_marks, exam.status,
    ])].map((row) => row.map(escapeCell).join(',')).join('\r\n');
    const blob = new Blob([`\ufeff${lines}`], { type: 'text/csv;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = 'exams.csv';
    document.body.append(link);
    link.click();
    link.remove();
    URL.revokeObjectURL(url);
  }

  form?.addEventListener('submit', async (event) => {
    event.preventDefault();
    if (form.querySelector('[data-module-dialog-save]').disabled || !form.reportValidity()) return;
    const save = form.querySelector('[data-module-dialog-save]');
    const errorBox = form.querySelector('[data-module-dialog-error]');
    save.disabled = true;
    errorBox.hidden = true;
    try {
      const values = Object.fromEntries(new FormData(form).entries());
      for (const key of ['standard_id', 'subject_id']) {
        values[key] = values[key] ? Number(values[key]) : null;
      }
      values.max_marks = values.max_marks ? Number(values.max_marks) : null;
      const editing = editingId != null;
      await request(editing ? `/api/exams/${encodeURIComponent(editingId)}` : '/api/exams/create', {
        method: editing ? 'PUT' : 'POST',
        body: JSON.stringify(values),
      });
      dialog.close();
      notify(editing ? 'Exam updated.' : 'Exam created.');
      await loadExams();
    } catch (error) {
      errorBox.textContent = error.message;
      errorBox.hidden = false;
    } finally {
      save.disabled = false;
    }
  });

  addButton.hidden = false;
  addButton.textContent = 'Create exam';
  addButton.addEventListener('click', () => editExam());
  document.querySelector('[data-module-refresh]')?.addEventListener('click', loadExams);
  dialog?.querySelector('[data-module-dialog-close]')?.addEventListener('click', () => dialog.close());
  dialog?.querySelector('[data-module-dialog-cancel]')?.addEventListener('click', () => dialog.close());
  previousButton.addEventListener('click', () => { currentPage = Math.max(1, currentPage - 1); render(); });
  nextButton.addEventListener('click', () => { currentPage += 1; render(); });
  pageSize.addEventListener('change', () => { currentPage = 1; render(); });
  search.addEventListener('input', () => { currentPage = 1; render(); });
  classFilter.addEventListener('change', () => { currentPage = 1; syncFilters(); render(); });
  subjectFilter.addEventListener('change', () => { currentPage = 1; render(); });
  exportButton.addEventListener('click', () => exportExams(visibleExams()));
  calendarButtons.forEach((button) => {
    button.addEventListener('click', () => {
      currentView = button.dataset.assessmentView;
      render();
      calendarInstance?.updateSize();
    });
  });
  calendarModeButtons.forEach((button) => {
    button.addEventListener('click', () => {
      const mode = button.dataset.moduleCalendarMode;
      const view = mode === 'day' ? 'timeGridDay' : mode === 'week' ? 'timeGridWeek' : 'dayGridMonth';
      calendarInstance?.changeView(view);
    });
  });
  $('[data-module-calendar-today]').addEventListener('click', () => calendarInstance?.today());
  $('[data-module-calendar-previous]').addEventListener('click', () => calendarInstance?.prev());
  $('[data-module-calendar-next]').addEventListener('click', () => calendarInstance?.next());

  loadExams();
})();
