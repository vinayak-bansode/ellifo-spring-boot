(() => {
  const root = document.querySelector("[data-api-path]");
  if (!root) return;

  const list = document.querySelector("[data-module-body]");
  const head = document.querySelector("[data-module-head]");
  const loading = document.querySelector("[data-module-loading]");
  const empty = document.querySelector("[data-module-empty]");
  const table = document.querySelector("[data-module-table-wrap]");
  const pagination = document.querySelector("[data-module-pagination]");
  const calendar = document.querySelector("[data-module-calendar]");
  const modulePanel = calendar.closest(".module-panel");
  const calendarGrid = document.querySelector("[data-module-calendar-grid]");
  const calendarTitle = document.querySelector("[data-module-calendar-title]");
  const calendarViewButtons = [...document.querySelectorAll("[data-homework-view]")];
  const calendarModeButtons = [...document.querySelectorAll("[data-module-calendar-mode]")];
  const calendarControls = document.querySelector("[data-module-calendar-controls]");
  const classFilter = document.querySelector("[data-module-class-filter]");
  const subjectFilter = document.querySelector("[data-module-subject-filter]");
  const pageSizeInput = document.querySelector("[data-module-page-size]");
  const pageSizeControl = pageSizeInput.closest(".module-page-size");
  const exportButton = document.querySelector("[data-module-export]");
  const pageSummary = document.querySelector("[data-module-page-summary]");
  const pageLabel = document.querySelector("[data-module-page-label]");
  const previousPageButton = document.querySelector("[data-module-previous]");
  const nextPageButton = document.querySelector("[data-module-next]");
  const feedback = document.querySelector("[data-module-feedback]");
  const search = document.querySelector("[data-module-search]");
  const dialog = document.querySelector("[data-module-dialog]");
  const form = document.querySelector("[data-module-form]");
  const fields = document.querySelector("[data-module-dialog-fields]");
  const gradeDialog = document.querySelector("[data-module-grade-dialog]");
  const gradeForm = document.querySelector("[data-module-grade-form]");
  const gradeFields = gradeForm.querySelector(".module-dialog-fields");
  const rows = [];
  let editingHomeworkId = null;
  let gradingSubmissionId = null;
  let homeworkView = "calendar";
  let calendarInstance = null;
  let currentPage = 1;

  function rowClassId(row) {
    return row.standard_id ?? row.standardId ?? "";
  }

  function rowSubjectId(row) {
    return row.subject_id ?? row.subjectId ?? "";
  }

  function syncHomeworkFilters() {
    const selectedClassId = classFilter.value;
    const classes = new Map();
    rows.forEach((row) => {
      const id = rowClassId(row);
      if (id !== "") {
        classes.set(String(id), row.class_name ?? row.standard_name ?? `Class ${id}`);
      }
    });
    classFilter.replaceChildren(new Option("All classes", ""));
    [...classes.entries()]
      .sort((left, right) => String(left[1]).localeCompare(String(right[1])))
      .forEach(([id, label]) => classFilter.add(new Option(label, id)));
    classFilter.value = classes.has(selectedClassId) ? selectedClassId : "";

    const selectedSubjectId = subjectFilter.value;
    const subjects = new Map();
    rows
      .filter((row) => String(rowClassId(row)) === classFilter.value && classFilter.value !== "")
      .forEach((row) => {
        const id = rowSubjectId(row);
        if (id !== "") subjects.set(String(id), row.subject_name ?? `Subject ${id}`);
      });
    subjectFilter.replaceChildren(
      new Option(classFilter.value ? "All subjects" : "Select a class first", ""),
    );
    [...subjects.entries()]
      .sort((left, right) => String(left[1]).localeCompare(String(right[1])))
      .forEach(([id, label]) => subjectFilter.add(new Option(label, id)));
    subjectFilter.disabled = !classFilter.value;
    subjectFilter.value = subjects.has(selectedSubjectId) ? selectedSubjectId : "";
    calendarControls.hidden = false;
  }

  function visibleHomeworkRows() {
    const needle = search.value.trim().toLowerCase();
    return rows.filter((row) =>
      (classFilter.value === "" || String(rowClassId(row)) === classFilter.value) &&
      (subjectFilter.value === "" || String(rowSubjectId(row)) === subjectFilter.value) &&
      [row.title, row.description, row.class_name, row.standard_name, row.subject_name].some(
        (value) => String(value ?? "").toLowerCase().includes(needle),
      ),
    );
  }

  function homeworkStatus(row, dueDate = "") {
    const status = String(row.status ?? "").toLowerCase();
    if (status.includes("draft")) return { kind: "draft", label: "Draft" };
    if (status.includes("closed")) return { kind: "closed", label: "Closed" };
    if (status.includes("submit") || Number(row.submitted_count ?? row.submittedCount ?? 0) > 0) {
      return { kind: "submitted", label: "Submitted" };
    }
    const now = new Date();
    const today = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, "0")}-${String(now.getDate()).padStart(2, "0")}`;
    if (status.includes("overdue") || (dueDate && dueDate < today)) {
      return { kind: "overdue", label: "Overdue" };
    }
    return { kind: "published", label: "Published" };
  }

  function homeworkDate(value) {
    const raw = String(value ?? "");
    const match = /^(\d{4})-(\d{2})-(\d{2})/.exec(raw);
    if (!match) return "No due date";
    const date = new Date(Number(match[1]), Number(match[2]) - 1, Number(match[3]));
    return new Intl.DateTimeFormat(undefined, {
      month: "short",
      day: "2-digit",
      year: "numeric",
    }).format(date);
  }

  function homeworkTime(value) {
    const raw = String(value ?? "");
    if (!raw) return "";
    const date = /^\d{4}-\d{2}-\d{2}$/.test(raw)
      ? new Date(`${raw}T00:00:00`)
      : new Date(raw);
    return Number.isNaN(date.valueOf())
      ? ""
      : new Intl.DateTimeFormat(undefined, { hour: "2-digit", minute: "2-digit" }).format(date);
  }

  function homeworkDetailUrl(row) {
    return `/homework/detail/${encodeURIComponent(row.id)}`;
  }

  function calendarEvents(visibleRows) {
    return visibleRows.flatMap((row, index) => {
      const dueDate = String(row.due_date ?? row.dueDate ?? "").slice(0, 10);
      if (!/^\d{4}-\d{2}-\d{2}$/.test(dueDate)) return [];
      const status = homeworkStatus(row, dueDate);
      return [{
        id: String(row.id ?? `${dueDate}-${index}`),
        title: row.title ?? "Homework",
        start: dueDate,
        allDay: true,
        extendedProps: { row, kind: status.kind, label: status.label },
      }];
    });
  }

  function publishButton(row, className) {
    if (String(row.status).toUpperCase() !== "DRAFT") return null;
    const button = document.createElement("button");
    button.type = "button";
    button.className = className;
    button.textContent = "Publish";
    button.title = "Publish homework";
    window.EllifoPermissions.guard(button, "EDIT_HOMEWORK");
    button.addEventListener("click", async (event) => {
      event.stopPropagation();
      button.disabled = true;
      try {
        await readResponse(await fetch(`/api/homework/${encodeURIComponent(row.id)}`, {
          method: "PUT", credentials: "same-origin",
          headers: { Accept: "application/json", "Content-Type": "application/json" },
          body: JSON.stringify({ status: "PUBLISHED" }),
        }));
        notify("Homework published.");
        await loadHomework();
      } catch (error) { notify(error.message, true); }
      finally { button.disabled = false; }
    });
    return button;
  }

  function calendarEventContent(info) {
    const row = info.event.extendedProps.row;
    const card = document.createElement("div");
    card.className = `homework-calendar-card ${info.event.extendedProps.kind}`;
    const top = document.createElement("div");
    top.className = "homework-calendar-card-top";
    const time = document.createElement("span");
    time.className = "homework-calendar-time";
    time.textContent = homeworkTime(row.due_date ?? row.dueDate) || info.event.extendedProps.label;
    top.append(time);
    const submittedCount = row.submitted_count ?? row.submittedCount;
    const classSize = row.class_size ?? row.classSize;
    if (submittedCount != null) {
      const count = document.createElement("span");
      count.className = "homework-submission-count";
      count.textContent = classSize ? `${submittedCount}/${classSize}` : String(submittedCount);
      count.title = `${submittedCount} students submitted`;
      top.append(count);
    }
    const edit = document.createElement("button"); window.EllifoPermissions.guard(edit, 'EDIT_HOMEWORK');
    edit.type = "button";
    edit.className = "homework-pill-action";
    edit.title = "Edit homework";
    edit.setAttribute("aria-label", "Edit homework");
    edit.innerHTML = '<i class="iconsax icon-edit-copy" aria-hidden="true"></i>';
    edit.addEventListener("click", (event) => {
      event.stopPropagation();
      openHomeworkForm(row);
    });
    const publish = publishButton(row, "homework-pill-action homework-publish-action");
    if (publish) top.append(publish);
    top.append(edit);
    const remove = document.createElement("button"); window.EllifoPermissions.guard(remove, 'DELETE_HOMEWORK');
    remove.type = "button";
    remove.className = "homework-pill-action";
    remove.title = "Delete homework";
    remove.setAttribute("aria-label", "Delete homework");
    remove.innerHTML = '<i class="iconsax icon-trash-copy" aria-hidden="true"></i>';
    remove.addEventListener("click", (event) => {
      event.stopPropagation();
      deleteHomework(row);
    });
    top.append(remove);
    const className = document.createElement("span");
    className.className = "homework-calendar-class";
    className.textContent = row.standard_name ?? row.standardName ?? row.class_name ?? "Class";
    const title = document.createElement("a");
    title.className = "homework-calendar-title";
    title.href = homeworkDetailUrl(row);
    title.textContent = info.event.title;
    card.append(top, className, title);
    return { domNodes: [card] };
  }

  function syncCalendar(visibleRows) {
    const showCalendar = homeworkView === "calendar";
    const hasRows = visibleRows.length > 0;
    modulePanel.classList.toggle("homework-calendar-active", showCalendar && hasRows);
    calendar.hidden = !showCalendar || !hasRows;
    table.hidden = showCalendar || !hasRows;
    pagination.hidden = showCalendar || !hasRows;
    pageSizeControl.hidden = showCalendar;
    exportButton.hidden = showCalendar;
    empty.hidden = hasRows;
    calendarViewButtons.forEach((button) => {
      const active = button.dataset.homeworkView === homeworkView;
      button.classList.toggle("active", active);
      button.setAttribute("aria-pressed", String(active));
    });
    if (!showCalendar || !hasRows) return;
    if (!window.FullCalendar?.Calendar) {
      calendarGrid.textContent = "The calendar could not load. Refresh the page to try again.";
      return;
    }
    const events = calendarEvents(visibleRows);
    if (!calendarInstance) {
      calendarInstance = new window.FullCalendar.Calendar(calendarGrid, {
        initialView: "dayGridMonth",
        headerToolbar: false,
        height: "auto",
        dayMaxEvents: true,
        editable: window.EllifoPermissions.can("EDIT_HOMEWORK"),
        eventStartEditable: window.EllifoPermissions.can("EDIT_HOMEWORK"),
        eventDurationEditable: false,
        eventDragMinDistance: 8,
        events,
        eventContent: calendarEventContent,
        eventClick: (info) => {
          info.jsEvent.preventDefault();
          window.ellifoNavigate(homeworkDetailUrl(info.event.extendedProps.row));
        },
        eventDrop: async (info) => {
          const row = info.event.extendedProps.row;
          const dueDate = info.event.startStr.slice(0, 10);
          try {
            await readResponse(
              await fetch(`/api/homework/${encodeURIComponent(row.id)}/due-date`, {
                method: "PATCH",
                credentials: "same-origin",
                headers: {
                  Accept: "application/json",
                  "Content-Type": "application/json",
                },
                body: JSON.stringify({ due_date: dueDate }),
              }),
            );
            row.due_date = `${dueDate}T23:59:00`;
            notify("Homework due date updated.");
            renderHomeworkRows();
          } catch (error) {
            info.revert();
            notify(error.message || "Could not move this homework.", true);
          }
        },
        datesSet: (info) => {
          calendarTitle.textContent = info.view.title;
          const activeMode = info.view.type === "timeGridDay"
            ? "day"
            : info.view.type === "timeGridWeek" ? "week" : "month";
          calendarModeButtons.forEach((button) => {
            const active = button.dataset.moduleCalendarMode === activeMode;
            button.classList.toggle("active", active);
            button.setAttribute("aria-pressed", String(active));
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

  function notify(message, isError = false) {
    if (typeof window.showToast === "function") {
      window.showToast(message, isError ? "error" : "success");
      feedback.hidden = true;
      return;
    }
    feedback.textContent = message;
    feedback.classList.toggle("error", isError);
    feedback.hidden = false;
  }

  async function readResponse(response) {
    const payload = await response.json().catch(() => null);
    if (!response.ok || payload?.success === false) {
      throw new Error(
        payload?.message || `Request failed (${response.status}).`,
      );
    }
    return payload?.data ?? payload;
  }

  function responseRows(data) {
    if (Array.isArray(data)) return data;
    for (const key of ["items", "content", "results", "records", "rows"]) {
      if (Array.isArray(data?.[key])) return data[key];
    }
    return [];
  }

  function text(value) {
    return value == null || value === "" ? "—" : String(value);
  }

  function renderHomeworkRows() {
    const visibleRows = visibleHomeworkRows();
    const pageSize = Math.max(1, Number(pageSizeInput.value) || 10);
    const pageCount = Math.max(1, Math.ceil(visibleRows.length / pageSize));
    currentPage = Math.min(currentPage, pageCount);
    const firstIndex = (currentPage - 1) * pageSize;
    const pageRows = visibleRows.slice(firstIndex, firstIndex + pageSize);
    head.innerHTML =
      "<tr><th>Title</th><th>Class</th><th>Subject</th><th>Due date</th><th>Total marks</th><th>Status</th><th>Actions</th></tr>";
    list.replaceChildren();
    pageRows.forEach((row) => {
      const tr = document.createElement("tr");
      tr.className = "homework-list-row";
      tr.tabIndex = 0;
      tr.setAttribute("aria-label", `Open ${row.title || "homework"} submissions`);
      const openDetails = () => window.ellifoNavigate(homeworkDetailUrl(row));
      tr.addEventListener("click", (event) => {
        if (event.target.closest("a, button, input, select, textarea, [role='button']")) return;
        openDetails();
      });
      tr.addEventListener("keydown", (event) => {
        if (event.target !== tr || (event.key !== "Enter" && event.key !== " ")) return;
        event.preventDefault();
        openDetails();
      });
      [
        row.title,
        row.standard_name ?? row.standardName ?? row.class_name ?? row.standard_id,
        row.subject_name ?? row.subject_id,
        row.due_date,
        row.total_marks ?? row.totalMarks,
        row.status,
      ].forEach((value, index) => {
        const td = document.createElement("td");
        if (index === 0) {
          td.className = "homework-title-cell";
          const title = document.createElement("a");
          title.className = "homework-title-link";
          title.href = homeworkDetailUrl(row);
          title.textContent = text(value);
          td.append(title);
          if (row.description) {
            const description = document.createElement("small");
            description.textContent = row.description;
            td.append(description);
          }
        } else if (index === 3) {
          td.textContent = homeworkDate(value);
        } else if (index === 5) {
          const status = homeworkStatus(row, String(row.due_date ?? "").slice(0, 10));
          const badge = document.createElement("span");
          badge.className = `homework-status ${status.kind}`;
          badge.textContent = status.label;
          td.append(badge);
        } else if (index === 4) {
          td.textContent = text(value);
        } else {
          td.textContent = text(value);
        }
        tr.append(td);
      });
      const actionCell = document.createElement("td");
      const actions = document.createElement("div");
      actions.className = "module-row-actions homework-row-actions";
      const editButton = document.createElement("button"); window.EllifoPermissions.guard(editButton, 'EDIT_HOMEWORK');
      editButton.type = "button";
      editButton.className = "homework-icon-action";
      editButton.title = "Edit homework";
      editButton.setAttribute("aria-label", "Edit homework");
      editButton.innerHTML = '<i class="iconsax icon-edit-copy" aria-hidden="true"></i>';
      editButton.addEventListener("click", () => openHomeworkForm(row));
      const submissionsButton = document.createElement("button");
      submissionsButton.type = "button";
      submissionsButton.className = "homework-icon-action";
      submissionsButton.title = "View student submissions and grades";
      submissionsButton.setAttribute("aria-label", "View student submissions and grades");
      submissionsButton.innerHTML = '<i class="iconsax icon-eye-copy" aria-hidden="true"></i>';
      submissionsButton.addEventListener("click", () => {
        window.ellifoNavigate(homeworkDetailUrl(row));
      });
      const dueDateButton = document.createElement("button"); window.EllifoPermissions.guard(dueDateButton, 'EDIT_HOMEWORK');
      dueDateButton.type = "button";
      dueDateButton.className = "homework-icon-action";
      dueDateButton.title = "Change due date";
      dueDateButton.setAttribute("aria-label", "Change due date");
      dueDateButton.innerHTML = '<i class="iconsax icon-calendar-1-copy" aria-hidden="true"></i>';
      dueDateButton.addEventListener("click", async () => {
        const dueDate = window.prompt(
          "New due date (YYYY-MM-DD)",
          row.due_date ?? "",
        );
        if (!dueDate) return;
        dueDateButton.disabled = true;
        try {
          await readResponse(
            await fetch(
              `/api/homework/${encodeURIComponent(row.id)}/due-date`,
              {
                method: "PATCH",
                credentials: "same-origin",
                headers: {
                  Accept: "application/json",
                  "Content-Type": "application/json",
                },
                body: JSON.stringify({ due_date: dueDate }),
              },
            ),
          );
          notify("Homework due date updated.");
          await loadHomework();
        } catch (error) {
          notify(error.message, true);
        } finally {
          dueDateButton.disabled = false;
        }
      });
      const reminderButton = document.createElement("button"); window.EllifoPermissions.guard(reminderButton, 'SEND_NOTIFICATION');
      reminderButton.type = "button";
      reminderButton.className = "homework-icon-action";
      reminderButton.title = "Send reminder";
      reminderButton.setAttribute("aria-label", "Send reminder");
      reminderButton.innerHTML = '<i class="iconsax icon-send-copy" aria-hidden="true"></i>';
      reminderButton.addEventListener("click", async () => {
        if (!window.confirm("Send a reminder for this homework?")) return;
        reminderButton.disabled = true;
        try {
          await readResponse(
            await fetch(
              `/api/homework/${encodeURIComponent(row.id)}/send-reminder`,
              {
                method: "POST",
                credentials: "same-origin",
                headers: { Accept: "application/json" },
              },
            ),
          );
          notify("Reminder sent.");
        } catch (error) {
          notify(error.message, true);
        } finally {
          reminderButton.disabled = false;
        }
      });
      const deleteButton = document.createElement("button"); window.EllifoPermissions.guard(deleteButton, 'DELETE_HOMEWORK');
      deleteButton.type = "button";
      deleteButton.className = "homework-icon-action danger";
      deleteButton.title = "Delete homework";
      deleteButton.setAttribute("aria-label", "Delete homework");
      deleteButton.innerHTML = '<i class="iconsax icon-trash-copy" aria-hidden="true"></i>';
      deleteButton.addEventListener("click", () => deleteHomework(row, deleteButton));
      actions.append(
        editButton,
        submissionsButton,
        dueDateButton,
        reminderButton,
        deleteButton,
      );
      const publish = publishButton(row, "btn primary-button");
      if (publish) actions.prepend(publish);
      actionCell.append(actions);
      tr.append(actionCell);
      list.append(tr);
    });
    pageSummary.textContent = visibleRows.length
      ? `Showing ${firstIndex + 1}–${Math.min(firstIndex + pageSize, visibleRows.length)} of ${visibleRows.length} homework items`
      : "No homework items";
    pageLabel.textContent = `Page ${currentPage} of ${pageCount}`;
    previousPageButton.disabled = currentPage <= 1;
    nextPageButton.disabled = currentPage >= pageCount;
    document.querySelector("[data-module-data-view]").hidden = false;
    syncCalendar(visibleRows);
  }

  async function loadHomework() {
    loading.hidden = false;
    empty.hidden = true;
    try {
      const data = await readResponse(
        await fetch("/api/homework/class", {
          headers: { Accept: "application/json" },
          credentials: "same-origin",
        }),
      );
      rows.splice(0, rows.length, ...responseRows(data));
      syncHomeworkFilters();
      renderHomeworkRows();
    } catch (error) {
      notify(error.message, true);
      empty.hidden = false;
      table.hidden = true;
    } finally {
      loading.hidden = true;
    }
  }

  async function deleteHomework(row, trigger = null) {
    if (!window.confirm("Delete this homework? This cannot be undone.")) return;
    if (trigger) trigger.disabled = true;
    try {
      await readResponse(
        await fetch(`/api/homework/${encodeURIComponent(row.id)}`, {
          method: "DELETE",
          credentials: "same-origin",
          headers: { Accept: "application/json" },
        }),
      );
      notify("Homework deleted.");
      await loadHomework();
    } catch (error) {
      notify(error.message, true);
    } finally {
      if (trigger) trigger.disabled = false;
    }
  }

  function exportHomework() {
    const records = visibleHomeworkRows();
    if (!records.length) return;
    const exportTable = document.createElement("table");
    const columns = ["Title", "Class", "Subject", "Due date", "Total marks", "Status"];
    const header = document.createElement("tr");
    columns.forEach((label) => {
      const cell = document.createElement("th");
      cell.textContent = label;
      header.append(cell);
    });
    exportTable.append(header);
    records.forEach((row) => {
      const values = [
        row.title,
        row.standard_name ?? row.standardName ?? row.class_name ?? row.standard_id,
        row.subject_name ?? row.subject_id,
        homeworkDate(row.due_date ?? row.dueDate),
        row.total_marks ?? row.totalMarks,
        homeworkStatus(row, String(row.due_date ?? "").slice(0, 10)).label,
      ];
      const exportRow = document.createElement("tr");
      values.forEach((value) => {
        const cell = document.createElement("td");
        cell.textContent = text(value);
        exportRow.append(cell);
      });
      exportTable.append(exportRow);
    });
    const workbook = new Blob(
      [`\ufeff<html><head><meta charset="utf-8"></head><body>${exportTable.outerHTML}</body></html>`],
      { type: "application/vnd.ms-excel;charset=utf-8" },
    );
    const url = URL.createObjectURL(workbook);
    const link = document.createElement("a");
    link.href = url;
    link.download = "homework-list.xls";
    document.body.append(link);
    link.click();
    link.remove();
    URL.revokeObjectURL(url);
  }

  async function openHomeworkForm(row = null) {
    editingHomeworkId = row?.id ?? null;
    form.reset();
    if (row) {
      for (const [name, value] of Object.entries(row)) {
        const input = form.elements.namedItem(name);
        if (input && typeof value !== "object") input.value = value ?? "";
      }
    }
    document.querySelector("[data-module-dialog-title]").textContent = row
      ? "Edit homework"
      : "Create homework";
    dialog.showModal();
    const save = form.querySelector('[data-module-dialog-save]');
    save.textContent = row ? 'Save changes' : 'Create homework';
    const selectionError = dialog.querySelector('[data-module-dialog-error]');
    selectionError.hidden = true;
    save.disabled = true;
    try {
      await window.EllifoAcademicSelections.prepare(form, row || {});
      save.disabled = false;
    } catch (error) {
      selectionError.textContent = error.message;
      selectionError.hidden = false;
    }
  }

  form.addEventListener("submit", async (event) => {
    event.preventDefault();
    if (form.querySelector('[data-module-dialog-save]').disabled || !form.reportValidity()) return;
    const saveButton = form.querySelector("[data-module-dialog-save]");
    saveButton.disabled = true;
    try {
      const payload = Object.fromEntries(new FormData(form).entries());
      payload.standard_id = Number(payload.standard_id);
      payload.subject_id = Number(payload.subject_id);
      if (payload.total_marks)
        payload.total_marks = Number(payload.total_marks);
      const url =
        editingHomeworkId == null
          ? "/api/homework/create"
          : `/api/homework/${encodeURIComponent(editingHomeworkId)}`;
      const method = editingHomeworkId == null ? "POST" : "PUT";
      await readResponse(
        await fetch(url, {
          method,
          credentials: "same-origin",
          headers: {
            Accept: "application/json",
            "Content-Type": "application/json",
          },
          body: JSON.stringify(payload),
        }),
      );
      dialog.close();
      notify(
        editingHomeworkId == null ? "Homework created." : "Homework updated.",
      );
      await loadHomework();
    } catch (error) {
      const target = document.querySelector("[data-module-dialog-error]");
      target.textContent = error.message;
      target.hidden = false;
    } finally {
      saveButton.disabled = false;
    }
  });

  const submissionIdField = document.createElement("label");
  submissionIdField.className = "module-form-field";
  submissionIdField.innerHTML =
    '<span>Submission ID</span><input name="submission_id" type="number" min="1" required />';
  gradeFields.prepend(submissionIdField);
  gradeForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    const saveButton = gradeForm.querySelector("[data-module-grade-save]");
    saveButton.disabled = true;
    try {
      const payload = Object.fromEntries(new FormData(gradeForm).entries());
      payload.submission_id = Number(
        payload.submission_id || gradingSubmissionId,
      );
      payload.marks_obtained = Number(payload.marks_obtained);
      await readResponse(
        await fetch("/api/homework/grade", {
          method: "PUT",
          credentials: "same-origin",
          headers: {
            Accept: "application/json",
            "Content-Type": "application/json",
          },
          body: JSON.stringify(payload),
        }),
      );
      gradeDialog.close();
      notify("Submission grade saved.");
      await loadHomework();
    } catch (error) {
      const target = document.querySelector("[data-module-grade-error]");
      target.textContent = error.message;
      target.hidden = false;
    } finally {
      saveButton.disabled = false;
    }
  });

  const addHomeworkButton = document.querySelector("[data-module-add]");
  if (addHomeworkButton) {
    addHomeworkButton.hidden = false;
    addHomeworkButton.textContent = "Create homework";
    addHomeworkButton.addEventListener("click", () => openHomeworkForm());
  }
  document
    .querySelector("[data-module-refresh]")
    ?.addEventListener("click", loadHomework);
  search?.addEventListener("input", () => {
    currentPage = 1;
    renderHomeworkRows();
  });
  classFilter.addEventListener("change", () => {
    currentPage = 1;
    syncHomeworkFilters();
    renderHomeworkRows();
  });
  subjectFilter.addEventListener("change", () => {
    currentPage = 1;
    renderHomeworkRows();
  });
  pageSizeInput.addEventListener("change", () => {
    currentPage = 1;
    renderHomeworkRows();
  });
  previousPageButton.addEventListener("click", () => {
    if (currentPage > 1) {
      currentPage -= 1;
      renderHomeworkRows();
    }
  });
  nextPageButton.addEventListener("click", () => {
    currentPage += 1;
    renderHomeworkRows();
  });
  document
    .querySelector("[data-module-dialog-close]")
    ?.addEventListener("click", () => dialog.close());
  document
    .querySelector("[data-module-dialog-cancel]")
    ?.addEventListener("click", () => dialog.close());
  document
    .querySelector("[data-module-grade-close]")
    ?.addEventListener("click", () => gradeDialog.close());
  document
    .querySelector("[data-module-grade-cancel]")
    ?.addEventListener("click", () => gradeDialog.close());
  document
    .querySelector("[data-module-details-close]")
    ?.addEventListener("click", () =>
      document.querySelector("[data-module-details-dialog]").close(),
    );
  document
    .querySelector("[data-module-details-dismiss]")
    ?.addEventListener("click", () =>
      document.querySelector("[data-module-details-dialog]").close(),
    );
  document
    .querySelector("[data-module-export]")
    ?.addEventListener("click", exportHomework);
  calendarViewButtons.forEach((button) =>
    button.addEventListener("click", () => {
      homeworkView = button.dataset.homeworkView;
      renderHomeworkRows();
    }),
  );
  document
    .querySelector("[data-module-calendar-previous]")
    ?.addEventListener("click", () => calendarInstance?.prev());
  document
    .querySelector("[data-module-calendar-next]")
    ?.addEventListener("click", () => calendarInstance?.next());
  document
    .querySelector("[data-module-calendar-today]")
    ?.addEventListener("click", () => calendarInstance?.today());
  const calendarViews = {
    day: "timeGridDay",
    week: "timeGridWeek",
    month: "dayGridMonth",
  };
  calendarModeButtons.forEach((button) =>
    button.addEventListener("click", () => {
      const view = calendarViews[button.dataset.moduleCalendarMode];
      if (view) calendarInstance?.changeView(view);
    }),
  );
  loadHomework();
})();
