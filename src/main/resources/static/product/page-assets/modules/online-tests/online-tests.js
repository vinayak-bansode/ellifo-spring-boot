(() => {
  const root = document.querySelector("[data-api-path]");
  if (!root) return;
  const $ = (selector, scope = root) => scope.querySelector(selector),
    loading = $("[data-module-loading]"),
    empty = $("[data-module-empty]"),
    emptyTitle = $("[data-module-empty-title]"),
    emptyCopy = $("[data-module-empty-copy]"),
    dataView = $("[data-module-data-view]"),
    onlineSummary = $("[data-online-test-summary]"),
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
      resource: "/online-tests/list",
      createResource: "/online-tests/create",
      title: "Online test",
      fields: [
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
        field("instructions", "Instructions", "textarea"),
        field("duration_minutes", "Duration (minutes)", "number"),
        field("questions", "Questions", "question-builder", {
          required: !0,
        }),
      ],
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
          options: ["DRAFT", "ACTIVE", "CLOSED"],
        }),
      ],
      actions: [
        {
          label: "Copy share link",
          copyShareLink: !0,
        },
        {
          label: "View results",
          method: "GET",
          path: (row) => `/online-tests/${row.id}/results`,
          details: !0,
        },
        {
          label: "Change test status",
          statusCycle: !0,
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

  let searchTimer;
  function render() {
    if (onlineSummary) {
      const count = (status) =>
        state.records.filter(
          (record) => String(record.status || "").toUpperCase() === status,
        ).length;
      ((onlineSummary.hidden = !1),
        onlineSummary.replaceChildren(),
        [
          ["All tests", state.records.length],
          ["Active", count("ACTIVE")],
          ["Drafts", count("DRAFT")],
          ["Closed", count("CLOSED")],
        ].forEach(([label, value]) => {
          const card = document.createElement("div");
          card.className = "online-test-stat";
          const number = document.createElement("strong");
          number.textContent = String(value);
          const caption = document.createElement("span");
          ((caption.textContent = label),
            card.append(number, caption),
            onlineSummary.append(card));
        }));
    } else onlineSummary && (onlineSummary.hidden = !0);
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
    const label = document.createElement("div");
    label.className = "module-form-field";
    const caption = document.createElement("span");
    ((caption.textContent = definition.label), label.append(caption));
    const value = findFieldValue(record || {}, definition.name);
    let input;
    {
      ((input = document.createElement("div")),
        (input.className = "online-question-builder"),
        (input.dataset.questionBuilder = ""));
      const addQuestion = document.createElement("button");
      ((addQuestion.type = "button"),
        (addQuestion.className = "btn btn-outline-secondary secondary-button"),
        (addQuestion.textContent = "Add question"),
        addQuestion.addEventListener("click", () => addQuestionCard(input)),
        input.append(addQuestion),
        (Array.isArray(value) ? value : []).forEach((question) =>
          addQuestionCard(input, question),
        ));
    }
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
  function addQuestionCard(container, question = {}) {
    const card = document.createElement("section");
    card.className = "online-question-card";
    const heading = document.createElement("strong");
    heading.textContent = `Question ${container.querySelectorAll(".online-question-card").length + 1}`;
    const remove = document.createElement("button");
    ((remove.type = "button"),
      (remove.className = "homework-icon-action danger"),
      (remove.textContent = "×"),
      (remove.title = "Remove question"),
      remove.addEventListener("click", () => {
        (card.remove(),
          container
            .querySelectorAll(".online-question-card > strong")
            .forEach((item, index) => {
              item.textContent = `Question ${index + 1}`;
            }));
      }));
    const top = document.createElement("div");
    ((top.className = "online-question-card-head"),
      top.append(heading, remove));
    const text = document.createElement("textarea");
    ((text.dataset.questionText = ""),
      (text.placeholder = "Write the question"),
      (text.required = !0),
      (text.value = question.question_text || question.questionText || ""));
    const marks = document.createElement("input");
    ((marks.type = "number"),
      (marks.min = "1"),
      (marks.step = "1"),
      (marks.dataset.questionMarks = ""),
      (marks.placeholder = "Marks"),
      (marks.value = question.marks ?? 1));
    const explanation = document.createElement("input");
    ((explanation.type = "text"),
      (explanation.dataset.questionExplanation = ""),
      (explanation.placeholder = "Explanation (optional)"),
      (explanation.value = question.explanation || ""));
    const options = document.createElement("div");
    options.className = "online-question-options";
    const addOption = document.createElement("button");
    ((addOption.type = "button"),
      (addOption.className = "btn btn-outline-secondary secondary-button"),
      (addOption.textContent = "Add option"));
    const addOptionRow = (option = {}) => {
      const row = document.createElement("div");
      row.className = "online-question-option";
      const optionText = document.createElement("input");
      ((optionText.type = "text"),
        (optionText.placeholder = "Option text"),
        (optionText.dataset.optionText = ""),
        (optionText.required = !0),
        (optionText.value = option.option_text || option.optionText || ""));
      const correct = document.createElement("input");
      ((correct.type = "checkbox"),
        (correct.dataset.optionCorrect = ""),
        (correct.checked =
          !0 === option.is_correct || !0 === option.isCorrect));
      const caption = document.createElement("span");
      caption.textContent = "Correct";
      const deleteOption = document.createElement("button");
      ((deleteOption.type = "button"),
        (deleteOption.textContent = "Remove"),
        (deleteOption.className = "online-option-remove"),
        deleteOption.addEventListener("click", () => row.remove()),
        row.append(optionText, correct, caption, deleteOption),
        options.insertBefore(row, addOption));
    };
    ((Array.isArray(question.options) ? question.options : []).forEach(
      addOptionRow,
    ),
      question.options?.length || (addOptionRow(), addOptionRow()),
      addOption.addEventListener("click", () => addOptionRow()),
      card.append(top, text, marks, explanation, options, addOption),
      container.insertBefore(card, container.firstChild));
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
        {
          const current = String(record.status || "DRAFT").toUpperCase(),
            next =
              "ACTIVE" === current
                ? "CLOSED"
                : "CLOSED" === current
                  ? "DRAFT"
                  : "ACTIVE";
          return (
            await request(
              `/online-tests/${encodeURIComponent(idOf(record))}/status`,
              {
                method: "PATCH",
                body: JSON.stringify({
                  status: next,
                }),
              },
            ),
            await load(),
            void showFeedback(
              `Online test status changed to ${readable(next)}.`,
            )
          );
        }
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
                : config.fields)
                if (
                  !config.fixed ||
                  !Object.hasOwn(config.fixed, definition.name)
                ) {
                  form.elements.namedItem(definition.name);
                  {
                    const editor = formFields.querySelector(
                        "[data-question-builder]",
                      ),
                      cards = [
                        ...(editor?.querySelectorAll(".online-question-card") ||
                          []),
                      ];
                    if (!cards.length)
                      throw new Error(
                        "Add at least one question to the online test.",
                      );
                    data.questions = cards.map((card, index) => {
                      const options = [
                        ...card.querySelectorAll(".online-question-option"),
                      ]
                        .map((row) => ({
                          option_text: row
                            .querySelector("[data-option-text]")
                            .value.trim(),
                          is_correct: row.querySelector("[data-option-correct]")
                            .checked,
                        }))
                        .filter((option) => option.option_text);
                      if (options.length < 2)
                        throw new Error(
                          `Question ${index + 1} needs at least two options.`,
                        );
                      if (!options.some((option) => option.is_correct))
                        throw new Error(
                          `Choose a correct option for question ${index + 1}.`,
                        );
                      return {
                        question_text: card
                          .querySelector("[data-question-text]")
                          .value.trim(),
                        marks: Number(
                          card.querySelector("[data-question-marks]").value ||
                            1,
                        ),
                        explanation:
                          card
                            .querySelector("[data-question-explanation]")
                            .value.trim() || null,
                        options: options,
                      };
                    });
                    continue;
                  }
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
