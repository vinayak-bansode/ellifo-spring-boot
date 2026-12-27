(() => {
  const root = document.querySelector("[data-api-path]");
  if (!root) return;
  const $ = (selector, scope = root) => scope.querySelector(selector),
    loading = $("[data-module-loading]"),
    empty = $("[data-module-empty]"),
    emptyTitle = $("[data-module-empty-title]"),
    emptyCopy = $("[data-module-empty-copy]"),
    dataView = $("[data-module-data-view]"),
    wrap = $("[data-module-table-wrap]"),
    head = $("[data-module-head]"),
    body = $("[data-module-body]"),
    feedback = $("[data-module-feedback]"),
    search = $("[data-module-search]"),
    pageSizeInput = $("[data-module-page-size]"),
    addButton = $("[data-module-add]"),
    pagination = $("[data-module-pagination]"),
    homeworkControls = $("[data-module-calendar-controls]"),
    homeworkCalendar = $("[data-module-calendar]"),
    homeworkCalendarGrid = $("[data-module-calendar-grid]"),
    formDialog = document.querySelector("[data-module-dialog]"),
    form = $("[data-module-form]", formDialog),
    formFields = $("[data-module-dialog-fields]", formDialog),
    formError = $("[data-module-dialog-error]", formDialog),
    detailsDialog = document.querySelector("[data-module-details-dialog]"),
    detailsBody = $("[data-module-details-body]", detailsDialog),
    gradeDialog = document.querySelector("[data-module-grade-dialog]"),
    gradeForm = $("[data-module-grade-form]", gradeDialog);
  $("[data-module-grade-error]", gradeDialog);
  const lookupLabels = {
      standard_id: new Map(),
      subject_id: new Map(),
    },
    field = (name, label, type = "text", options = {}) => ({
      name: name,
      label: label,
      type: type,
      ...options,
    }),
    moduleConfig = {
      resource: "/homework/class",
      createResource: "/homework/create",
      title: "Homework",
      fields: [
        field("standard_id", "Class", "homework-class", {
          required: !0,
        }),
        field("subject_id", "Subject", "homework-subject", {
          required: !0,
        }),
        field("title", "Title", "text", {
          required: !0,
        }),
        field("description", "Description", "textarea"),
        field("due_date", "Due date", "date", {
          required: !0,
        }),
        field("total_marks", "Total marks", "number"),
        field("submission_type", "Submission type", "select", {
          options: ["SOFT_SUBMISSION", "HARD_SUBMISSION"],
        }),
        field("status", "Status", "select", {
          options: ["DRAFT", "PUBLISHED", "CLOSED"],
        }),
      ],
      actions: [
        {
          label: "Submissions and grading",
          submissions: !0,
        },
        {
          label: "Change due date",
          dueDate: !0,
        },
        {
          label: "Send reminder",
          method: "POST",
          path: (row) => `/homework/${row.id}/send-reminder`,
          confirm: "Send a reminder for this homework?",
        },
      ],
    },
    config = ((root.dataset.pagePath || "").split("?")[0], moduleConfig),
    state = {
      records: [],
      filtered: [],
      page: 1,
      size: config?.serverPagination ? 20 : Number(pageSizeInput?.value || 10),
      total: 0,
      sortKey: "",
      sortDirection: 1,
      editing: null,
      homeworkView: "calendar",
      homeworkCalendarMode: "month",
      homeworkSelectedDate: new Date(),
      homeworkMonth: new Date(
        new Date().getFullYear(),
        new Date().getMonth(),
        1,
      ),
      homeworkStandardId: "",
      homeworkSubjectId: "",
      homeworkClasses: [],
      homeworkSubjects: [],
    };
  config?.serverPagination && pageSizeInput && (pageSizeInput.value = "20");
  {
    ((homeworkControls.hidden = !1),
      homeworkControls
        .closest(".module-toolbar")
        ?.classList.add("homework-toolbar"),
      homeworkControls.append(addButton),
      $("[data-module-filters]")?.setAttribute("hidden", ""),
      pageSizeInput &&
        (pageSizeInput.closest(".module-page-size").hidden = !0));
    const exportButton = $("[data-module-export]");
    (exportButton && (exportButton.hidden = !0),
      search &&
        (search.placeholder =
          "Search by title, class, subject, or description…"),
      addButton &&
        (addButton.innerHTML =
          '<i class="iconsax icon-add-copy" aria-hidden="true"></i><span>Create homework</span>'));
  }
  const readable = (key) =>
      key
        .replace(/([a-z])([A-Z])/g, "$1 $2")
        .replace(/[_-]+/g, " ")
        .replace(/^./, (c) => c.toUpperCase()),
    format = (value) =>
      null == value || "" === value
        ? "—"
        : "object" == typeof value
          ? Array.isArray(value)
            ? `${value.length} items`
            : "[Details]"
          : "boolean" == typeof value
            ? value
              ? "Yes"
              : "No"
            : String(value),
    findRows = (value) => {
      if (Array.isArray(value)) return value;
      if (!value || "object" != typeof value) return [];
      for (const key of [
        "data",
        "items",
        "content",
        "results",
        "records",
        "rows",
      ]) {
        if (Array.isArray(value[key])) return value[key];
        if (value[key] && "object" == typeof value[key]) {
          const found = findRows(value[key]);
          if (found.length) return found;
        }
      }
      for (const child of Object.values(value))
        if (
          Array.isArray(child) &&
          child.every((item) => item && "object" == typeof item)
        )
          return child;
      return Object.keys(value).length ? [value] : [];
    },
    findFieldValue = (record, name) => {
      if (Object.hasOwn(record, name)) return record[name];
      const camel = name.replace(/_([a-z])/g, (_, c) => c.toUpperCase());
      return Object.hasOwn(record, camel) ? record[camel] : "";
    },
    showFeedback = (message, isError = !1) => {
      ((feedback.textContent = message),
        feedback.classList.toggle("error", isError),
        (feedback.hidden = !1));
    },
    showEmpty = (title, copy, keepTools = !1) => {
      ((emptyTitle.textContent = title),
        (emptyCopy.textContent = copy),
        (empty.hidden = !1),
        wrap && (wrap.hidden = !0),
        dataView && (dataView.hidden = !keepTools),
        pagination && (pagination.hidden = !0));
    };
  function idOf(record) {
    return record.id;
  }
  const apiUrl = (path) => `/api${path.startsWith("/") ? path : `/${path}`}`,
    filtersRoot = $("[data-module-filters]");
  async function request(path, options = {}) {
    const headers = new Headers(options.headers || {});
    (headers.set("Accept", "application/json"),
      !options.body ||
        options.body instanceof FormData ||
        headers.set("Content-Type", "application/json"));
    const response = await fetch(apiUrl(path), {
        credentials: "same-origin",
        ...options,
        headers: headers,
      }),
      payload = await response.json().catch(() => ({}));
    if (!response.ok || !1 === payload.success)
      throw new Error(
        payload.message || `Request failed (${response.status}).`,
      );
    return payload;
  }
  const classLabel = (item) =>
      [
        item.class_name || item.className || item.name || `Class ${item.id}`,
        item.section,
      ]
        .filter(Boolean)
        .join(" - "),
    subjectLabel = (item) =>
      item.name ||
      item.subject_name ||
      item.subjectName ||
      `Subject ${item.id}`;
  async function loadHomeworkOptions() {
    if (state.homeworkClasses.length && state.homeworkSubjects.length) return;
    const [classResult, subjectResult] = await Promise.allSettled([
      request("/standards/list"),
      request("/subjects/list"),
    ]);
    ("fulfilled" === classResult.status &&
      (state.homeworkClasses = findRows(
        classResult.value.data ?? classResult.value,
      )
        .filter((item) => null != item?.id)
        .map((item) => ({
          id: String(item.id),
          label: classLabel(item),
        }))),
      "fulfilled" === subjectResult.status &&
        (state.homeworkSubjects = findRows(
          subjectResult.value.data ?? subjectResult.value,
        )
          .filter((item) => null != item?.id)
          .map((item) => ({
            id: String(item.id),
            standardId: item.standard_id ?? item.standardId,
            label: subjectLabel(item),
          }))),
      populateHomeworkFilters());
  }
  function populateHomeworkFilters() {
    const classFilter = $("[data-module-class-filter]"),
      subjectFilter = $("[data-module-subject-filter]");
    if (!classFilter || !subjectFilter) return;
    (classFilter.replaceChildren(new Option("All classes", "")),
      state.homeworkClasses.forEach((item) =>
        classFilter.add(new Option(item.label, item.id)),
      ),
      (classFilter.value = state.homeworkStandardId));
    const chosen = Boolean(state.homeworkStandardId),
      subjects = state.homeworkSubjects.filter(
        (item) =>
          !chosen ||
          null == item.standardId ||
          String(item.standardId) === state.homeworkStandardId,
      );
    (subjectFilter.replaceChildren(
      new Option(chosen ? "All subjects" : "Select a class first", ""),
    ),
      subjects.forEach((item) =>
        subjectFilter.add(new Option(item.label, item.id)),
      ),
      (subjectFilter.disabled = !chosen),
      (subjectFilter.value = subjects.some(
        (item) => item.id === state.homeworkSubjectId,
      )
        ? state.homeworkSubjectId
        : ""));
  }
  function homeworkStatus(record) {
    const status = String(record.status || "").toUpperCase();
    if ("DRAFT" === status)
      return {
        label: "Draft",
        kind: "draft",
      };
    if ("CLOSED" === status)
      return {
        label: "Closed",
        kind: "closed",
      };
    if (Number(record.submitted_count || 0) > 0)
      return {
        label: "Submitted",
        kind: "submitted",
      };
    const due = new Date(record.due_date || record.dueDate || "");
    return !Number.isNaN(due.valueOf()) && due.valueOf() < Date.now()
      ? {
          label: "Overdue",
          kind: "overdue",
        }
      : {
          label: "Published",
          kind: "published",
        };
  }
  function homeworkDate(
    value,
    options = {
      month: "short",
      day: "2-digit",
      year: "numeric",
    },
  ) {
    const date = value instanceof Date ? value : new Date(value || "");
    return Number.isNaN(date.valueOf())
      ? "No due date"
      : new Intl.DateTimeFormat(void 0, options).format(date);
  }
  let searchTimer,
    homeworkCalendarInstance = null;
  function renderHomeworkCalendar() {
    const heading = $("[data-module-calendar-title]"),
      viewNames = {
        month: "dayGridMonth",
        week: "timeGridWeek",
        day: "timeGridDay",
      },
      eventContent = (arg) => {
        const record = arg.event.extendedProps.record,
          status = arg.event.extendedProps.status,
          card = document.createElement("article");
        card.className = `homework-calendar-card ${status.kind}`;
        const top = document.createElement("div");
        top.className = "homework-calendar-card-top";
        const time = document.createElement("span");
        ((time.className = "homework-calendar-time"),
          (time.textContent =
            arg.timeText ||
            (function (value) {
              const raw = String(value || ""),
                date = /^\d{4}-\d{2}-\d{2}$/.test(raw)
                  ? new Date(`${raw}T00:00:00`)
                  : new Date(raw);
              return Number.isNaN(date.valueOf())
                ? ""
                : new Intl.DateTimeFormat(void 0, {
                    hour: "2-digit",
                    minute: "2-digit",
                  }).format(date);
            })(record.due_date || record.dueDate) ||
            "12:00 AM"),
          top.append(time));
        const submittedCount = record.submitted_count ?? record.submittedCount,
          classSize = record.class_size ?? record.classSize;
        if (null != submittedCount) {
          const count = document.createElement("span");
          ((count.className = "homework-submission-count"),
            (count.textContent = classSize
              ? `${submittedCount}/${classSize}`
              : String(submittedCount)),
            (count.title = `${submittedCount} students submitted`),
            top.append(count));
        }
        if (!1 !== config.allowEdit) {
          const edit = document.createElement("button");
          ((edit.type = "button"),
            (edit.className = "homework-pill-action"),
            (edit.title = "Edit homework"),
            edit.setAttribute("aria-label", "Edit homework"),
            (edit.innerHTML =
              '<i class="iconsax icon-edit-copy" aria-hidden="true"></i>'),
            edit.addEventListener("click", (event) => {
              (event.stopPropagation(), openForm(record));
            }),
            top.append(edit));
        }
        if (!1 !== config.allowDelete) {
          const remove = document.createElement("button");
          ((remove.type = "button"),
            (remove.className = "homework-pill-action"),
            (remove.title = "Delete homework"),
            remove.setAttribute("aria-label", "Delete homework"),
            (remove.innerHTML =
              '<i class="iconsax icon-trash-copy" aria-hidden="true"></i>'),
            remove.addEventListener("click", (event) => {
              (event.stopPropagation(), removeRecord(record));
            }),
            top.append(remove));
        }
        const className = document.createElement("strong");
        ((className.className = "homework-calendar-class"),
          (className.textContent =
            record.standard_name ||
            record.standardName ||
            record.class_name ||
            record.className ||
            "Class"));
        const title = document.createElement("span");
        return (
          (title.className = "homework-calendar-title"),
          (title.textContent = `${record.subject_name || record.subjectName ? `${record.subject_name || record.subjectName} · ` : ""}${record.title || "Untitled homework"}`),
          (title.title = title.textContent),
          card.append(top, className, title),
          {
            domNodes: [card],
          }
        );
      };
    if (!homeworkCalendarInstance) {
      if (!window.FullCalendar?.Calendar)
        return (
          (heading.textContent = "Calendar library unavailable"),
          void homeworkCalendarGrid.replaceChildren()
        );
      ((homeworkCalendarInstance = new FullCalendar.Calendar(
        homeworkCalendarGrid,
        {
          initialView: viewNames[state.homeworkCalendarMode] || "dayGridMonth",
          initialDate: state.homeworkSelectedDate,
          firstDay: 1,
          height: "auto",
          headerToolbar: !1,
          dayMaxEvents: !1,
          expandRows: !1,
          fixedWeekCount: !1,
          eventDisplay: "block",
          eventContent: eventContent,
          eventClick: (info) => {
            const record = info.event.extendedProps.record;
            window.location.assign(
              `/homework/detail/${encodeURIComponent(idOf(record))}`,
            );
          },
          datesSet: (info) => {
            const currentDate = info.view.currentStart;
            ((state.homeworkSelectedDate = new Date(
              info.view.calendar.getDate(),
            )),
              (state.homeworkMonth = new Date(
                currentDate.getFullYear(),
                currentDate.getMonth(),
                1,
              )),
              (state.homeworkCalendarMode =
                "timeGridDay" === info.view.type
                  ? "day"
                  : "timeGridWeek" === info.view.type
                    ? "week"
                    : "month"),
              (heading.textContent =
                "day" === state.homeworkCalendarMode
                  ? homeworkDate(state.homeworkSelectedDate, {
                      weekday: "long",
                      month: "long",
                      day: "numeric",
                      year: "numeric",
                    })
                  : "week" === state.homeworkCalendarMode
                    ? `${homeworkDate(info.view.activeStart, {
                        month: "short",
                        day: "numeric",
                      })} – ${homeworkDate(
                        new Date(info.view.activeEnd.valueOf() - 864e5),
                        {
                          month: "short",
                          day: "numeric",
                          year: "numeric",
                        },
                      )}`
                    : new Intl.DateTimeFormat(void 0, {
                        month: "long",
                        year: "numeric",
                      }).format(currentDate)),
              document
                .querySelectorAll("[data-module-calendar-mode]")
                .forEach((button) => {
                  const active =
                    button.dataset.moduleCalendarMode ===
                    state.homeworkCalendarMode;
                  (button.classList.toggle("active", active),
                    button.setAttribute("aria-pressed", String(active)));
                }));
          },
        },
      )),
        homeworkCalendarInstance.render());
    }
    const desiredView = viewNames[state.homeworkCalendarMode] || "dayGridMonth";
    (homeworkCalendarInstance.view.type !== desiredView &&
      homeworkCalendarInstance.changeView(desiredView),
      homeworkCalendarInstance.gotoDate(state.homeworkSelectedDate),
      homeworkCalendarInstance.removeAllEvents(),
      homeworkCalendarInstance.addEventSource(
        state.filtered
          .map((record) => {
            const rawDate = record.due_date || record.dueDate,
              date =
                rawDate instanceof Date ? rawDate : new Date(rawDate || "");
            if (Number.isNaN(date.valueOf())) return null;
            const status = homeworkStatus(record);
            return {
              id: String(
                idOf(record) ?? `${record.title}-${date.toISOString()}`,
              ),
              title: record.title || "Untitled homework",
              start: date,
              allDay: !0,
              classNames: [`homework-event-${status.kind}`],
              extendedProps: {
                record: record,
                status: status,
              },
            };
          })
          .filter(Boolean),
      ));
  }
  function render() {
    {
      const query = (search?.value || "").trim().toLocaleLowerCase();
      return (
        (state.filtered = state.records.filter((record) => {
          if (
            state.homeworkStandardId &&
            String(record.standard_id ?? record.standardId) !==
              state.homeworkStandardId
          )
            return !1;
          if (
            state.homeworkSubjectId &&
            String(record.subject_id ?? record.subjectId) !==
              state.homeworkSubjectId
          )
            return !1;
          const searchable = [
            record.title,
            record.description,
            record.standard_name,
            record.standardName,
            record.subject_name,
            record.subjectName,
            homeworkDate(record.due_date || record.dueDate),
            homeworkStatus(record).label,
          ]
            .join(" ")
            .toLocaleLowerCase();
          return !query || searchable.includes(query);
        })),
        void (function () {
          dataView.hidden = !1;
          const pageCount = Math.max(
            1,
            Math.ceil(state.filtered.length / state.size),
          );
          state.page = Math.min(state.page, pageCount);
          const start = (state.page - 1) * state.size,
            rows = state.filtered.slice(start, start + state.size);
          ((empty.hidden =
            state.filtered.length > 0 || "calendar" === state.homeworkView),
            (emptyTitle.textContent = state.records.length
              ? "No matching homework"
              : "No homework yet"),
            (emptyCopy.textContent = state.records.length
              ? "Change the search or class filters and try again."
              : "Create an assignment to add the first homework item."),
            (homeworkCalendar.hidden = "calendar" !== state.homeworkView),
            (wrap.hidden =
              "list" !== state.homeworkView || !state.filtered.length),
            (pagination.hidden =
              "list" !== state.homeworkView || !state.filtered.length),
            ($("[data-module-page-summary]").textContent = state.filtered.length
              ? `Showing ${start + 1}–${Math.min(start + state.size, state.filtered.length)} of ${state.filtered.length}`
              : "Showing 0 homework items"),
            ($("[data-module-page-label]").textContent =
              `Page ${state.page} of ${pageCount}`),
            ($("[data-module-previous]").disabled = state.page <= 1),
            ($("[data-module-next]").disabled = state.page >= pageCount),
            document
              .querySelectorAll("[data-module-calendar-view]")
              .forEach((button) => {
                const active =
                  button.dataset.moduleCalendarView === state.homeworkView;
                (button.classList.toggle("active", active),
                  button.setAttribute("aria-pressed", String(active)));
              }),
            head.replaceChildren(),
            body.replaceChildren(),
            [
              "Title",
              "Class",
              "Subject",
              "Due date",
              "Total marks",
              "Status",
              "Actions",
            ].forEach((label) => {
              const th = document.createElement("th");
              ((th.textContent = label), head.append(th));
            }),
            rows.forEach((record) => {
              const row = document.createElement("tr"),
                titleCell = document.createElement("td");
              titleCell.className = "homework-title-cell";
              const title = document.createElement("strong");
              if (
                ((title.textContent = record.title || "Untitled homework"),
                titleCell.append(title),
                record.description)
              ) {
                const description = document.createElement("small");
                ((description.textContent = record.description),
                  titleCell.append(description));
              }
              row.append(titleCell);
              const classCell = document.createElement("td");
              ((classCell.textContent =
                record.standard_name || record.standardName || "—"),
                row.append(classCell));
              const subjectCell = document.createElement("td");
              ((subjectCell.textContent =
                record.subject_name || record.subjectName || "—"),
                row.append(subjectCell));
              const dueCell = document.createElement("td");
              ((dueCell.textContent = homeworkDate(
                record.due_date || record.dueDate,
              )),
                row.append(dueCell));
              const marksCell = document.createElement("td");
              ((marksCell.textContent = format(
                record.total_marks ?? record.totalMarks,
              )),
                row.append(marksCell));
              const statusCell = document.createElement("td"),
                status = homeworkStatus(record),
                badge = document.createElement("span");
              ((badge.className = `homework-status ${status.kind}`),
                (badge.textContent = status.label),
                statusCell.append(badge),
                row.append(statusCell));
              const actions = document.createElement("td");
              actions.className = "module-row-actions homework-row-actions";
              const view = document.createElement("button");
              if (
                ((view.type = "button"),
                (view.className = "homework-icon-action"),
                (view.title = "View submissions"),
                view.setAttribute("aria-label", "View submissions"),
                (view.innerHTML =
                  '<i class="iconsax icon-eye-copy" aria-hidden="true"></i>'),
                view.addEventListener("click", () =>
                  showHomeworkSubmissions(record),
                ),
                actions.append(view),
                !1 !== config.allowEdit)
              ) {
                const edit = document.createElement("button");
                ((edit.type = "button"),
                  (edit.className = "homework-icon-action"),
                  (edit.title = "Edit homework"),
                  edit.setAttribute("aria-label", "Edit homework"),
                  (edit.innerHTML =
                    '<i class="iconsax icon-edit-copy" aria-hidden="true"></i>'),
                  edit.addEventListener("click", () => openForm(record)),
                  actions.append(edit));
              }
              for (const action of config.actions || []) {
                const button = document.createElement("button");
                ((button.type = "button"),
                  (button.className = "homework-icon-action"),
                  (button.title = action.label),
                  button.setAttribute("aria-label", action.label),
                  (button.textContent = action.submissions
                    ? "⋯"
                    : action.dueDate
                      ? "↻"
                      : "↗"),
                  button.addEventListener("click", () =>
                    runAction(action, record),
                  ),
                  actions.append(button));
              }
              if (!1 !== config.allowDelete) {
                const remove = document.createElement("button");
                ((remove.type = "button"),
                  (remove.className = "homework-icon-action danger"),
                  (remove.title = "Delete homework"),
                  remove.setAttribute("aria-label", "Delete homework"),
                  (remove.innerHTML =
                    '<i class="iconsax icon-trash-copy" aria-hidden="true"></i>'),
                  remove.addEventListener("click", () => removeRecord(record)),
                  actions.append(remove));
              }
              (row.append(actions), body.append(row));
            }),
            "calendar" === state.homeworkView && renderHomeworkCalendar());
        })()
      );
    }
  }
  async function showDetails(record, forceFetch = !1) {
    let details = record;
    if (forceFetch && null != idOf(record))
      try {
        const response = await request(
          `${config.resource}/${encodeURIComponent(idOf(record))}`,
        );
        details = responseData(response);
      } catch (error) {
        return void showFeedback(
          error.message || "Could not load record details.",
          !0,
        );
      }
    (($("[data-module-details-title]", detailsDialog).textContent =
      `${config?.title || "Record"} ${idOf(details) ?? ""}`.trim()),
      detailsBody.replaceChildren());
    {
      $("[data-module-details-title]", detailsDialog).textContent =
        details.title || "Homework details";
      const grid = document.createElement("dl");
      grid.className = "homework-details-grid";
      const status = homeworkStatus(details);
      ([
        ["Class", details.standard_name || details.standardName || "—"],
        ["Subject", details.subject_name || details.subjectName || "—"],
        ["Due date", homeworkDate(details.due_date || details.dueDate)],
        ["Total marks", format(details.total_marks ?? details.totalMarks)],
        ["Status", status.label],
        [
          "Submissions",
          `${details.submitted_count ?? 0} / ${details.class_size ?? 0}`,
        ],
        ["Description", details.description || "No description"],
      ].forEach(([label, value]) => {
        const group = document.createElement("div"),
          term = document.createElement("dt");
        term.textContent = label;
        const description = document.createElement("dd");
        ((description.textContent = value),
          group.append(term, description),
          grid.append(group));
      }),
        detailsBody.append(grid));
    }
    detailsDialog.showModal();
  }
  function showHomeworkSubmissions(homework) {
    window.location.assign(
      `/homework/detail/${encodeURIComponent(idOf(homework))}`,
    );
  }
  async function appendFormField(definition, record) {
    const label = document.createElement("label");
    label.className = "module-form-field";
    const caption = document.createElement("span");
    ((caption.textContent = definition.label), label.append(caption));
    const value = findFieldValue(record || {}, definition.name);
    let input;
    if (
      ("textarea" === definition.type || "json" === definition.type
        ? ((input = document.createElement("textarea")),
          (input.rows = "json" === definition.type ? 5 : 3),
          "json" === definition.type && value && "object" == typeof value
            ? (input.value = JSON.stringify(value, null, 2))
            : (input.value = null == value ? "" : String(value)))
        : ((input = document.createElement("select")),
          input.append(new Option("Select class", "")),
          state.homeworkClasses.forEach((item) =>
            input.add(new Option(item.label, item.id)),
          ),
          (input.value = null == value ? "" : String(value))),
      (input.name = definition.name),
      ("homework-class" !== definition.type &&
        "homework-subject" !== definition.type) ||
        (input.dataset.homeworkField = definition.name),
      definition.required && (input.required = !0),
      label.append(input),
      definition.hint)
    ) {
      const hint = document.createElement("small");
      ((hint.textContent = definition.hint), label.append(hint));
    }
    formFields.append(label);
  }
  async function openForm(record = null, prefill = {}) {
    if (config) {
      (await loadHomeworkOptions(),
        (state.editing = record),
        form.reset(),
        formFields.replaceChildren(),
        (formError.hidden = !0),
        ($("[data-module-dialog-title]", formDialog).textContent =
          `${record ? "Edit" : "Add"} ${config.title}`),
        ($("[data-module-dialog-save]", formDialog).textContent = record
          ? "Save changes"
          : "Create"));
      for (const definition of record && config.editFields
        ? config.editFields
        : config.fields)
        (config.fixed && Object.hasOwn(config.fixed, definition.name)) ||
          (await appendFormField(definition, record));
      {
        const classSelect = form.elements.namedItem("standard_id"),
          subjectSelect = form.elements.namedItem("subject_id");
        classSelect?.addEventListener("change", () => {
          (subjectSelect.replaceChildren(new Option("Select subject", "")),
            state.homeworkSubjects
              .filter(
                (item) =>
                  null == item.standardId ||
                  String(item.standardId) === String(classSelect.value),
              )
              .forEach((item) =>
                subjectSelect.add(new Option(item.label, item.id)),
              ),
            (subjectSelect.value = ""));
        });
      }
      formDialog.showModal();
    }
  }
  async function removeRecord(record) {
    if (
      confirm(
        `Delete this ${config.title.toLowerCase()}? This cannot be undone.`,
      )
    )
      try {
        const operation = config.delete
          ? config.delete(record)
          : {
              method: "DELETE",
              path: `${config.resource}/${encodeURIComponent(idOf(record))}`,
            };
        (await request(operation.path, {
          method: operation.method,
        }),
          await load(),
          showFeedback(`${config.title} deleted.`));
      } catch (error) {
        showFeedback(error.message || "Could not delete this record.", !0);
      }
  }
  async function runAction(action, record) {
    if (!action.confirm || confirm(action.confirm))
      try {
        return void (await showHomeworkSubmissions(record));
      } catch (error) {
        showFeedback(error.message || `${action.label} failed.`, !0);
      }
  }
  async function load() {
    const unavailableReason = root.dataset.unavailableReason;
    if (unavailableReason)
      return (
        showEmpty("Feature unavailable", unavailableReason),
        void (loading.hidden = !0)
      );
    ((loading.hidden = !1),
      (empty.hidden = !0),
      (dataView.hidden = !0),
      (feedback.hidden = !0));
    try {
      await loadHomeworkOptions();
      let requestPath = root.dataset.apiPath;
      if (config?.serverPagination || config?.filters?.length) {
        const [path, existingQuery = ""] = requestPath.split("?", 2),
          params = new URLSearchParams(existingQuery);
        config.serverPagination &&
          (params.set("page", String(state.page)),
          params.set("limit", String(state.size)),
          search?.value.trim()
            ? params.set("search", search.value.trim())
            : params.delete("search"));
        for (const control of filtersRoot?.querySelectorAll(
          "[data-module-filter]",
        ) || [])
          control.value
            ? params.set(control.dataset.moduleFilter, control.value)
            : params.delete(control.dataset.moduleFilter);
        requestPath = `${path}?${params.toString()}`;
      }
      const response = await fetch(apiUrl(requestPath), {
          headers: {
            Accept: "application/json",
          },
          credentials: "same-origin",
        }),
        payload = await response.json().catch(() => ({}));
      if (!response.ok || !1 === payload.success)
        throw new Error(
          payload.message || `Could not load records (${response.status}).`,
        );
      const data = payload.data ?? payload;
      ((state.records = findRows(data).filter(
        (item) => item && "object" == typeof item && !Array.isArray(item),
      )),
        [
          "/events",
          "/academic-planner",
          "/academic-planner/list",
          "/academic-planner/form",
          "/academic-planner/detail",
        ].includes(root.dataset.pagePath) &&
          (state.records = state.records.filter((item) =>
            ["event", "announcement"].includes(
              String(item.type ?? "").toLowerCase(),
            ),
          )));
      const totalValue =
        payload.pagination?.total ??
        data?.pagination?.total ??
        payload.meta?.total;
      ((state.total = Number.isFinite(Number(totalValue))
        ? Number(totalValue)
        : state.records.length),
        (addButton.hidden = !config || !1 === config.allowCreate),
        render());
      const pagePath = root.dataset.pagePath,
        detailRoute =
          "/academic-planner/detail" === pagePath ||
          "/transport/routes/detail" === pagePath ||
          "/transport/trips/detail" === pagePath;
      if (
        ("/academic-planner/form" !== pagePath &&
          "/transport/routes/form" !== pagePath) ||
        root.dataset.routeHandled
      ) {
        if (detailRoute && !root.dataset.routeHandled) {
          root.dataset.routeHandled = "true";
          const recordId = root.dataset.recordId,
            record =
              state.records.find((item) => String(idOf(item)) === recordId) ||
              state.records[0];
          record && "/academic-planner/detail" === pagePath
            ? await showDetails(
                {
                  id: Number(recordId),
                },
                !0,
              )
            : record
              ? await showDetails(record)
              : showFeedback("Choose an event or announcement to view.", !0);
        }
      } else {
        root.dataset.routeHandled = "true";
        const recordId = root.dataset.recordId;
        if (recordId)
          try {
            const record = state.records.find(
              (item) => String(idOf(item)) === recordId,
            );
            if (record) openForm(record);
            else if ("/academic-planner/form" === pagePath) {
              const result = await request(
                `/academic-planner/${encodeURIComponent(recordId)}`,
              );
              openForm(result.data ?? result);
            } else
              showFeedback(
                "That transport route could not be found in the current school account.",
                !0,
              );
          } catch (error) {
            showFeedback(
              error.message || "Could not load this event or announcement.",
              !0,
            );
          }
        else openForm();
      }
    } catch (error) {
      (showEmpty(
        "Could not load this page",
        error.message || "The data service is unavailable. Try again.",
      ),
        showFeedback(error.message || "Request failed.", !0));
    } finally {
      loading.hidden = !0;
    }
  }
  (search?.addEventListener("input", () => {
    ((state.page = 1),
      config?.serverPagination
        ? (clearTimeout(searchTimer), (searchTimer = setTimeout(load, 250)))
        : render());
  }),
    $("[data-module-class-filter]")?.addEventListener("change", (event) => {
      ((state.homeworkStandardId = event.target.value),
        (state.homeworkSubjectId = ""),
        (state.page = 1),
        populateHomeworkFilters(),
        render());
    }),
    $("[data-module-subject-filter]")?.addEventListener("change", (event) => {
      ((state.homeworkSubjectId = event.target.value),
        (state.page = 1),
        render());
    }),
    document
      .querySelectorAll("[data-module-calendar-view]")
      .forEach((button) => {
        button.addEventListener("click", () => {
          ((state.homeworkView = button.dataset.moduleCalendarView), render());
        });
      }),
    document.querySelectorAll("[data-module-calendar-mode]").forEach((button) =>
      button.addEventListener("click", () => {
        ((state.homeworkCalendarMode = button.dataset.moduleCalendarMode),
          homeworkCalendarInstance
            ? homeworkCalendarInstance.changeView(
                {
                  month: "dayGridMonth",
                  week: "timeGridWeek",
                  day: "timeGridDay",
                }[state.homeworkCalendarMode],
              )
            : renderHomeworkCalendar());
      }),
    ),
    $("[data-module-calendar-previous]")?.addEventListener("click", () =>
      homeworkCalendarInstance?.prev(),
    ),
    $("[data-module-calendar-next]")?.addEventListener("click", () =>
      homeworkCalendarInstance?.next(),
    ),
    $("[data-module-calendar-today]")?.addEventListener("click", () =>
      homeworkCalendarInstance?.today(),
    ),
    filtersRoot?.addEventListener("change", () => {
      ((state.page = 1), load());
    }),
    pageSizeInput?.addEventListener("change", () => {
      ((state.size = Math.max(1, Number(pageSizeInput.value) || 10)),
        (state.page = 1),
        config?.serverPagination ? load() : render());
    }),
    $("[data-module-previous]")?.addEventListener("click", () => {
      ((state.page = Math.max(1, state.page - 1)),
        config?.serverPagination ? load() : render());
    }),
    $("[data-module-next]")?.addEventListener("click", () => {
      ((state.page += 1), config?.serverPagination ? load() : render());
    }),
    document.querySelectorAll("[data-module-refresh]").forEach((button) =>
      button.addEventListener("click", () => {
        (config?.serverPagination && (state.page = 1), load());
      }),
    ),
    $("[data-module-export]")?.addEventListener("click", async function () {
      const records = state.filtered;
      if (!records.length) return;
      const keys = [...new Set(records.flatMap(Object.keys))].filter(
          (key) => !["extra_data", "schema_data"].includes(key),
        ),
        table = document.createElement("table"),
        header = document.createElement("tr");
      for (const key of keys) {
        const cell = document.createElement("th");
        ((cell.textContent = readable(key)), header.append(cell));
      }
      table.append(header);
      for (const record of records) {
        const row = document.createElement("tr");
        for (const key of keys) {
          const cell = document.createElement("td");
          ((cell.textContent = format(record[key])), row.append(cell));
        }
        table.append(row);
      }
      const html = `<html><head><meta charset="utf-8"></head><body>${table.outerHTML}</body></html>`,
        blob = new Blob([`\ufeff${html}`], {
          type: "application/vnd.ms-excel;charset=utf-8",
        }),
        url = URL.createObjectURL(blob),
        link = document.createElement("a");
      ((link.href = url),
        (link.download = `${(config?.title || "records").toLowerCase().replace(/[^a-z0-9]+/g, "-")}.xls`),
        document.body.append(link),
        link.click(),
        link.remove(),
        URL.revokeObjectURL(url));
    }),
    addButton?.addEventListener("click", () => openForm()),
    form?.addEventListener("submit", async function (event) {
      if ((event.preventDefault(), !form.reportValidity())) return;
      const button = $("[data-module-dialog-save]", formDialog);
      ((button.disabled = !0), (formError.hidden = !0));
      try {
        const data = await (async function (data) {
            for (const definition of state.editing && config.editFields
              ? config.editFields
              : config.fields) {
              if ("files" === definition.type) {
                const input = form.elements.namedItem(definition.name),
                  files = [...(input?.files || [])];
                if (files.length > 10)
                  throw new Error("Choose no more than 10 attachments.");
                const existing = findFieldValue(
                  state.editing || {},
                  definition.name,
                );
                if (
                  ((data[definition.name] = Array.isArray(existing)
                    ? [...existing]
                    : []),
                  !files.length)
                )
                  continue;
                const body = new FormData();
                files.forEach((file) =>
                  body.append(definition.fileField || "files", file),
                );
                const result = await request(definition.uploadPath, {
                    method: "POST",
                    body: body,
                  }),
                  uploaded = result.data?.data ?? result.data ?? [];
                if (!Array.isArray(uploaded))
                  throw new Error(
                    "The server returned an invalid attachment response.",
                  );
                data[definition.name].push(...uploaded);
                continue;
              }
              if ("file" !== definition.type) continue;
              const input = form.elements.namedItem(definition.name),
                file = input?.files?.[0];
              if (!file) continue;
              const body = new FormData();
              body.append(definition.fileField || "file", file);
              const result = await request(definition.uploadPath, {
                  method: "POST",
                  body: body,
                }),
                uploaded = result.data?.data ?? result.data ?? result;
              for (const key of [
                "file_url",
                "file_name",
                "file_type",
                "file_size",
              ])
                null != uploaded[key] && (data[key] = uploaded[key]);
            }
            return data;
          })(
            (function () {
              const data = {
                ...(config.fixed || {}),
              };
              for (const definition of state.editing && config.editFields
                ? config.editFields
                : config.fields) {
                if (
                  config.fixed &&
                  Object.hasOwn(config.fixed, definition.name)
                )
                  continue;
                const input = form.elements.namedItem(definition.name);
                if (!input) continue;
                if ("file" === definition.type || "files" === definition.type)
                  continue;
                let value;
                if ("checkbox" === definition.type) value = input.checked;
                else if ("json" === definition.type) {
                  if (!input.value.trim()) continue;
                  try {
                    value = JSON.parse(input.value);
                  } catch {
                    throw new Error(
                      `${definition.label} must contain valid JSON.`,
                    );
                  }
                } else
                  value = [
                    "number",
                    "lookup",
                    "homework-class",
                    "homework-subject",
                  ].includes(definition.type)
                    ? "" === input.value.trim()
                      ? null
                      : Number(input.value)
                    : "" === input.value.trim()
                      ? null
                      : input.value.trim();
                (null !== value ||
                  definition.required ||
                  "checkbox" === definition.type) &&
                  (data[definition.name] = value);
              }
              return data;
            })(),
          ),
          recordId = state.editing ? idOf(state.editing) : null,
          path =
            null == recordId
              ? "function" == typeof config.createResource
                ? config.createResource(data)
                : config.createResource || config.resource
              : `${config.updateResource || config.resource}/${encodeURIComponent(recordId)}`;
        (null != recordId &&
          "POST" === config.updateMethod &&
          (data.id = recordId),
          await request(
            null != recordId && "POST" === config.updateMethod
              ? config.updateResource || config.resource
              : path,
            {
              method:
                null == recordId
                  ? config.createMethod || "POST"
                  : config.updateMethod || "PUT",
              body: JSON.stringify(data),
            },
          ),
          formDialog.close(),
          await load(),
          showFeedback(
            `${config.title} ${null == recordId ? "created" : "updated"} successfully.`,
          ));
      } catch (error) {
        ((formError.textContent =
          error.message || "Could not save this record."),
          (formError.hidden = !1));
      } finally {
        button.disabled = !1;
      }
    }),
    $("[data-module-dialog-close]")?.addEventListener("click", () =>
      formDialog.close(),
    ),
    $("[data-module-dialog-cancel]")?.addEventListener("click", () =>
      formDialog.close(),
    ),
    $("[data-module-details-close]")?.addEventListener("click", () =>
      detailsDialog.close(),
    ),
    $("[data-module-details-dismiss]")?.addEventListener("click", () =>
      detailsDialog.close(),
    ),
    gradeForm?.addEventListener("submit", async function (event) {
      event.preventDefault();
    }),
    $("[data-module-grade-close]")?.addEventListener("click", () =>
      gradeDialog.close(),
    ),
    $("[data-module-grade-cancel]")?.addEventListener("click", () =>
      gradeDialog.close(),
    ),
    [formDialog, detailsDialog, gradeDialog].forEach((dialog) =>
      dialog?.addEventListener("click", (event) => {
        event.target === dialog && dialog.close();
      }),
    ),
    (function () {
      if (filtersRoot) {
        filtersRoot.replaceChildren();
        for (const definition of config?.filters || []) {
          const label = document.createElement("label");
          label.className = "module-filter";
          const caption = document.createElement("span");
          let control;
          if (
            ((caption.textContent = definition.label),
            "select" === definition.type || "lookup" === definition.type)
          ) {
            control = document.createElement("select");
            const blank = document.createElement("option");
            ((blank.value = ""),
              (blank.textContent = "All"),
              control.append(blank));
            for (const option of definition.options || []) {
              const item = document.createElement("option");
              ((item.value = option),
                (item.textContent = readable(option)),
                control.append(item));
            }
          } else
            ((control = document.createElement("input")),
              (control.type = definition.type || "text"));
          ((control.dataset.moduleFilter = definition.name),
            control.setAttribute("aria-label", definition.label),
            label.append(caption, control),
            filtersRoot.append(label),
            "lookup" === definition.type &&
              request(definition.lookupPath)
                .then((payload) => {
                  const rows = findRows(payload.data ?? payload);
                  for (const row of rows) {
                    const id = row.id ?? row.standard_id ?? row.subject_id;
                    if (null == id) continue;
                    definition.name in lookupLabels &&
                      lookupLabels[definition.name].set(
                        String(id),
                        definition.lookupLabel(row) ||
                          `${definition.label} ${id}`,
                      );
                    const option = document.createElement("option");
                    ((option.value = String(id)),
                      (option.textContent =
                        definition.lookupLabel(row) ||
                        `${definition.label} ${id}`),
                      control.append(option));
                  }
                  dataView.hidden || render();
                })
                .catch(() => {
                  ((control.disabled = !0),
                    (control.title = `${definition.label} filter is unavailable for this role.`));
                }));
        }
      }
    })(),
    load());
})();
