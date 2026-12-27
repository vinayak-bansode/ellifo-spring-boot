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
    examControls = $("[data-module-calendar-controls]"),
    examCalendar = $("[data-module-calendar]"),
    examCalendarGrid = $("[data-module-calendar-grid]"),
    formDialog = document.querySelector("[data-module-dialog]"),
    form = $("[data-module-form]", formDialog),
    formFields = $("[data-module-dialog-fields]", formDialog),
    formError = $("[data-module-dialog-error]", formDialog),
    detailsDialog = document.querySelector("[data-module-details-dialog]"),
    detailsBody = $("[data-module-details-body]", detailsDialog);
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
      resource: "/exams/list",
      createResource: "/exams/create",
      title: "Exam",
      filters: [
        field("standard_id", "Class", "lookup", {
          lookupPath: "/standards/list",
          lookupLabel: (row) =>
            [row.class_name ?? row.className ?? row.name, row.section]
              .filter(Boolean)
              .join(" - "),
        }),
        field("subject_id", "Subject", "lookup", {
          lookupPath: "/subjects/list",
          lookupLabel: (row) => row.name ?? row.title ?? `Subject ${row.id}`,
        }),
      ],
      fields: [
        field("academic_year_id", "Academic year ID", "number"),
        field("standard_id", "Class", "lookup", {
          lookupPath: "/standards/list",
          lookupLabel: (row) =>
            [row.class_name ?? row.className ?? row.name, row.section]
              .filter(Boolean)
              .join(" - "),
          required: !0,
        }),
        field("subject_id", "Subject", "lookup", {
          lookupPath: "/subjects/list",
          lookupLabel: (row) => row.name ?? row.title ?? `Subject ${row.id}`,
          required: !0,
        }),
        field("title", "Title", "text", {
          required: !0,
        }),
        field("exam_code", "Exam code"),
        field("exam_type", "Exam type", "select", {
          required: !0,
          options: [
            "UNIT_TEST",
            "MONTHLY",
            "QUARTERLY",
            "HALF_YEARLY",
            "ANNUAL",
            "CUSTOM",
          ],
        }),
        field("description", "Description", "textarea"),
        field("max_marks", "Maximum marks", "number", {
          required: !0,
          step: "0.01",
        }),
        field("start_date", "Start date", "date", {
          required: !0,
        }),
        field("end_date", "End date", "date", {
          required: !0,
        }),
        field("result_publish_date", "Result publish date", "date"),
        field("status", "Status", "select", {
          options: ["DRAFT", "ACTIVE", "COMPLETED", "PUBLISHED"],
        }),
      ],
      actions: [
        {
          label: "Enter marks",
          results: !0,
        },
        {
          label: "Calculate results",
          method: "POST",
          path: (row) => `/exam-results/calculate/${row.id}`,
          confirm: "Calculate result totals for this exam?",
          details: !0,
        },
        {
          label: "Publish results",
          method: "POST",
          path: (row) => `/exams/${row.id}/publish-results`,
          confirm: "Publish results for this exam?",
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
      examView: "calendar",
      examCalendarMode: "month",
      examSelectedDate: new Date(),
      examMonth: new Date(new Date().getFullYear(), new Date().getMonth(), 1),
      examStandardId: "",
      examSubjectId: "",
      examClasses: [],
      examSubjects: [],
    };
  (config?.serverPagination && pageSizeInput && (pageSizeInput.value = "20"),
    (examControls.hidden = false),
    (state.examView = "calendar"),
    examControls.closest(".module-toolbar")?.classList.add("exam-toolbar"),
    pageSizeInput && (pageSizeInput.closest(".module-page-size").hidden = !0),
    search &&
      (search.placeholder = "Search exams by title, class, subject, or type…"),
    addButton &&
      (addButton.innerHTML =
        '<i class="iconsax icon-add-copy" aria-hidden="true"></i><span>Create exam</span>'));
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
  function examDate(
    value,
    options = { month: "short", day: "2-digit", year: "numeric" },
  ) {
    const date = value instanceof Date ? value : new Date(value || "");
    return Number.isNaN(date.valueOf())
      ? "No due date"
      : new Intl.DateTimeFormat(undefined, options).format(date);
  }
  let searchTimer,
    examCalendarInstance = null;
  function renderExamCalendar() {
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
        card.className = `homework-calendar-card ${status.kind} exam-calendar-card`;
        const top = document.createElement("div");
        top.className = "homework-calendar-card-top";
        const time = document.createElement("span");
        ((time.className = "homework-calendar-time"),
          (time.textContent =
            record.exam_type || record.examType || status.label),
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
          (title.textContent = `${record.subject_name || record.subjectName ? `${record.subject_name || record.subjectName} · ` : ""}${record.title || "Untitled exam"}`),
          (title.title = title.textContent),
          card.append(top, className, title),
          {
            domNodes: [card],
          }
        );
      };
    if (!examCalendarInstance) {
      if (!window.FullCalendar?.Calendar)
        return (
          (heading.textContent = "Calendar library unavailable"),
          void examCalendarGrid.replaceChildren()
        );
      ((examCalendarInstance = new FullCalendar.Calendar(examCalendarGrid, {
        initialView: viewNames[state.examCalendarMode] || "dayGridMonth",
        initialDate: state.examSelectedDate,
        firstDay: 1,
        height: "auto",
        headerToolbar: !1,
        dayMaxEvents: !1,
        expandRows: !1,
        fixedWeekCount: !1,
        eventDisplay: "block",
        eventContent: eventContent,
        eventClick: (info) => {
          showDetails(info.event.extendedProps.record);
        },
        datesSet: (info) => {
          const currentDate = info.view.currentStart;
          ((state.examSelectedDate = new Date(info.view.calendar.getDate())),
            (state.examMonth = new Date(
              currentDate.getFullYear(),
              currentDate.getMonth(),
              1,
            )),
            (state.examCalendarMode =
              "timeGridDay" === info.view.type
                ? "day"
                : "timeGridWeek" === info.view.type
                  ? "week"
                  : "month"),
            (heading.textContent =
              "day" === state.examCalendarMode
                ? examDate(state.examSelectedDate, {
                    weekday: "long",
                    month: "long",
                    day: "numeric",
                    year: "numeric",
                  })
                : "week" === state.examCalendarMode
                  ? `${examDate(info.view.activeStart, {
                      month: "short",
                      day: "numeric",
                    })} – ${examDate(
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
                  button.dataset.examCalendarMode === state.examCalendarMode;
                (button.classList.toggle("active", active),
                  button.setAttribute("aria-pressed", String(active)));
              }));
        },
      })),
        examCalendarInstance.render());
    }
    const desiredView = viewNames[state.examCalendarMode] || "dayGridMonth";
    (examCalendarInstance.view.type !== desiredView &&
      examCalendarInstance.changeView(desiredView),
      examCalendarInstance.gotoDate(state.examSelectedDate),
      examCalendarInstance.removeAllEvents(),
      examCalendarInstance.addEventSource(
        state.filtered
          .map((record) => {
            const rawDate =
                record.end_date ||
                record.endDate ||
                record.start_date ||
                record.startDate,
              date =
                rawDate instanceof Date ? rawDate : new Date(rawDate || "");
            if (Number.isNaN(date.valueOf())) return null;
            const status = (function (record) {
              const value = String(record.status || "").toUpperCase();
              return "DRAFT" === value
                ? {
                    label: "Draft",
                    kind: "draft",
                  }
                : "COMPLETED" === value || "PUBLISHED" === value
                  ? {
                      label:
                        "PUBLISHED" === value
                          ? "Results published"
                          : "Completed",
                      kind: "submitted",
                    }
                  : {
                      label: value ? readable(value) : "Scheduled",
                      kind: "published",
                    };
            })(record);
            return {
              id: String(
                idOf(record) ?? `${record.title}-${date.toISOString()}`,
              ),
              title: record.title || "Untitled exam",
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
      const query = (search?.value || "").trim().toLocaleLowerCase(),
        classValue = $('[data-module-filter="standard_id"]')?.value || "",
        subjectValue = $('[data-module-filter="subject_id"]')?.value || "";
      state.filtered = state.records.filter(
        (record) =>
          (!classValue ||
            String(record.standard_id ?? record.standardId) === classValue) &&
          (!subjectValue ||
            String(record.subject_id ?? record.subjectId) === subjectValue) &&
          (!query ||
            [
              record.title,
              record.exam_code,
              record.examCode,
              record.exam_type,
              record.examType,
              record.standard_name,
              record.standardName,
              record.subject_name,
              record.subjectName,
              record.status,
            ]
              .join(" ")
              .toLocaleLowerCase()
              .includes(query)),
      );
      const calendarView = "calendar" === state.examView;
      if (
        ((examCalendar.hidden = !calendarView),
        (wrap.hidden = calendarView || !state.filtered.length),
        (pagination.hidden = calendarView || !state.filtered.length),
        (empty.hidden = state.filtered.length > 0 || calendarView),
        (emptyTitle.textContent = state.records.length
          ? "No matching exams"
          : "No exams scheduled"),
        (emptyCopy.textContent = state.records.length
          ? "Adjust the filters or search to see exams."
          : "Create an exam to add the first item to the calendar."),
        document
          .querySelectorAll("[data-module-calendar-view]")
          .forEach((button) => {
            const active = button.dataset.examView === state.examView;
            (button.classList.toggle("active", active),
              button.setAttribute("aria-pressed", String(active)));
          }),
        calendarView)
      )
        return ((dataView.hidden = !1), void renderExamCalendar());
    }
    const query = (search?.value || "").trim().toLocaleLowerCase();
    ((state.filtered = config?.serverPagination
      ? [...state.records]
      : state.records.filter((record) => {
          const matchesFilters = [
              ...(filtersRoot?.querySelectorAll("[data-module-filter]") || []),
            ].every((control) => {
              if (!control.value) return !0;
              const recordValue = findFieldValue(
                record,
                control.dataset.moduleFilter,
              );
              return String(recordValue ?? "") === String(control.value);
            }),
            matchesSearch =
              !query ||
              Object.entries(record).some(([key, value]) =>
                `${readable(key)} ${format(value)}`
                  .toLocaleLowerCase()
                  .includes(query),
              );
          return matchesFilters && matchesSearch;
        })),
      state.sortKey &&
        state.filtered.sort(
          (a, b) =>
            format(a[state.sortKey]).localeCompare(
              format(b[state.sortKey]),
              void 0,
              {
                numeric: !0,
              },
            ) * state.sortDirection,
        ));
    const resultCount = config?.serverPagination
        ? state.total
        : state.filtered.length,
      pageCount = Math.max(1, Math.ceil(resultCount / state.size));
    state.page = Math.min(state.page, pageCount);
    const start = (state.page - 1) * state.size,
      pageRows = config?.serverPagination
        ? state.filtered
        : state.filtered.slice(start, start + state.size);
    (head.replaceChildren(), body.replaceChildren());
    const keys = [...new Set(state.records.flatMap(Object.keys))].filter(
        (key) => !["extra_data", "schema_data"].includes(key),
      ),
      preferred = [
        "id",
        "name",
        "title",
        "code",
        "status",
        "start_date",
        "date",
        "created_at",
      ];
    keys.sort(
      (a, b) =>
        (preferred.indexOf(a) < 0 ? 100 : preferred.indexOf(a)) -
        (preferred.indexOf(b) < 0 ? 100 : preferred.indexOf(b)),
    );
    const desiredColumns = config?.columns,
      columns = desiredColumns
        ? desiredColumns.filter((key) =>
            state.records.some(
              (record) =>
                "" !== findFieldValue(record, key) &&
                null != findFieldValue(record, key),
            ),
          )
        : keys.slice(0, 7);
    for (const key of columns) {
      const th = document.createElement("th");
      if (
        ((th.textContent =
          {
            standard_id: "Class",
            subject_id: "Subject",
            Standard: "Class",
            Subject: "Subject",
          }[key] || readable(key)),
        !desiredColumns)
      ) {
        const sort = document.createElement("button");
        ((sort.type = "button"),
          (sort.className = "module-sort"),
          (sort.textContent = `${readable(key)}${state.sortKey === key ? (state.sortDirection > 0 ? " ↑" : " ↓") : ""}`),
          sort.addEventListener("click", () => {
            ((state.sortDirection =
              state.sortKey === key ? -state.sortDirection : 1),
              (state.sortKey = key),
              render());
          }),
          th.replaceChildren(sort));
      }
      head.append(th);
    }
    const actionHead = document.createElement("th");
    ((actionHead.textContent = "Actions"), head.append(actionHead));
    for (const record of pageRows) {
      const row = document.createElement("tr");
      for (const key of columns) {
        const cell = document.createElement("td");
        let value = findFieldValue(record, key);
        if ("Standard" === key && value && "object" == typeof value)
          value = [value.class_name ?? value.className, value.section]
            .filter(Boolean)
            .join(" - ");
        else if ("Subject" === key && value && "object" == typeof value)
          value = value.name ?? value.title ?? "";
        else if ("standard_id" === key) {
          const standard = record.Standard || record.standard;
          value =
            record.standard_name ||
            record.standardName ||
            (standard && "object" == typeof standard
              ? [
                  standard.class_name || standard.className || standard.name,
                  standard.section,
                ]
                  .filter(Boolean)
                  .join(" - ")
              : "") ||
            lookupLabels.standard_id.get(String(value)) ||
            (null == value ? "" : `Class ${value}`);
        } else if ("subject_id" === key) {
          const subject = record.Subject || record.subject;
          value =
            record.subject_name ||
            record.subjectName ||
            (subject &&
              "object" == typeof subject &&
              (subject.name || subject.title)) ||
            lookupLabels.subject_id.get(String(value)) ||
            (null == value ? "" : `Subject ${value}`);
        }
        if (["file_url", "link_url"].includes(key) && value) {
          const link = document.createElement("a");
          ((link.href = String(value)),
            (link.target = "_blank"),
            (link.rel = "noopener noreferrer"),
            (link.textContent =
              "link_url" === key
                ? "Open link"
                : findFieldValue(record, "file_name") || "Open file"),
            cell.append(link));
        } else cell.textContent = format(value);
        row.append(cell);
      }
      const actions = document.createElement("td");
      actions.className = "module-row-actions";
      const view = document.createElement("button");
      if (
        ((view.type = "button"),
        (view.className = "secondary-button"),
        (view.textContent = "Details"),
        view.addEventListener("click", () => showDetails(record)),
        actions.append(view),
        config && null != idOf(record))
      ) {
        if (!1 !== config.allowEdit) {
          const edit = document.createElement("button");
          ((edit.type = "button"),
            (edit.className = "secondary-button"),
            (edit.textContent = "Edit"),
            edit.addEventListener("click", () => openForm(record)),
            actions.append(edit));
        }
        for (const action of config.actions || []) {
          const button = document.createElement("button");
          ((button.type = "button"),
            (button.className = "secondary-button"),
            (button.textContent = action.label),
            button.addEventListener("click", () => runAction(action, record)),
            actions.append(button));
        }
        if (!1 !== config.allowDelete) {
          const remove = document.createElement("button");
          ((remove.type = "button"),
            (remove.className = "secondary-button danger"),
            (remove.textContent = "Delete"),
            remove.addEventListener("click", () => removeRecord(record)),
            actions.append(remove));
        }
      }
      (row.append(actions), body.append(row));
    }
    ((empty.hidden = resultCount > 0),
      resultCount ||
        ((emptyTitle.textContent = state.records.length
          ? "No matching records"
          : "No records yet"),
        (emptyCopy.textContent = state.records.length
          ? "Change the search text and try again."
          : "There are no records for the current account.")),
      (wrap.hidden = 0 === resultCount),
      (dataView.hidden = !1),
      (pagination.hidden = 0 === resultCount),
      ($("[data-module-page-summary]").textContent = resultCount
        ? `Showing ${start + 1}–${Math.min(start + (config?.serverPagination ? pageRows.length : state.size), resultCount)} of ${resultCount}`
        : "Showing 0 records"),
      ($("[data-module-page-label]").textContent =
        `Page ${state.page} of ${pageCount}`),
      ($("[data-module-previous]").disabled = state.page <= 1),
      ($("[data-module-next]").disabled = state.page >= pageCount));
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
      const pre = document.createElement("pre");
      ((pre.textContent = JSON.stringify(details, null, 2)),
        detailsBody.append(pre));
    }
    detailsDialog.showModal();
  }
  async function appendFormField(definition, record) {
    const label = document.createElement("label");
    label.className = "module-form-field";
    const caption = document.createElement("span");
    ((caption.textContent = definition.label), label.append(caption));
    const value = findFieldValue(record || {}, definition.name);
    let input;
    if ("textarea" === definition.type || "json" === definition.type)
      ((input = document.createElement("textarea")),
        (input.rows = "json" === definition.type ? 5 : 3),
        "json" === definition.type && value && "object" == typeof value
          ? (input.value = JSON.stringify(value, null, 2))
          : (input.value = null == value ? "" : String(value)));
    else if ("lookup" === definition.type) {
      ((input = document.createElement("select")),
        input.append(
          new Option(`Select ${definition.label.toLowerCase()}`, ""),
        ));
      try {
        const payload = await request(definition.lookupPath);
        findRows(payload.data ?? payload).forEach((row) => {
          const id = row.id ?? row.standard_id ?? row.subject_id;
          null != id &&
            input.add(
              new Option(
                definition.lookupLabel(row) || `${definition.label} ${id}`,
                String(id),
              ),
            );
        });
      } catch (error) {
        ((input.disabled = !0),
          (input.title = error.message || "Options are unavailable"));
      }
      input.value = null == value ? "" : String(value);
    } else if ("select" === definition.type) {
      input = document.createElement("select");
      const blank = document.createElement("option");
      ((blank.value = ""), (blank.textContent = "Select"), input.append(blank));
      for (const option of definition.options || []) {
        const item = document.createElement("option");
        ((item.value = option),
          (item.textContent = readable(option)),
          input.append(item));
      }
      input.value = null == value ? "" : String(value);
    } else
      ((input = document.createElement("input")),
        (input.type =
          "files" === definition.type ? "file" : definition.type || "text"),
        ("file" !== definition.type && "files" !== definition.type) ||
          (input.accept = definition.accept || ""),
        "files" === definition.type
          ? ((input.multiple = !0), (input.dataset.maxFiles = "10"))
          : "checkbox" === definition.type
            ? (input.checked = !0 === value || 1 === value || "true" === value)
            : "date" === definition.type && value
              ? (input.value = String(value).slice(0, 10))
              : (input.value = null == value ? "" : String(value)),
        definition.step && (input.step = definition.step));
    if (
      ((input.name = definition.name),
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
      ((state.editing = record),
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
        return void (await (async function (exam) {
          try {
            const [rosterResponse, resultsResponse] = await Promise.all([
                request(
                  `/exam-results/roster/${encodeURIComponent(idOf(exam))}`,
                ),
                request(
                  `/exam-results/by-exam/${encodeURIComponent(idOf(exam))}`,
                ),
              ]),
              roster = findRows(rosterResponse.data ?? rosterResponse),
              results = findRows(resultsResponse.data ?? resultsResponse),
              byStudent = new Map(
                results.map((result) => [
                  String(result.student_id ?? result.studentId),
                  result,
                ]),
              );
            (($("[data-module-details-title]", detailsDialog).textContent =
              `Marks · ${exam.title || `Exam ${idOf(exam)}`}`),
              detailsBody.replaceChildren());
            const maxMarks = Number(exam.max_marks ?? exam.maxMarks ?? 0),
              note = document.createElement("p");
            ((note.className = "module-results-note"),
              (note.textContent =
                maxMarks > 0
                  ? `Maximum marks: ${maxMarks}. Blank marks are left unchanged.`
                  : "Enter marks for students in this exam roster."),
              detailsBody.append(note));
            const tableWrap = document.createElement("div");
            tableWrap.className = "module-results-wrap";
            const table = document.createElement("table");
            table.className = "module-results-table";
            const head = document.createElement("thead");
            head.innerHTML =
              "<tr><th>Student</th><th>Marks</th><th>Absent</th><th>Comment</th></tr>";
            const body = document.createElement("tbody");
            for (const student of roster) {
              const studentId =
                student.id ?? student.student_id ?? student.studentId;
              if (null == studentId) continue;
              const saved = byStudent.get(String(studentId)) || {},
                name =
                  [
                    student.first_name ?? student.firstName,
                    student.last_name ?? student.lastName,
                  ]
                    .filter(Boolean)
                    .join(" ") ||
                  student.name ||
                  `Student ${studentId}`,
                row = document.createElement("tr");
              row.dataset.studentId = String(studentId);
              const studentCell = document.createElement("td");
              studentCell.textContent = name;
              const marksCell = document.createElement("td"),
                marks = document.createElement("input");
              ((marks.className = "form-control"),
                (marks.type = "number"),
                (marks.min = "0"),
                maxMarks > 0 && (marks.max = String(maxMarks)),
                (marks.step = "0.01"),
                (marks.value = saved.marks ?? ""),
                (marks.dataset.resultMarks = ""),
                marksCell.append(marks));
              const absentCell = document.createElement("td"),
                absent = document.createElement("input");
              ((absent.type = "checkbox"),
                (absent.checked = Boolean(saved.is_absent ?? saved.isAbsent)),
                (absent.dataset.resultAbsent = ""),
                absentCell.append(absent));
              const commentCell = document.createElement("td"),
                comment = document.createElement("input");
              ((comment.className = "form-control"),
                (comment.type = "text"),
                (comment.value = saved.comment ?? ""),
                (comment.dataset.resultComment = ""),
                commentCell.append(comment),
                row.append(studentCell, marksCell, absentCell, commentCell),
                body.append(row));
            }
            (table.append(head, body),
              tableWrap.append(table),
              detailsBody.append(tableWrap));
            const save = document.createElement("button");
            ((save.type = "button"),
              (save.className =
                "btn btn-primary primary-button module-results-save"),
              (save.textContent = "Save marks"),
              save.addEventListener("click", async () => {
                const entries = [];
                for (const row of body.querySelectorAll("tr")) {
                  const marksInput = row.querySelector("[data-result-marks]"),
                    absentInput = row.querySelector("[data-result-absent]"),
                    commentInput = row.querySelector("[data-result-comment]");
                  if (!absentInput.checked && !marksInput.value.trim())
                    continue;
                  const marksValue = absentInput.checked
                    ? 0
                    : marksInput.valueAsNumber;
                  if (
                    !Number.isFinite(marksValue) ||
                    marksValue < 0 ||
                    (maxMarks > 0 && marksValue > maxMarks)
                  )
                    return (
                      marksInput.setCustomValidity(
                        `Enter marks between 0 and ${maxMarks}.`,
                      ),
                      void marksInput.reportValidity()
                    );
                  (marksInput.setCustomValidity(""),
                    entries.push({
                      exam_id: Number(idOf(exam)),
                      student_id: Number(row.dataset.studentId),
                      marks: marksValue,
                      max_marks: maxMarks,
                      is_absent: absentInput.checked,
                      comment: commentInput.value.trim() || null,
                    }));
                }
                if (entries.length)
                  if (maxMarks) {
                    save.disabled = !0;
                    try {
                      (await request("/exam-results/bulk", {
                        method: "POST",
                        body: JSON.stringify({
                          results: entries,
                        }),
                      }),
                        detailsDialog.close(),
                        await load(),
                        showFeedback(
                          `Saved marks for ${entries.length} student${1 === entries.length ? "" : "s"}.`,
                        ));
                    } catch (error) {
                      showFeedback(
                        error.message || "Could not save exam marks.",
                        !0,
                      );
                    } finally {
                      save.disabled = !1;
                    }
                  } else
                    showFeedback(
                      "This exam does not have a valid maximum mark value.",
                      !0,
                    );
                else
                  showFeedback(
                    "Enter marks or mark a student absent before saving.",
                    !0,
                  );
              }),
              detailsBody.append(save),
              detailsDialog.showModal());
          } catch (error) {
            showFeedback(
              error.message || "Could not load the exam roster and results.",
              !0,
            );
          }
        })(record));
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
      ((state.examStandardId = event.target.value),
        (state.examSubjectId = ""),
        (state.page = 1),
        render());
    }),
    $("[data-module-subject-filter]")?.addEventListener("change", (event) => {
      ((state.examSubjectId = event.target.value), (state.page = 1), render());
    }),
    document
      .querySelectorAll("[data-module-calendar-view]")
      .forEach((button) => {
        button.addEventListener("click", () => {
          ((state.examView = button.dataset.examView), render());
        });
      }),
    document.querySelectorAll("[data-module-calendar-mode]").forEach((button) =>
      button.addEventListener("click", () => {
        ((state.examCalendarMode = button.dataset.examCalendarMode),
          examCalendarInstance
            ? examCalendarInstance.changeView(
                {
                  month: "dayGridMonth",
                  week: "timeGridWeek",
                  day: "timeGridDay",
                }[state.examCalendarMode],
              )
            : renderExamCalendar());
      }),
    ),
    $("[data-module-calendar-previous]")?.addEventListener("click", () =>
      examCalendarInstance?.prev(),
    ),
    $("[data-module-calendar-next]")?.addEventListener("click", () =>
      examCalendarInstance?.next(),
    ),
    $("[data-module-calendar-today]")?.addEventListener("click", () =>
      examCalendarInstance?.today(),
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
                  value = ["number", "lookup"].includes(definition.type)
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
    [formDialog, detailsDialog].forEach((dialog) =>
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
