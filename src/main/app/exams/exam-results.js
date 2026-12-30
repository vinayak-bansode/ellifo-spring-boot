(() => {
  const root = document.querySelector('[data-exam-result-entry]');
  if (!root) return;

  const examId = root.dataset.examId;
  const $ = (selector) => root.querySelector(selector);
  const title = $('[data-exam-result-title]');
  const description = $('[data-exam-result-description]');
  const meta = $('[data-exam-result-meta]');
  const summary = $('[data-exam-result-summary]');
  const search = $('[data-exam-result-search]');
  const rowsRoot = $('[data-exam-result-rows]');
  const tableWrap = $('[data-exam-result-table-wrap]');
  const empty = $('[data-exam-result-empty]');
  const loading = $('[data-exam-result-loading]');
  const feedback = $('[data-exam-result-feedback]');
  const saveButton = $('[data-exam-result-save]');
  const calculateButton = $('[data-exam-result-calculate]');
  const saveHint = $('[data-exam-result-save-hint]');

  let exam = null;
  let students = [];
  let resultByStudent = new Map();
  let drafts = new Map();

  async function request(path, options = {}) {
    const headers = new Headers(options.headers || {});
    headers.set('Accept', 'application/json');
    if (options.body) headers.set('Content-Type', 'application/json');
    const response = await fetch(`/api${path}`, {
      credentials: 'same-origin',
      ...options,
      headers,
    });
    const payload = await response.json().catch(() => ({}));
    if (!response.ok || payload.success === false) {
      throw new Error(payload.message || `Request failed (${response.status}).`);
    }
    return payload.data ?? payload;
  }

  function notify(message, isError = false) {
    if (typeof window.showToast === 'function') {
      window.showToast(message, isError ? 'error' : 'success');
      return;
    }
    feedback.textContent = message;
    feedback.hidden = false;
  }

  function rowsFrom(value) {
    if (Array.isArray(value)) return value;
    for (const key of ['items', 'rows', 'content', 'results']) {
      if (Array.isArray(value?.[key])) return value[key];
    }
    return [];
  }

  function studentName(student) {
    return [student.first_name, student.middle_name, student.last_name]
      .filter(Boolean)
      .join(' ') || `Student ${student.id}`;
  }

  function dateLabel(value) {
    const match = /^(\d{4})-(\d{2})-(\d{2})/.exec(String(value ?? ''));
    if (!match) return '—';
    return new Intl.DateTimeFormat(undefined, {
      month: 'short', day: 'numeric', year: 'numeric',
    }).format(new Date(Number(match[1]), Number(match[2]) - 1, Number(match[3])));
  }

  function examMeta() {
    meta.replaceChildren();
    [
      ['Class', exam.standard_name || '—'],
      ['Subject', exam.subject_name || '—'],
      ['Exam type', String(exam.exam_type || '—').replaceAll('_', ' ')],
      ['Exam dates', `${dateLabel(exam.start_date)} – ${dateLabel(exam.end_date)}`],
      ['Maximum marks', exam.max_marks ?? '—'],
    ].forEach(([label, value]) => {
      const item = document.createElement('div');
      const caption = document.createElement('span');
      caption.textContent = label;
      const content = document.createElement('strong');
      content.textContent = value;
      item.append(caption, content);
      meta.append(item);
    });
    meta.hidden = false;
  }

  function gradeFor(marks, maximum) {
    const percentage = maximum > 0 ? (marks * 100) / maximum : 0;
    const grade = percentage >= 90 ? 'A'
      : percentage >= 75 ? 'B'
        : percentage >= 60 ? 'C'
          : percentage >= 40 ? 'D' : 'F';
    return { grade, percentage };
  }

  function entered(result) {
    return Boolean(result && (result.is_absent || result.marks != null));
  }

  function renderSummary() {
    const enteredCount = students.filter((student) => {
      const draft = drafts.get(Number(student.id));
      return draft ? (draft.isAbsent || draft.marks !== '') : entered(resultByStudent.get(student.id));
    }).length;
    const values = [
      ['Students in class', students.length, 'total'],
      ['Results entered', enteredCount, 'entered'],
      ['Waiting for marks', Math.max(0, students.length - enteredCount), 'pending'],
    ];
    summary.replaceChildren();
    values.forEach(([label, value, type]) => {
      const card = document.createElement('article');
      card.className = `exam-result-stat ${type}`;
      const number = document.createElement('strong');
      number.textContent = String(value);
      const caption = document.createElement('span');
      caption.textContent = label;
      card.append(number, caption);
      summary.append(card);
    });
  }

  function renderRows() {
    const query = search.value.trim().toLocaleLowerCase();
    const filtered = students.filter((student) =>
      `${studentName(student)} ${student.roll_number ?? ''}`.toLocaleLowerCase().includes(query));
    rowsRoot.replaceChildren();
    filtered.forEach((student, index) => {
      const result = resultByStudent.get(Number(student.id));
      const draft = drafts.get(Number(student.id)) || {
        marks: result?.marks == null ? '' : String(result.marks),
        isAbsent: Boolean(result?.is_absent),
        comment: result?.comment ?? '',
        dirty: false,
      };
      const row = document.createElement('tr');
      row.dataset.studentId = String(student.id);
      row.classList.toggle('changed', draft.dirty);
      const number = document.createElement('td');
      number.className = 'exam-results-number';
      number.textContent = String(index + 1);
      const nameCell = document.createElement('td');
      nameCell.className = 'exam-result-student';
      const name = document.createElement('strong');
      name.textContent = studentName(student);
      nameCell.append(name);
      if (student.section) {
        const section = document.createElement('small');
        section.textContent = `Section ${student.section}`;
        nameCell.append(section);
      }
      const roll = document.createElement('td');
      roll.className = 'exam-result-roll';
      roll.textContent = student.roll_number || '—';
      const marksCell = document.createElement('td');
      marksCell.className = 'exam-result-marks';
      const marks = document.createElement('input');
      marks.type = 'number';
      marks.min = '0';
      marks.max = String(exam.max_marks);
      marks.step = '0.01';
      marks.inputMode = 'decimal';
      marks.setAttribute('aria-label', `Marks for ${studentName(student)}`);
      marks.placeholder = `out of ${exam.max_marks}`;
      marks.value = draft.marks;
      marks.disabled = draft.isAbsent;
      marksCell.append(marks);
      const absentCell = document.createElement('td');
      absentCell.className = 'exam-result-absent';
      const absent = document.createElement('input');
      absent.type = 'checkbox';
      absent.checked = draft.isAbsent;
      absent.setAttribute('aria-label', `Mark ${studentName(student)} absent`);
      absentCell.append(absent);
      const gradeCell = document.createElement('td');
      gradeCell.className = 'exam-result-grade';
      const grade = document.createElement('strong');
      const percentage = document.createElement('small');
      gradeCell.append(grade, percentage);
      const updateGrade = () => {
        const markValue = Number(marks.value);
        if (absent.checked) {
          grade.textContent = 'Absent';
          percentage.textContent = '0%';
        } else if (marks.value !== '' && Number.isFinite(markValue)) {
          const computed = gradeFor(markValue, Number(exam.max_marks));
          grade.textContent = computed.grade;
          percentage.textContent = `${computed.percentage.toFixed(2)}%`;
        } else {
          grade.textContent = draft.dirty ? '—' : (result?.grade || '—');
          percentage.textContent = !draft.dirty && result?.percentage != null
            ? `${Number(result.percentage).toFixed(2)}%`
            : 'Not entered';
        }
      };
      updateGrade();
      const commentCell = document.createElement('td');
      commentCell.className = 'exam-result-comment';
      const comment = document.createElement('input');
      comment.type = 'text';
      comment.maxLength = 1000;
      comment.placeholder = 'Optional comment';
      comment.value = draft.comment;
      comment.setAttribute('aria-label', `Comment for ${studentName(student)}`);
      commentCell.append(comment);
      const setDirty = () => {
        drafts.set(Number(student.id), {
          marks: marks.value,
          isAbsent: absent.checked,
          comment: comment.value,
          dirty: true,
        });
        row.classList.add('changed');
        saveHint.textContent = 'Unsaved result changes';
        updateGrade();
        renderSummary();
      };
      marks.addEventListener('input', setDirty);
      comment.addEventListener('input', setDirty);
      absent.addEventListener('change', () => {
        marks.disabled = absent.checked;
        if (absent.checked) marks.value = '';
        setDirty();
      });
      if (!window.EllifoPermissions.can('ADD_EXAM_RESULT') && !window.EllifoPermissions.can('EDIT_EXAM_RESULT')) {
        [marks, absent, comment].forEach(input => { input.disabled = true; });
      }
      row.append(number, nameCell, roll, marksCell, absentCell, gradeCell, commentCell);
      rowsRoot.append(row);
    });
    tableWrap.hidden = filtered.length === 0;
    empty.hidden = filtered.length > 0;
    empty.textContent = students.length ? 'No students match your search.' : 'No students found for this exam.';
    renderSummary();
  }

  async function load() {
    loading.hidden = false;
    tableWrap.hidden = true;
    empty.hidden = true;
    feedback.hidden = true;
    try {
      const [examData, rosterData, resultData] = await Promise.all([
        request(`/exams/${encodeURIComponent(examId)}`),
        request(`/exam-results/roster/${encodeURIComponent(examId)}`),
        request(`/exam-results/by-exam/${encodeURIComponent(examId)}`),
      ]);
      exam = examData;
      students = rowsFrom(rosterData);
      resultByStudent = new Map(rowsFrom(resultData).map((result) => [Number(result.student_id), result]));
      drafts = new Map(students.map((student) => {
        const result = resultByStudent.get(Number(student.id));
        return [Number(student.id), {
          marks: result?.marks == null ? '' : String(result.marks),
          isAbsent: Boolean(result?.is_absent),
          comment: result?.comment ?? '',
          dirty: false,
        }];
      }));
      title.textContent = exam.title || 'Exam result entry';
      description.textContent = exam.description || 'Enter marks, record absences, and review each student’s result.';
      examMeta();
      renderRows();
      saveHint.textContent = 'Marks are saved for entered students.';
    } catch (error) {
      feedback.textContent = error.message || 'Could not load exam results.';
      feedback.hidden = false;
      empty.textContent = 'The exam roster could not be loaded.';
      empty.hidden = false;
    } finally {
      loading.hidden = true;
    }
  }

  async function saveResults() {
    const changed = students.filter((student) => drafts.get(Number(student.id))?.dirty);
    if (!changed.length) {
      notify('There are no unsaved results.');
      return;
    }
    const results = [];
    for (const student of changed) {
      const draft = drafts.get(Number(student.id));
      if (!draft.isAbsent && draft.marks === '') {
        notify(`Enter marks or mark ${studentName(student)} absent.`, true);
        return;
      }
      const marks = draft.isAbsent ? 0 : Number(draft.marks);
      if (!Number.isFinite(marks) || marks < 0 || marks > Number(exam.max_marks)) {
        notify(`Marks for ${studentName(student)} must be between 0 and ${exam.max_marks}.`, true);
        return;
      }
      results.push({
        exam_id: Number(exam.id),
        student_id: Number(student.id),
        marks,
        max_marks: Number(exam.max_marks),
        is_absent: draft.isAbsent,
        comment: draft.comment.trim() || null,
      });
    }
    saveButton.disabled = true;
    try {
      await request('/exam-results/bulk', {
        method: 'POST',
        body: JSON.stringify({ results }),
      });
      notify(`Saved results for ${results.length} student${results.length === 1 ? '' : 's'}.`);
      await load();
    } catch (error) {
      notify(error.message || 'Could not save exam results.', true);
    } finally {
      saveButton.disabled = false;
    }
  }

  search.addEventListener('input', renderRows);
  saveButton.addEventListener('click', saveResults);
  calculateButton.addEventListener('click', async () => {
    calculateButton.disabled = true;
    try {
      await request(`/exam-results/calculate/${encodeURIComponent(examId)}`, { method: 'POST' });
      notify('Exam results calculated.');
      await load();
    } catch (error) {
      notify(error.message || 'Could not calculate results.', true);
    } finally {
      calculateButton.disabled = false;
    }
  });
  load();
})();
