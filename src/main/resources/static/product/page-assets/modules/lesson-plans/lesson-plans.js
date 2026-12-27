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
    formDialog = document.querySelector("[data-module-dialog]"),
    form = $("[data-module-form]", formDialog),
    formFields = $("[data-module-dialog-fields]", formDialog),
    formError = $("[data-module-dialog-error]", formDialog),
    detailsDialog = document.querySelector("[data-module-details-dialog]"),
    detailsBody = $("[data-module-details-body]", detailsDialog),
    coverageDialog = document.querySelector("[data-module-coverage-dialog]"),
    coverageForm = $("[data-module-coverage-form]", coverageDialog),
    coverageError = $("[data-module-coverage-error]", coverageDialog);
  let coverageTarget = null;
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
      resource: "/lesson-plans/list",
      createResource: "/lesson-plans/create",
      title: "Lesson plan",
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
        field("status", "Status", "select", {
          options: ["DRAFT", "PUBLISHED", "COMPLETED"],
        }),
        field("start_date", "From", "date"),
        field("end_date", "To", "date"),
      ],
      fields: [
        field("standard_id", "Class", "lookup", {
          lookupPath: "/standards/list",
          lookupLabel: (row) =>
            [row.class_name ?? row.className ?? row.name, row.section]
              .filter(Boolean)
              .join(" - "),
          required: !0,
        }),
        field("section_id", "Section ID", "number"),
        field("subject_id", "Subject", "lookup", {
          lookupPath: "/subjects/list",
          lookupLabel: (row) => row.name ?? row.title ?? `Subject ${row.id}`,
        }),
        field("teacher_id", "Teacher", "lookup", {
          lookupPath: "/teachers/list",
          lookupLabel: (row) =>
            [row.first_name ?? row.firstName, row.last_name ?? row.lastName]
              .filter(Boolean)
              .join(" ") ||
            row.name ||
            row.email ||
            `Teacher ${row.id}`,
        }),
        field("title", "Title", "text", {
          required: !0,
        }),
        field("description", "Description", "textarea"),
        field("learning_objectives", "Learning objectives", "textarea"),
        field("learning_outcomes", "Learning outcomes", "textarea"),
        field("planned_date", "Planned date", "date", {
          required: !0,
        }),
        field("start_time", "Start time", "time"),
        field("end_time", "End time", "time"),
        field("planned_duration_minutes", "Duration (minutes)", "number"),
        field("items", "Lesson items (JSON)", "json", {
          hint: "Enter a JSON array. Leave blank when no items are needed.",
        }),
      ],
      actions: [
        {
          label: "Publish",
          method: "POST",
          path: (row) => `/lesson-plans/${row.id}/publish`,
          confirm: "Publish this lesson plan?",
        },
        {
          label: "Mark complete",
          method: "POST",
          path: (row) => `/lesson-plans/${row.id}/complete`,
          confirm: "Mark this lesson plan complete?",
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
      lessonPlanView: "calendar",
    };
  config?.serverPagination && pageSizeInput && (pageSizeInput.value = "20");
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
  function render() {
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
    if (null != idOf(record))
      try {
        const detailPath = `/lesson-plans/${encodeURIComponent(idOf(record))}`,
          response = await request(detailPath);
        details = responseData(response);
      } catch (error) {
        return void showFeedback(
          error.message || "Could not load lesson plan details.",
          !0,
        );
      }
    (($("[data-module-details-title]", detailsDialog).textContent =
      `${config?.title || "Record"} ${idOf(details) ?? ""}`.trim()),
      detailsBody.replaceChildren(),
      (function (plan) {
        const summary = document.createElement("dl");
        summary.className = "module-detail-summary";
        for (const [label, value] of [
          ["Status", plan.status],
          ["Planned date", plan.planned_date ?? plan.plannedDate],
          ["Class", plan.class_name ?? plan.className],
          ["Subject", plan.subject_name ?? plan.subjectName],
          ["Teacher", plan.teacher_name ?? plan.teacherName],
          ["Description", plan.description],
        ]) {
          if (null == value || "" === value) continue;
          const term = document.createElement("dt");
          term.textContent = label;
          const description = document.createElement("dd");
          ((description.textContent = format(value)),
            summary.append(term, description));
        }
        detailsBody.append(summary);
        const items = plan.items ?? [];
        if (items.length) {
          const heading = document.createElement("h3");
          ((heading.className = "module-detail-heading"),
            (heading.textContent = "Lesson items"),
            detailsBody.append(heading));
          for (const item of items) {
            const card = document.createElement("article");
            card.className = "module-detail-item";
            const title = document.createElement("strong");
            title.textContent = item.title || "Lesson item";
            const status = document.createElement("span");
            if (
              ((status.className = "module-detail-status"),
              (status.textContent = readable(
                item.coverage_status ?? item.coverageStatus ?? "NOT_STARTED",
              )),
              card.append(title, status),
              item.description)
            ) {
              const copy = document.createElement("p");
              ((copy.textContent = item.description), card.append(copy));
            }
            if (null != idOf(item)) {
              const action = document.createElement("button");
              ((action.type = "button"),
                (action.className =
                  "btn btn-outline-secondary secondary-button"),
                (action.textContent = "Record coverage"),
                action.addEventListener("click", () =>
                  openCoverage(plan, item),
                ),
                card.append(action));
            }
            detailsBody.append(card);
          }
        }
        const attachments = plan.attachments ?? [];
        if (attachments.length) {
          const heading = document.createElement("h3");
          ((heading.className = "module-detail-heading"),
            (heading.textContent = "Attachments"),
            detailsBody.append(heading));
          for (const attachment of attachments) {
            const row = document.createElement("div");
            row.className = "module-detail-attachment";
            const name = document.createElement("span");
            if (
              ((name.textContent =
                attachment.file_name ??
                attachment.title ??
                attachment.url ??
                "Attachment"),
              row.append(name),
              null != attachment.id && attachment.file_key)
            ) {
              const download = document.createElement("button");
              ((download.type = "button"),
                (download.className =
                  "btn btn-outline-secondary secondary-button"),
                (download.textContent = "Download"),
                download.addEventListener("click", () =>
                  downloadAttachment(plan.id, attachment),
                ),
                row.append(download));
            } else if (attachment.url) {
              const open = document.createElement("a");
              ((open.className = "btn btn-outline-secondary secondary-button"),
                (open.href = attachment.url),
                (open.target = "_blank"),
                (open.rel = "noopener noreferrer"),
                (open.textContent = "Open"),
                row.append(open));
            }
            detailsBody.append(row);
          }
        }
      })(details),
      detailsDialog.showModal());
  }
  function openCoverage(plan, item) {
    ((coverageTarget = {
      planId: idOf(plan),
      itemId: idOf(item),
    }),
      ($("[data-module-coverage-title]", coverageDialog).textContent =
        `Coverage: ${item.title || "Lesson item"}`),
      (coverageForm.elements.namedItem("coverage_status").value =
        item.coverage_status ?? item.coverageStatus ?? "NOT_STARTED"),
      (coverageForm.elements.namedItem("covered_minutes").value =
        item.covered_minutes ?? item.coveredMinutes ?? ""),
      (coverageForm.elements.namedItem("coverage_notes").value =
        item.coverage_notes ?? item.coverageNotes ?? ""),
      (coverageError.hidden = !0),
      coverageDialog.showModal());
  }
  async function downloadAttachment(planId, attachment) {
    try {
      const response = await fetch(
        apiUrl(
          `${config.resource}/${planId}/attachments/${attachment.id}/file`,
        ),
        {
          credentials: "same-origin",
          headers: {
            Accept: "*/*",
          },
        },
      );
      if (!response.ok) {
        const payload = await response.json().catch(() => ({}));
        throw new Error(
          payload.message || `Download failed (${response.status}).`,
        );
      }
      const url = URL.createObjectURL(await response.blob()),
        link = document.createElement("a");
      ((link.href = url),
        (link.download = attachment.file_name || "lesson-plan-attachment"),
        document.body.append(link),
        link.click(),
        link.remove(),
        URL.revokeObjectURL(url));
    } catch (error) {
      showFeedback(error.message || "Could not download the attachment.", !0);
    }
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
  let lessonPlanFormTimetableId = null;
  async function openForm(record = null, prefill = {}) {
    if (config) {
      ((state.editing = record),
        (lessonPlanFormTimetableId =
          prefill.timetableId ??
          record?.timetable_id ??
          record?.timetableId ??
          null),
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
      (prefill.values &&
        Object.entries(prefill.values).forEach(([name, value]) => {
          const input = form.elements.namedItem(name);
          input && null != value && (input.value = value);
        }),
        formDialog.showModal());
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
        const path = action.path(record),
          payload = await request(path, {
            method: action.method,
          });
        action.details
          ? showDetails(payload.data ?? payload)
          : (await load(), showFeedback(`${action.label} completed.`));
      } catch (error) {
        showFeedback(error.message || `${action.label} failed.`, !0);
      }
  }
  let lessonPlanCalendarInstance = null,
    lessonPlanCalendarMode = "week",
    lessonPlanClassIds = [];
  const responseData = (result) => result?.data?.data ?? result?.data ?? result;
  function lessonPlanStatus(record) {
    const status = String(record.status || "DRAFT").toLowerCase();
    return ["published", "completed"].includes(status) ? status : "draft";
  }
  const lessonPlanCalendarView = (mode) =>
      ({
        day: "timeGridDay",
        week: "timeGridWeek",
        month: "dayGridMonth",
      })[mode] || "timeGridWeek",
    lessonPlanDateKey = (date) =>
      `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, "0")}-${String(date.getDate()).padStart(2, "0")}`;
  function surfaceModeButtons() {
    const current =
      {
        timeGridDay: "day",
        timeGridWeek: "week",
        dayGridMonth: "month",
      }[lessonPlanCalendarInstance?.view?.type] || lessonPlanCalendarMode;
    ((lessonPlanCalendarMode = current),
      document.querySelectorAll("[data-lesson-plan-mode]").forEach((button) => {
        const active = button.dataset.lessonPlanMode === current;
        (button.classList.toggle("active", active),
          button.setAttribute("aria-pressed", String(active)));
      }));
  }
  function lessonPlanEventContent(info) {
    const props = info.event.extendedProps || {},
      root = document.createElement("div");
    root.className =
      "lesson-plan-event-content" +
      ("dayGridMonth" === info.view.type ? " compact" : "");
    const time = document.createElement("span");
    ((time.className = "lesson-plan-event-time"),
      (time.textContent = info.timeText || ""));
    const title = document.createElement("strong");
    title.className = "lesson-plan-event-title";
    const meta = document.createElement("span");
    if (((meta.className = "lesson-plan-event-meta"), props.timetable))
      ((title.textContent = `${props.periodName ? `${props.periodName} · ` : ""}${props.subjectName || info.event.title}`),
        (meta.textContent = [
          props.standardName,
          props.teacherName || "Teacher not assigned",
        ]
          .filter(Boolean)
          .join(" · ")));
    else {
      const row = props.record || {};
      ((title.textContent = row.title || info.event.title),
        (meta.textContent = [
          row.standard_name || row.standardName,
          row.subject_name || row.subjectName,
          row.teacher_name || row.teacherName,
        ]
          .filter(Boolean)
          .join(" · ")));
    }
    return (
      time.textContent && root.append(time),
      root.append(title),
      meta.textContent &&
        "dayGridMonth" !== info.view.type &&
        root.append(meta),
      {
        domNodes: [root],
      }
    );
  }
  async function persistLessonPlanMove(info) {
    const row = info.event.extendedProps.record;
    try {
      const payload = (function (row, start, end) {
          const date = lessonPlanDateKey(start),
            time = (value) =>
              `${String(value.getHours()).padStart(2, "0")}:${String(value.getMinutes()).padStart(2, "0")}:00`,
            endValue = end || new Date(start.getTime() + 27e5);
          return {
            planned_date: date,
            start_time: time(start),
            end_time: time(endValue),
            planned_duration_minutes: Math.max(
              1,
              Math.round((endValue - start) / 6e4),
            ),
          };
        })(0, info.event.start, info.event.end),
        response = await request(
          `/lesson-plans/${encodeURIComponent(idOf(row))}`,
          {
            method: "PUT",
            body: JSON.stringify(payload),
          },
        ),
        saved = responseData(response);
      (Object.assign(row, saved || {}, payload),
        info.event.setExtendedProp("record", row),
        showFeedback("Lesson plan schedule updated."));
    } catch (error) {
      (info.revert(),
        showFeedback(
          error.message || "Could not update the lesson plan schedule.",
          !0,
        ));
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
      return (
        await (async function () {
          const result = await request("/lesson-plans/list?page=1&limit=100");
          ((state.records = findRows(responseData(result))),
            (state.total = Number(
              result.pagination?.total || state.records.length,
            )),
            (function () {
              const surface = $("[data-lesson-plan-view]");
              ((surface.hidden = !1),
                (dataView.hidden = !1),
                (addButton.hidden = !1),
                (addButton.textContent = "Create lesson plan"),
                wrap && (wrap.hidden = !0),
                pagination && (pagination.hidden = !0),
                search && (search.closest(".module-search").hidden = !0),
                filtersRoot && (filtersRoot.hidden = !0),
                pageSizeInput &&
                  (pageSizeInput.closest(".module-page-size").hidden = !0));
              const exportControl = $("[data-module-export]");
              exportControl && (exportControl.hidden = !0);
              const classSelect = $("[data-lesson-plan-class]"),
                subjectSelect = $("[data-lesson-plan-subject]"),
                teacherSelect = $("[data-lesson-plan-teacher]"),
                statusSelect = $("[data-lesson-plan-status]"),
                options = (selector, label, rows, getLabel) => {
                  const select = $(selector),
                    old = select.value;
                  (select.replaceChildren(
                    new Option(label, ""),
                    ...rows
                      .filter((x) => null != x.id)
                      .map((x) => new Option(getLabel(x), x.id)),
                  ),
                    [...select.options].some((o) => o.value === old) &&
                      (select.value = old));
                },
                applyFilters = () => {
                  state.filtered = state.records.filter(
                    (row) =>
                      !(
                        (classSelect.value &&
                          String(row.standard_id) !== classSelect.value) ||
                        (subjectSelect.value &&
                          String(row.subject_id) !== subjectSelect.value) ||
                        (teacherSelect.value &&
                          String(row.teacher_id) !== teacherSelect.value) ||
                        (statusSelect.value &&
                          String(row.status).toUpperCase() !==
                            statusSelect.value)
                      ),
                  );
                  const calendarNavigation = $(
                    "[data-lesson-plan-calendar-navigation]",
                  );
                  if ("list" === state.lessonPlanView) {
                    (calendarNavigation && (calendarNavigation.hidden = !0),
                      ($("[data-lesson-plan-calendar]").hidden = !0));
                    const list = $("[data-lesson-plan-list]");
                    if (
                      ((list.hidden = !1),
                      list.replaceChildren(),
                      !state.filtered.length)
                    )
                      return void (list.innerHTML =
                        '<div class="syllabus-plan-empty">No lesson plans match these filters.</div>');
                    const table = document.createElement("table");
                    ((table.className = "syllabus-plan-list"),
                      (table.innerHTML =
                        "<thead><tr><th>Date</th><th>Lesson</th><th>Class</th><th>Subject</th><th>Teacher</th><th>Status</th><th></th></tr></thead>"));
                    const tbody = document.createElement("tbody");
                    return (
                      state.filtered.forEach((row) => {
                        const tr = document.createElement("tr");
                        [
                          row.planned_date,
                          row.title,
                          row.standard_name,
                          row.subject_name,
                          row.teacher_name,
                          readable(row.status || "DRAFT"),
                        ].forEach((v) => {
                          const td = document.createElement("td");
                          ((td.textContent = format(v)), tr.append(td));
                        });
                        const action = document.createElement("td"),
                          view = document.createElement("button");
                        ((view.type = "button"),
                          (view.className = "secondary-button"),
                          (view.textContent = "Details"),
                          view.addEventListener("click", () =>
                            showDetails(row),
                          ),
                          action.append(view),
                          tr.append(action),
                          tbody.append(tr));
                      }),
                      table.append(tbody),
                      void list.append(table)
                    );
                  }
                  (calendarNavigation && (calendarNavigation.hidden = !1),
                    ($("[data-lesson-plan-list]").hidden = !0));
                  const calendarRoot = $("[data-lesson-plan-calendar]");
                  ((calendarRoot.hidden = !1),
                    window.FullCalendar?.Calendar
                      ? lessonPlanCalendarInstance
                        ? lessonPlanCalendarInstance.refetchEvents()
                        : ((lessonPlanCalendarInstance =
                            new FullCalendar.Calendar(calendarRoot, {
                              initialView: lessonPlanCalendarView(
                                lessonPlanCalendarMode,
                              ),
                              firstDay: 1,
                              height: "auto",
                              headerToolbar: !1,
                              nowIndicator: !0,
                              selectable: !0,
                              selectMirror: !0,
                              allDaySlot: !1,
                              dayMaxEvents: !1,
                              slotMinTime: "06:00:00",
                              slotMaxTime: "22:00:00",
                              slotDuration: "00:30:00",
                              snapDuration: "00:30:00",
                              slotLabelInterval: "01:00:00",
                              expandRows: !1,
                              fixedWeekCount: !0,
                              dayHeaderFormat: {
                                weekday: "short",
                                day: "numeric",
                              },
                              eventDisplay: "block",
                              eventTimeFormat: {
                                hour: "numeric",
                                minute: "2-digit",
                                hour12: !0,
                              },
                              slotLabelFormat: {
                                hour: "numeric",
                                minute: "2-digit",
                                hour12: !0,
                              },
                              stickyHeaderDates: !0,
                              eventContent: lessonPlanEventContent,
                              eventDidMount: (info) => {
                                const props = info.event.extendedProps || {},
                                  record = props.record || {},
                                  details = props.timetable
                                    ? [
                                        props.subjectName,
                                        props.standardName,
                                        props.periodName,
                                        props.teacherName ||
                                          "Teacher not assigned",
                                      ]
                                    : [
                                        record.title,
                                        record.standard_name ||
                                          record.standardName,
                                        record.subject_name ||
                                          record.subjectName,
                                        record.teacher_name ||
                                          record.teacherName,
                                        readable(record.status || "DRAFT"),
                                      ],
                                  time = info.event.start
                                    ? new Intl.DateTimeFormat(void 0, {
                                        hour: "numeric",
                                        minute: "2-digit",
                                        hour12: !0,
                                      }).format(info.event.start)
                                    : "";
                                ((info.el.title = [time, ...details]
                                  .filter(Boolean)
                                  .join(" · ")),
                                  info.el.setAttribute(
                                    "aria-label",
                                    info.el.title,
                                  ));
                              },
                              datesSet: (info) => {
                                (!(function (view) {
                                  const title = $(
                                    "[data-lesson-plan-calendar-title]",
                                  );
                                  if (!title || !lessonPlanCalendarInstance)
                                    return;
                                  const date =
                                      lessonPlanCalendarInstance.getDate(),
                                    month = new Intl.DateTimeFormat(void 0, {
                                      month: "long",
                                      year: "numeric",
                                    });
                                  if ("dayGridMonth" === view.type)
                                    title.textContent = month.format(date);
                                  else if ("timeGridDay" === view.type)
                                    title.textContent = new Intl.DateTimeFormat(
                                      void 0,
                                      {
                                        weekday: "long",
                                        day: "numeric",
                                        month: "long",
                                        year: "numeric",
                                      },
                                    ).format(date);
                                  else {
                                    const start = view.activeStart,
                                      end = new Date(
                                        view.activeEnd.getTime() - 864e5,
                                      ),
                                      dateLabel = new Intl.DateTimeFormat(
                                        void 0,
                                        {
                                          day: "numeric",
                                          month: "short",
                                        },
                                      );
                                    title.textContent =
                                      start.getMonth() === end.getMonth()
                                        ? `${dateLabel.format(start)} – ${dateLabel.format(end)} ${start.getFullYear()}`
                                        : `${dateLabel.format(start)} – ${dateLabel.format(end)} ${end.getFullYear()}`;
                                  }
                                  surfaceModeButtons();
                                })(info.view),
                                  surfaceModeButtons());
                              },
                              dateClick: (info) => {
                                if ("dayGridMonth" === info.view.type)
                                  return void lessonPlanCalendarInstance.changeView(
                                    "timeGridDay",
                                    info.date,
                                  );
                                const values = {
                                  planned_date: lessonPlanDateKey(info.date),
                                };
                                if (info.dateStr.includes("T")) {
                                  const start = new Date(info.date),
                                    end = new Date(start.getTime() + 27e5),
                                    formatTime = (value) =>
                                      `${String(value.getHours()).padStart(2, "0")}:${String(value.getMinutes()).padStart(2, "0")}`;
                                  ((values.start_time = formatTime(start)),
                                    (values.end_time = formatTime(end)),
                                    (values.planned_duration_minutes = "45"));
                                }
                                openForm(null, {
                                  values: values,
                                });
                              },
                              eventClick: (info) => {
                                if (!info.event.extendedProps.timetable)
                                  return void showDetails(
                                    info.event.extendedProps.record,
                                    !0,
                                  );
                                const slot = info.event.extendedProps;
                                openForm(null, {
                                  timetableId: slot.entryId,
                                  values: {
                                    standard_id: slot.standardId,
                                    subject_id: slot.subjectId,
                                    teacher_id: slot.teacherId,
                                    planned_date: slot.date,
                                    start_time: String(
                                      info.event.startStr,
                                    ).slice(11, 16),
                                    end_time: info.event.endStr
                                      ? String(info.event.endStr).slice(11, 16)
                                      : "",
                                    title: `${slot.subjectName} lesson`,
                                  },
                                });
                              },
                              select: (info) => {
                                if (!info.startStr.includes("T")) return;
                                if (
                                  lessonPlanDateKey(info.start) !==
                                  lessonPlanDateKey(
                                    new Date(info.end.getTime() - 1),
                                  )
                                )
                                  return (
                                    lessonPlanCalendarInstance.unselect(),
                                    void showFeedback(
                                      "Choose a lesson time within one day.",
                                      !0,
                                    )
                                  );
                                const duration = Math.max(
                                  30,
                                  Math.round((info.end - info.start) / 6e4),
                                );
                                openForm(null, {
                                  values: {
                                    planned_date: info.startStr.slice(0, 10),
                                    start_time: info.startStr.slice(11, 16),
                                    end_time: info.endStr?.slice(11, 16) || "",
                                    planned_duration_minutes: String(duration),
                                  },
                                });
                              },
                              eventDrop: (info) => {
                                info.event.extendedProps.timetable ||
                                  persistLessonPlanMove(info);
                              },
                              eventResize: (info) => {
                                info.event.extendedProps.timetable ||
                                  persistLessonPlanMove(info);
                              },
                              events: async (fetchInfo, success, failure) => {
                                const plans = (state.filtered || [])
                                  .map((row) => {
                                    const date =
                                      row.planned_date || row.plannedDate;
                                    if (!date) return null;
                                    const startTime =
                                        row.start_time ||
                                        row.startTime ||
                                        "09:00",
                                      endTime =
                                        row.end_time || row.endTime || "",
                                      dateKey = String(date).slice(0, 10),
                                      timetableLinked =
                                        null != row.timetable_id ||
                                        null != row.timetableId,
                                      editable =
                                        "draft" === lessonPlanStatus(row) &&
                                        !timetableLinked;
                                    return {
                                      id: `plan-${idOf(row)}`,
                                      title: row.title || "Lesson plan",
                                      start: `${dateKey}T${String(startTime).slice(0, 5)}:00`,
                                      end: endTime
                                        ? `${dateKey}T${String(endTime).slice(0, 5)}:00`
                                        : void 0,
                                      classNames: [
                                        `lesson-plan-${lessonPlanStatus(row)}`,
                                      ],
                                      editable: editable,
                                      startEditable: editable,
                                      durationEditable: editable,
                                      extendedProps: {
                                        record: row,
                                        timetable: !1,
                                        timetableLinked: timetableLinked,
                                      },
                                    };
                                  })
                                  .filter(Boolean);
                                if (!lessonPlanClassIds.length)
                                  return void success(plans);
                                const query = new URLSearchParams({
                                    from: fetchInfo.startStr.slice(0, 10),
                                    to: fetchInfo.endStr.slice(0, 10),
                                    include_cancelled: "false",
                                  }),
                                  academicYearId = document.querySelector(
                                    "[data-academic-year-id]",
                                  )?.value;
                                academicYearId &&
                                  query.set("academic_year_id", academicYearId);
                                try {
                                  const selectedIds = classSelect.value
                                      ? [classSelect.value]
                                      : lessonPlanClassIds,
                                    result = await request(
                                      `/timetables/standard/${selectedIds.join(",")}?${query}`,
                                    ),
                                    visibleTimetableEvents = (function (
                                      entries,
                                      rangeStart,
                                      rangeEnd,
                                      records,
                                    ) {
                                      const dayNumbers = {
                                          SUNDAY: 0,
                                          MONDAY: 1,
                                          TUESDAY: 2,
                                          WEDNESDAY: 3,
                                          THURSDAY: 4,
                                          FRIDAY: 5,
                                          SATURDAY: 6,
                                        },
                                        events = [];
                                      for (const entry of entries || []) {
                                        if (
                                          !1 === entry.is_active ||
                                          !0 === entry.is_cancelled
                                        )
                                          continue;
                                        const explicitDate =
                                            entry.specific_date ||
                                            entry.specificDate ||
                                            entry.override_date ||
                                            entry.overrideDate,
                                          dates = [];
                                        if (explicitDate) {
                                          const parsed = new Date(
                                            `${String(explicitDate).slice(0, 10)}T00:00:00`,
                                          );
                                          parsed >= rangeStart &&
                                            parsed < rangeEnd &&
                                            !entry.is_cancelled &&
                                            dates.push(parsed);
                                        } else {
                                          const day =
                                            dayNumbers[
                                              String(
                                                entry.day_of_week ||
                                                  entry.dayOfWeek ||
                                                  "",
                                              ).toUpperCase()
                                            ];
                                          if (null == day) continue;
                                          const cursor = new Date(
                                            rangeStart.getFullYear(),
                                            rangeStart.getMonth(),
                                            rangeStart.getDate(),
                                          );
                                          for (; cursor < rangeEnd;)
                                            (cursor >= rangeStart &&
                                              cursor.getDay() === day &&
                                              dates.push(new Date(cursor)),
                                              cursor.setDate(
                                                cursor.getDate() + 1,
                                              ));
                                        }
                                        for (const date of dates) {
                                          const dateKey =
                                              lessonPlanDateKey(date),
                                            standardId =
                                              entry.standard_id ??
                                              entry.standardId ??
                                              entry.Standard?.id ??
                                              entry.standard?.id,
                                            subjectId =
                                              entry.subject_id ??
                                              entry.subjectId ??
                                              entry.Subject?.id ??
                                              entry.subject?.id;
                                          if (
                                            records.find((plan) => {
                                              if (
                                                String(
                                                  plan.planned_date ||
                                                    plan.plannedDate ||
                                                    "",
                                                ).slice(0, 10) !== dateKey ||
                                                String(
                                                  plan.standard_id ??
                                                    plan.standardId,
                                                ) !== String(standardId)
                                              )
                                                return !1;
                                              if (
                                                null != plan.timetable_id ||
                                                null != plan.timetableId
                                              )
                                                return (
                                                  String(
                                                    plan.timetable_id ??
                                                      plan.timetableId,
                                                  ) === String(entry.id)
                                                );
                                              const planSubject =
                                                  plan.subject_id ??
                                                  plan.subjectId,
                                                planStart = String(
                                                  plan.start_time ||
                                                    plan.startTime ||
                                                    "",
                                                ).slice(0, 5);
                                              return (
                                                String(planSubject) ===
                                                  String(subjectId) &&
                                                (!planStart ||
                                                  planStart ===
                                                    String(
                                                      entry.start_time || "",
                                                    ).slice(0, 5))
                                              );
                                            })
                                          )
                                            continue;
                                          const startTime = String(
                                              entry.start_time ||
                                                entry.startTime ||
                                                "09:00",
                                            ).slice(0, 5),
                                            endTime = String(
                                              entry.end_time ||
                                                entry.endTime ||
                                                "",
                                            ).slice(0, 5),
                                            standard =
                                              entry.Standard ||
                                              entry.standard ||
                                              {},
                                            subject =
                                              entry.Subject ||
                                              entry.subject ||
                                              {},
                                            teacher =
                                              entry.User || entry.user || {},
                                            standardName =
                                              [
                                                standard.class_name ||
                                                  standard.className ||
                                                  standard.name,
                                                standard.section,
                                              ]
                                                .filter(Boolean)
                                                .join(" - ") || "Class",
                                            subjectName =
                                              subject.name ||
                                              subject.subject_name ||
                                              `Subject ${subjectId || ""}`.trim(),
                                            teacherName = [
                                              teacher.first_name ||
                                                teacher.firstName,
                                              teacher.last_name ||
                                                teacher.lastName,
                                            ]
                                              .filter(Boolean)
                                              .join(" ");
                                          events.push({
                                            id: `timetable-${entry.id}-${dateKey}`,
                                            title: subjectName,
                                            start: `${dateKey}T${startTime}:00`,
                                            end: endTime
                                              ? `${dateKey}T${endTime}:00`
                                              : void 0,
                                            classNames: [
                                              "lesson-plan-timetable-slot",
                                            ],
                                            editable: !1,
                                            startEditable: !1,
                                            durationEditable: !1,
                                            extendedProps: {
                                              timetable: !0,
                                              entryId: entry.id,
                                              date: dateKey,
                                              standardId: standardId,
                                              subjectId: subjectId,
                                              teacherId:
                                                entry.user_id ??
                                                entry.userId ??
                                                teacher.id,
                                              standardName: standardName,
                                              subjectName: subjectName,
                                              teacherName: teacherName,
                                              periodName:
                                                entry.period_name ||
                                                entry.periodName ||
                                                "",
                                            },
                                          });
                                        }
                                      }
                                      return events;
                                    })(
                                      findRows(responseData(result)),
                                      fetchInfo.start,
                                      fetchInfo.end,
                                      state.filtered || [],
                                    ).filter((event) => {
                                      const props = event.extendedProps || {};
                                      return !(
                                        (subjectSelect.value &&
                                          String(props.subjectId) !==
                                            subjectSelect.value) ||
                                        (teacherSelect.value &&
                                          String(props.teacherId) !==
                                            teacherSelect.value)
                                      );
                                    });
                                  success([
                                    ...plans,
                                    ...visibleTimetableEvents,
                                  ]);
                                } catch (error) {
                                  (success(plans),
                                    showFeedback(
                                      `Could not load timetable slots: ${error.message}`,
                                      !0,
                                    ));
                                }
                              },
                            })),
                          lessonPlanCalendarInstance.render())
                      : (calendarRoot.innerHTML =
                          '<div class="syllabus-plan-empty">The calendar could not load. Use the list view or refresh this page.</div>'));
                };
              (Promise.allSettled([
                request("/standards/list"),
                request("/subjects/list"),
                request("/teachers/list"),
              ]).then(([classes, subjects, teachers]) => {
                if ("fulfilled" === classes.status) {
                  const classRows = findRows(responseData(classes.value));
                  ((lessonPlanClassIds = classRows
                    .filter((x) => null != x.id)
                    .map((x) => String(x.id))),
                    options(
                      "[data-lesson-plan-class]",
                      "All classes",
                      classRows,
                      classLabel,
                    ));
                }
                ("fulfilled" === subjects.status &&
                  options(
                    "[data-lesson-plan-subject]",
                    "All subjects",
                    findRows(responseData(subjects.value)),
                    subjectLabel,
                  ),
                  "fulfilled" === teachers.status &&
                    options(
                      "[data-lesson-plan-teacher]",
                      "All teachers",
                      findRows(responseData(teachers.value)),
                      (x) =>
                        [x.first_name || x.firstName, x.last_name || x.lastName]
                          .filter(Boolean)
                          .join(" ") ||
                        x.name ||
                        x.email ||
                        `Teacher ${x.id}`,
                    ),
                  [
                    classSelect,
                    subjectSelect,
                    teacherSelect,
                    statusSelect,
                  ].forEach((control) => (control.onchange = applyFilters)),
                  applyFilters());
              }),
                surface.querySelectorAll("[data-module-calendar-view]").forEach(
                  (button) =>
                    (button.onclick = () => {
                      ((state.lessonPlanView =
                        button.dataset.moduleCalendarView),
                        surface
                          .querySelectorAll("[data-module-calendar-view]")
                          .forEach((b) => {
                            const active = b === button;
                            (b.classList.toggle("active", active),
                              b.setAttribute("aria-pressed", String(active)));
                          }),
                        applyFilters());
                    }),
                ),
                ($("[data-lesson-plan-today]").onclick = () =>
                  lessonPlanCalendarInstance?.today()),
                ($("[data-lesson-plan-previous]").onclick = () =>
                  lessonPlanCalendarInstance?.prev()),
                ($("[data-lesson-plan-next]").onclick = () =>
                  lessonPlanCalendarInstance?.next()),
                surface
                  .querySelectorAll("[data-lesson-plan-mode]")
                  .forEach((button) => {
                    button.onclick = () => {
                      ((lessonPlanCalendarMode = button.dataset.lessonPlanMode),
                        "calendar" !== state.lessonPlanView &&
                          ((state.lessonPlanView = "calendar"),
                          surface
                            .querySelectorAll("[data-module-calendar-view]")
                            .forEach((item) => {
                              const active =
                                "calendar" === item.dataset.moduleCalendarView;
                              (item.classList.toggle("active", active),
                                item.setAttribute(
                                  "aria-pressed",
                                  String(active),
                                ));
                            })),
                        applyFilters(),
                        lessonPlanCalendarInstance &&
                          lessonPlanCalendarInstance.changeView(
                            lessonPlanCalendarView(lessonPlanCalendarMode),
                          ));
                    };
                  }));
            })());
        })(),
        void (loading.hidden = !0)
      );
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
  let searchTimer;
  (search?.addEventListener("input", () => {
    ((state.page = 1),
      config?.serverPagination
        ? (clearTimeout(searchTimer), (searchTimer = setTimeout(load, 250)))
        : render());
  }),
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
              return (
                null != lessonPlanFormTimetableId &&
                  (data.timetable_id = Number(lessonPlanFormTimetableId)),
                data
              );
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
    coverageForm?.addEventListener("submit", async function (event) {
      if (
        (event.preventDefault(),
        !coverageTarget || !coverageForm.reportValidity())
      )
        return;
      const button = $("[data-module-coverage-save]", coverageDialog);
      ((button.disabled = !0), (coverageError.hidden = !0));
      const minutesText = coverageForm.elements
          .namedItem("covered_minutes")
          .value.trim(),
        body = {
          coverage_status:
            coverageForm.elements.namedItem("coverage_status").value,
          covered_minutes: minutesText ? Number(minutesText) : null,
          coverage_notes:
            coverageForm.elements.namedItem("coverage_notes").value.trim() ||
            null,
          covered_at: new Date().toISOString(),
        };
      try {
        (await request(
          `${config.resource}/${coverageTarget.planId}/items/${coverageTarget.itemId}/coverage`,
          {
            method: "POST",
            body: JSON.stringify(body),
          },
        ),
          coverageDialog.close(),
          detailsDialog.close(),
          await load(),
          showFeedback("Lesson coverage saved."));
      } catch (error) {
        ((coverageError.textContent =
          error.message || "Could not save lesson coverage."),
          (coverageError.hidden = !1));
      } finally {
        button.disabled = !1;
      }
    }),
    [formDialog, detailsDialog, coverageDialog].forEach((dialog) =>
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
