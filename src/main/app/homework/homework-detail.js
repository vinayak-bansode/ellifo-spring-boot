(() => {
  const root = document.querySelector("[data-homework-detail-id]");
  if (!root) return;

  const homeworkId = root.dataset.homeworkDetailId;
  if (window.EllifoPermissions.student) {
    showStudentHomework();
    return;
  }

  async function showStudentHomework() {
    const panel = root.querySelector('.module-panel');
    panel.classList.add('student-homework-panel');
    const create = (tag, text) => {
      const node = document.createElement(tag);
      if (text != null) node.textContent = text;
      return node;
    };
    const message = create('p', 'Loading your assignment...');
    message.setAttribute('role', 'status');
    panel.replaceChildren(message);
    async function fetchData(path, options = {}) {
      const response = await fetch('/api/homework' + path, { credentials: 'same-origin', ...options });
      const result = await response.json();
      if (!response.ok || result.success === false) throw new Error(result.message || 'Could not load homework.');
      return result.data;
    }
    try {
      const [assignments, submission] = await Promise.all([
        fetchData('/class'), fetchData(`/${encodeURIComponent(homeworkId)}/my-submission`),
      ]);
      const homework = (Array.isArray(assignments) ? assignments : []).find(item => String(item.id) === homeworkId);
      if (!homework) throw new Error('This assignment is not available for your account.');
      const status = create('p', `Status: ${submission?.status || 'Not submitted'}`);
      status.className = 'student-homework-status';
      panel.replaceChildren(create('h2', homework.title), create('p', homework.description),
        create('p', `Due: ${homework.due_date || 'No due date'}`), status);
      if (submission?.marks_obtained != null) panel.append(create('p', `Marks: ${submission.marks_obtained}`));
      if (submission?.feedback) panel.append(create('p', submission.feedback));
      for (const file of submission?.file_details || []) {
        const link = create('a', file.fileName || 'Submitted file');
        link.href = `/api/homework/files/${encodeURIComponent(file.fileId)}`;
        panel.append(link);
      }
      const form = create('form'); form.className = 'student-homework-submit';
      window.EllifoPermissions.guard(form, 'SUBMIT_HOMEWORK');
      const label = create('label', 'Attach your work ');
      const files = create('input'); files.type = 'file'; files.multiple = true;
      files.required = true;
      label.append(files);
      const hint = create('small', 'Select one or more files to attach to your submission.');
      label.append(hint);
      const submit = create('button', 'Submit homework'); submit.type = 'submit'; submit.className = 'btn primary-button';
      form.append(label, submit);
      panel.append(form, message); message.textContent = '';
      form.addEventListener('submit', async event => {
        event.preventDefault();
        if (!window.EllifoPermissions.can('SUBMIT_HOMEWORK')) return;
        submit.disabled = true;
        try {
          const body = new FormData(); body.append('homework_id', homeworkId);
          for (const file of files.files) body.append('files', file);
          await fetchData('/submit', { method: 'POST', body });
          await showStudentHomework();
        } catch (error) { message.textContent = error.message; }
        finally { submit.disabled = false; }
      });
    } catch (error) { message.textContent = error.message; }
  }
  const $ = (selector) => root.querySelector(selector);
  const title = $("[data-homework-title]");
  const description = $("[data-homework-description]");
  const meta = $("[data-homework-meta]");
  const stats = $("[data-homework-stats]");
  const loading = $("[data-homework-detail-loading]");
  const empty = $("[data-homework-detail-empty]");
  const tableWrap = $("[data-homework-detail-table-wrap]");
  const rowsRoot = $("[data-homework-student-rows]");
  const search = $("[data-homework-student-search]");
  const statusFilter = $("[data-homework-status-filter]");
  const feedback = $("[data-homework-detail-feedback]");
  const gradeDialog = document.querySelector("[data-homework-grade-dialog]");
  const gradeForm = gradeDialog.querySelector("[data-homework-grade-form]");
  const gradeError = gradeDialog.querySelector("[data-homework-grade-error]");
  const publish = $("[data-homework-publish]");
  publish.addEventListener("click", async () => {
    publish.disabled = true;
    try {
      await request(`/homework/${encodeURIComponent(homeworkId)}`, {
        method: "PUT", body: JSON.stringify({ status: "PUBLISHED" }),
      });
      await load();
      window.showToast?.("Homework published.", "success");
    } catch (error) { showError(error.message); }
    finally { publish.disabled = false; }
  });
  let homework = null;
  let students = [];
  let gradingSubmissionId = null;

  const apiUrl = (path) => `/api${path.startsWith("/") ? path : `/${path}`}`;
  async function request(path, options = {}) {
    const headers = new Headers(options.headers || {});
    headers.set("Accept", "application/json");
    if (options.body) headers.set("Content-Type", "application/json");
    const response = await fetch(apiUrl(path), {
      credentials: "same-origin",
      ...options,
      headers,
    });
    const payload = await response.json().catch(() => ({}));
    if (!response.ok || payload.success === false)
      throw new Error(
        payload.message || `Request failed (${response.status}).`,
      );
    return payload;
  }
  const rowsFrom = (payload) => {
    const value = payload?.data ?? payload;
    if (Array.isArray(value)) return value;
    if (value && typeof value === "object") {
      for (const key of ["items", "rows", "content", "results"])
        if (Array.isArray(value[key])) return value[key];
    }
    return [];
  };
  const readable = (value) =>
    String(value || "")
      .toLowerCase()
      .replaceAll("_", " ")
      .replace(/\b\w/g, (letter) => letter.toUpperCase());
  const studentName = (row) =>
    row.student_name ||
    [row.Student?.first_name, row.Student?.last_name]
      .filter(Boolean)
      .join(" ") ||
    `Student ${row.student_id ?? ""}`;
  const statusKind = (row) =>
    !row.submitted
      ? "not-submitted"
      : row.marks_obtained != null
        ? "graded"
        : "submitted";
  const submissionLabel = (row) =>
    !row.submitted
      ? "Not submitted"
      : row.marks_obtained != null
        ? readable(row.status || "GRADED")
        : readable(row.status || "SUBMITTED");
  const dateLabel = (value) => {
    if (!value) return "—";
    const date = new Date(value);
    return Number.isNaN(date.valueOf())
      ? "—"
      : new Intl.DateTimeFormat(undefined, {
          dateStyle: "medium",
          timeStyle: value.includes?.("T") ? "short" : undefined,
        }).format(date);
  };
  const showError = (message) => {
    feedback.textContent = message;
    feedback.hidden = false;
  };

  function renderMeta() {
    const due = homework.due_date ?? homework.dueDate;
    const items = [
      ["Class", homework.standard_name || homework.standardName || "—"],
      ["Subject", homework.subject_name || homework.subjectName || "—"],
      ["Due date", dateLabel(due)],
      ["Total marks", homework.total_marks ?? homework.totalMarks ?? "—"],
    ];
    meta.replaceChildren();
    items.forEach(([label, value]) => {
      const item = document.createElement("div");
      const key = document.createElement("span");
      key.textContent = label;
      const val = document.createElement("strong");
      val.textContent = value;
      item.append(key, val);
      meta.append(item);
    });
    meta.hidden = false;
  }

  function renderStats(statistics) {
    stats.replaceChildren();
    const values = [
      ["Total students", statistics.total_students ?? students.length, "total"],
      [
        "Submitted",
        statistics.submitted ?? students.filter((row) => row.submitted).length,
        "submitted",
      ],
      [
        "Not submitted",
        statistics.pending ?? students.filter((row) => !row.submitted).length,
        "pending",
      ],
      [
        "Graded",
        statistics.graded ??
          students.filter((row) => row.marks_obtained != null).length,
        "graded",
      ],
    ];
    values.forEach(([label, value, kind]) => {
      const card = document.createElement("article");
      card.className = `homework-detail-stat ${kind}`;
      const count = document.createElement("strong");
      count.textContent = String(value);
      const caption = document.createElement("span");
      caption.textContent = label;
      card.append(count, caption);
      stats.append(card);
    });
  }

  function renderRows() {
    const query = search.value.trim().toLocaleLowerCase();
    const filter = statusFilter.value;
    const filtered = students.filter((row) => {
      const status = statusKind(row);
      if (filter === "NOT_SUBMITTED" && status !== "not-submitted")
        return false;
      if (filter === "SUBMITTED" && status !== "submitted") return false;
      if (filter === "GRADED" && status !== "graded") return false;
      return (
        !query ||
        `${studentName(row)} ${row.Student?.roll_number || ""}`
          .toLocaleLowerCase()
          .includes(query)
      );
    });
    rowsRoot.replaceChildren();
    filtered.forEach((student) => {
      const row = document.createElement("tr");
      const studentCell = document.createElement("td");
      studentCell.className = "homework-detail-student";
      const name = document.createElement("strong");
      name.textContent = studentName(student);
      const roll = document.createElement("small");
      roll.textContent = `Roll No. ${student.Student?.roll_number || "—"}`;
      studentCell.append(name, roll);
      const statusCell = document.createElement("td");
      const badge = document.createElement("span");
      badge.className = `homework-detail-badge ${statusKind(student)}`;
      badge.textContent = submissionLabel(student);
      statusCell.append(badge);
      const files = Array.isArray(student.file_details)
        ? student.file_details
        : Array.isArray(student.fileDetails) ? student.fileDetails : [];
      if (files.length) {
        const fileList = document.createElement("div");
        fileList.className = "homework-detail-files";
        files.forEach((file) => {
          const fileId = file.fileId ?? file.file_id;
          if (!fileId) return;
          const link = document.createElement("a");
          link.className = "homework-detail-file";
          link.href = `/api/homework/files/${encodeURIComponent(fileId)}`;
          link.textContent = file.fileName ?? file.file_name ?? "Download submission";
          link.setAttribute("aria-label", `Download ${link.textContent}`);
          fileList.append(link);
        });
        if (fileList.childElementCount) statusCell.append(fileList);
      }
      const submittedAt = document.createElement("td");
      submittedAt.textContent = dateLabel(student.submission_date);
      const marks = document.createElement("td");
      marks.textContent =
        student.marks_obtained == null
          ? "—"
          : `${student.marks_obtained} / ${homework.total_marks ?? homework.totalMarks ?? "—"}`;
      const feedbackCell = document.createElement("td");
      feedbackCell.className = "homework-detail-feedback-cell";
      feedbackCell.textContent = student.feedback || "—";
      const action = document.createElement("td");
      if (student.id != null && student.submitted) {
        const grade = document.createElement("button"); window.EllifoPermissions.guard(grade, 'GRADE_HOMEWORK');
        grade.type = "button";
        grade.className = "btn btn-outline-secondary secondary-button";
        grade.textContent =
          student.marks_obtained == null ? "Grade" : "Update grade";
        grade.addEventListener("click", () => openGrade(student));
        action.append(grade);
      } else {
        const waiting = document.createElement("span");
        waiting.className = "homework-detail-no-action";
        waiting.textContent = "Waiting";
        action.append(waiting);
      }
      row.append(
        studentCell,
        statusCell,
        submittedAt,
        marks,
        feedbackCell,
        action,
      );
      rowsRoot.append(row);
    });
    tableWrap.hidden = filtered.length === 0;
    empty.hidden = filtered.length !== 0;
  }

  function openGrade(submission) {
    gradingSubmissionId = submission.id;
    gradeDialog.querySelector("[data-homework-grade-title]").textContent =
      `Grade · ${studentName(submission)}`;
    gradeForm.elements.namedItem("marks_obtained").value =
      submission.marks_obtained ?? "";
    gradeForm.elements.namedItem("status").value = [
      "APPROVED",
      "REWORK",
      "REJECTED",
    ].includes(submission.status)
      ? submission.status
      : "APPROVED";
    gradeForm.elements.namedItem("feedback").value = submission.feedback ?? "";
    gradeError.hidden = true;
    gradeDialog.showModal();
  }

  async function load() {
    loading.hidden = false;
    tableWrap.hidden = true;
    empty.hidden = true;
    feedback.hidden = true;
    try {
      const [homeworkResponse, rosterResponse] = await Promise.all([
        request("/homework/class"),
        request(`/homework/${encodeURIComponent(homeworkId)}/submissions`),
      ]);
      homework = rowsFrom(homeworkResponse).find(
        (record) => String(record.id) === String(homeworkId),
      );
      if (!homework)
        throw new Error("This homework is unavailable for your account.");
      publish.hidden = String(homework.status).toUpperCase() !== "DRAFT";
      students = rowsFrom(rosterResponse);
      title.textContent = homework.title || "Homework submissions";
      description.textContent =
        homework.description ||
        "Review the class roster and submission status.";
      renderMeta();
      renderStats(rosterResponse.statistics || {});
      renderRows();
    } catch (error) {
      showError(error.message || "Could not load homework submissions.");
    } finally {
      loading.hidden = true;
    }
  }

  gradeForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    if (gradingSubmissionId == null || !gradeForm.reportValidity()) return;
    const button = gradeDialog.querySelector("[data-homework-grade-save]");
    button.disabled = true;
    gradeError.hidden = true;
    try {
      await request("/homework/grade", {
        method: "PUT",
        body: JSON.stringify({
          submission_id: Number(gradingSubmissionId),
          marks_obtained:
            gradeForm.elements.namedItem("marks_obtained").valueAsNumber,
          status: gradeForm.elements.namedItem("status").value,
          feedback: gradeForm.elements.namedItem("feedback").value.trim(),
        }),
      });
      gradeDialog.close();
      await load();
    } catch (error) {
      gradeError.textContent = error.message || "Could not save the grade.";
      gradeError.hidden = false;
    } finally {
      button.disabled = false;
    }
  });
  search.addEventListener("input", renderRows);
  statusFilter.addEventListener("change", renderRows);
  gradeDialog
    .querySelectorAll(
      "[data-homework-grade-close], [data-homework-grade-cancel]",
    )
    .forEach((button) =>
      button.addEventListener("click", () => gradeDialog.close()),
    );
  load();
})();
