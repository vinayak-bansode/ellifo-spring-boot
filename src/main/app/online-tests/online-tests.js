(() => {
  const page = document.querySelector('[data-page-path="/online-tests"]');
  if (!page) return;

  const $ = (selector, scope = page) => scope.querySelector(selector);
  const resultsDialog = document.querySelector("[data-test-results-dialog]");
  if (!resultsDialog) return;

  const head = $("[data-module-head]");
  const body = $("[data-module-body]");
  const loading = $("[data-module-loading]");
  const empty = $("[data-module-empty]");
  const wrap = $("[data-module-table-wrap]");
  const feedback = $("[data-module-feedback]");
  const dataView = $("[data-module-data-view]");
  const search = $("[data-module-search]");
  const pageSize = $("[data-module-page-size]");
  const pagination = $("[data-module-pagination]");
  const pageSummary = $("[data-module-page-summary]");
  const pageLabel = $("[data-module-page-label]");
  const previous = $("[data-module-previous]");
  const next = $("[data-module-next]");
  const classFilter = $("[data-test-class-filter]");
  const subjectFilter = $("[data-test-subject-filter]");
  const statusFilter = $("[data-test-status-filter]");
  const resultsRows = resultsDialog.querySelector("[data-test-results-rows]");
  let tests = [];
  let standards = [];
  let subjects = [];
  let currentPage = 1;

  async function request(url, options = {}) {
    const response = await fetch(url, {
      credentials: "same-origin",
      headers: {
        Accept: "application/json",
        ...(options.body ? { "Content-Type": "application/json" } : {}),
      },
      ...options,
    });
    const result = await response.json().catch(() => null);
    if (!response.ok || result?.success === false)
      throw new Error(
        result?.message || `Request failed (${response.status}).`,
      );
    return result?.data ?? result;
  }

  function notify(message, isError = false) {
    if (typeof window.showToast === "function")
      window.showToast(message, isError ? "error" : "success");
    else {
      feedback.textContent = message;
      feedback.classList.toggle("error", isError);
      feedback.hidden = false;
      window.setTimeout(() => { feedback.hidden = true; }, 3200);
    }
  }

  function classText(item) {
    const id = item.standard_id;
    const row = standards.find((entry) => String(entry.id) === String(id));
    return row
      ? [row.class_name || `Class ${row.id}`, row.section, row.stream]
          .filter(Boolean)
          .join(" - ")
      : String(id ?? "—");
  }

  function refillSubjects(select, standardId, allLabel, selected = "") {
    const choices = subjects.filter(
      (subject) => String(subject.standard_id) === String(standardId),
    );
    select.replaceChildren(
      new Option(standardId ? "Select subject" : allLabel, ""),
    );
    choices.forEach((subject) =>
      select.add(new Option(subject.name, String(subject.id))),
    );
    select.disabled = !standardId;
    if (
      selected &&
      choices.some((subject) => String(subject.id) === String(selected))
    )
      select.value = String(selected);
  }

  async function loadOptions() {
    const [standardData, subjectData] = await Promise.all([
      request("/api/standards/list"),
      request("/api/subjects/list"),
    ]);
    standards = Array.isArray(standardData) ? standardData : [];
    subjects = Array.isArray(subjectData) ? subjectData : [];
    for (const select of [classFilter]) {
      const label = select === classFilter ? "All classes" : "Select class";
      select.replaceChildren(new Option(label, ""));
      standards.forEach((item) =>
        select.add(
          new Option(
            [item.class_name || `Class ${item.id}`, item.section, item.stream]
              .filter(Boolean)
              .join(" - "),
            String(item.id),
          ),
        ),
      );
    }
    refillSubjects(subjectFilter, "", "All subjects");
  }

  function openForm(test = null) {
    window.location.assign(test?.id ? `/online-tests/form?id=${encodeURIComponent(test.id)}` : '/online-tests/form');
  }

  function visibleTests() {
    const query = search.value.trim().toLowerCase();
    return tests.filter(
      (test) =>
        (!query ||
          [
            test.title,
            test.instructions,
            test.status,
            test.Subject?.name,
            classText(test),
          ].some((value) =>
            String(value ?? "")
              .toLowerCase()
              .includes(query),
          )) &&
        (!statusFilter.value ||
          statusFilter.value === "all" ||
          test.status === statusFilter.value) &&
        (!classFilter.value ||
          String(test.standard_id) === classFilter.value) &&
        (!subjectFilter.value ||
          String(test.subject_id) === subjectFilter.value),
    );
  }

  function actionButton(text, handler, extra = "") {
    const button = document.createElement("button");
    button.type = "button";
    button.className = `assessment-action ${extra}`.trim();
    button.textContent = text;
    const permissions = { Share: 'EDIT_ONLINE_TEST', Results: 'VIEW_ONLINE_TEST', Edit: 'EDIT_ONLINE_TEST', 'Change status': 'EDIT_ONLINE_TEST', Delete: 'DELETE_ONLINE_TEST' };
    if (permissions[text]) window.EllifoPermissions.guard(button, permissions[text]);
    button.addEventListener("click", handler);
    return button;
  }

  function actionMenu(items) {
    const menu = document.createElement("details");
    menu.className = "assessment-menu";
    const trigger = document.createElement("summary");
    trigger.textContent = "⋮";
    trigger.setAttribute("aria-label", "More actions");
    trigger.setAttribute("aria-haspopup", "menu");
    trigger.setAttribute("aria-expanded", "false");
    const panel = document.createElement("div");
    panel.className = "assessment-menu-panel";
    items.forEach(([label, handler, extra]) => {
      panel.append(actionButton(label, () => { menu.open = false; trigger.setAttribute("aria-expanded", "false"); handler(); }, extra || ""));
    });
    menu.append(trigger, panel);
    trigger.addEventListener("click", (event) => {
      event.preventDefault();
      const opening = !menu.open;
      document.querySelectorAll(".assessment-menu[open]").forEach((other) => { other.open = false; other.querySelector("summary")?.setAttribute("aria-expanded", "false"); });
      menu.open = opening;
      trigger.setAttribute("aria-expanded", String(opening));
      if (!opening) return;
      const rect = trigger.getBoundingClientRect();
      panel.style.position = "fixed"; panel.style.visibility = "hidden";
      const width = panel.offsetWidth; const height = panel.offsetHeight;
      const left = Math.max(8, Math.min(window.innerWidth - width - 8, rect.right - width));
      const top = rect.bottom + height + 8 <= window.innerHeight ? rect.bottom + 5 : Math.max(8, rect.top - height - 5);
      panel.style.left = `${left}px`; panel.style.right = "auto"; panel.style.top = `${top}px`; panel.style.visibility = "";
    });
    if (!document.documentElement.dataset.assessmentMenuDismissBound) {
      document.documentElement.dataset.assessmentMenuDismissBound = "true";
      const closeMenus = () => document.querySelectorAll(".assessment-menu[open]").forEach((openMenu) => { openMenu.open = false; openMenu.querySelector("summary")?.setAttribute("aria-expanded", "false"); });
      document.addEventListener("pointerdown", (event) => { if (!event.target.closest(".assessment-menu")) closeMenus(); });
      document.addEventListener("keydown", (event) => { if (event.key === "Escape") closeMenus(); });
      window.addEventListener("scroll", closeMenus, true);
    }
    return menu;
  }

  function renderTests() {
    const rows = visibleTests();
    const perPage = Number(pageSize.value) || 10;
    const count = Math.max(1, Math.ceil(rows.length / perPage));
    currentPage = Math.min(currentPage, count);
    const start = (currentPage - 1) * perPage;
    const shown = rows.slice(start, start + perPage);
    head.innerHTML =
      "<tr><th>Title</th><th>Standard</th><th>Subject</th><th>Duration</th><th>Marks</th><th>Status</th><th>Responses</th><th>Actions</th></tr>";
    body.replaceChildren();
    shown.forEach((test) => {
      const tr = document.createElement("tr");
      const title = document.createElement("td");
      title.className = "online-test-title-cell";
      const strong = document.createElement("strong");
      strong.textContent = test.title || "Untitled test";
      const note = document.createElement("small");
      const initials = document.createElement("span");
      initials.className = "online-test-initials";
      initials.textContent = String(test.title || "T").trim().split(/\s+/).slice(0, 2).map((part) => part[0]).join("").toUpperCase();
      note.textContent = `${test.question_count ?? test.OnlineTestQuestions?.length ?? 0} question${Number(test.question_count ?? test.OnlineTestQuestions?.length ?? 0) === 1 ? "" : "s"}`;
      title.prepend(initials);
      const titleCopy = document.createElement("span"); titleCopy.className = "online-test-title-copy"; titleCopy.append(strong, note);
      title.append(titleCopy);
      tr.append(title);
      [
        classText(test),
        test.Subject?.name ||
          subjects.find((entry) => String(entry.id) === String(test.subject_id))
            ?.name ||
          test.subject_id ||
          "—",
        test.duration_minutes ? `${test.duration_minutes} min` : "—",
        test.total_marks ?? test.totalMarks ?? ((test.OnlineTestQuestions || []).reduce((sum, question) => sum + Number(question.marks || 0), 0) || "—"),
      ].forEach((value) => {
        const td = document.createElement("td");
        td.textContent = value;
        tr.append(td);
      });
      const statusCell = document.createElement("td");
      const status = document.createElement("span");
      status.className = `test-status status-${String(test.status || "draft").toLowerCase()}`;
      status.textContent = test.status || "DRAFT";
      statusCell.append(status);
      tr.append(statusCell);
      const responses = document.createElement("td"); responses.className = "online-test-responses";
      const submitted = Number(test.submitted_count || 0); const totalStudents = Number(test.total_students || 0);
      const progress = document.createElement("span"); progress.className = "online-test-progress"; progress.setAttribute("aria-label", `${submitted} of ${totalStudents} responses`);
      const fill = document.createElement("span"); fill.style.width = `${totalStudents ? Math.min(100, submitted / totalStudents * 100) : 0}%`; progress.append(fill);
      const responseText = document.createElement("strong"); responseText.textContent = totalStudents ? `${submitted}/${totalStudents}` : String(submitted);
      if (window.EllifoPermissions.restricted) {
        responses.textContent = test.my_attempt ? [test.my_attempt.status, test.my_attempt.marks_obtained != null ? 'Marks: ' + test.my_attempt.marks_obtained : ''].filter(Boolean).join(' ? ') : 'Not attempted';
      } else responses.append(progress, responseText);
      tr.append(responses);
      const actions = document.createElement("td");
      actions.className = "assessment-actions";
      if (window.EllifoPermissions.restricted) {
        if (window.EllifoPermissions.student && String(test.status).toUpperCase() === 'ACTIVE' && test.public_token && test.my_attempt?.status !== 'SUBMITTED') {
          const take = document.createElement('a'); take.className = 'btn primary-button'; take.textContent = test.my_attempt ? 'Resume test' : 'Take test';
          take.href = '/public/online-test/' + encodeURIComponent(test.public_token) + '/take'; actions.append(take);
        }
        if (test.my_attempt) actions.append(actionButton('My result', () => showResults(test)));
      } else actions.append(actionMenu([
        ["Share", async () => {
          const link = `${location.origin}/public/online-test/${encodeURIComponent(test.public_token)}/take`;
          try {
            await navigator.clipboard.writeText(link);
            notify("Student test link copied.");
          } catch (_) {
            window.prompt("Copy this student test link:", link);
          }
        }],
        ["Results", () => showResults(test)],
        ["Edit", () => openForm(test)],
        ["Change status", () => changeStatus(test)],
        ["Delete", () => deleteTest(test), "danger"],
      ]));
      tr.append(actions);
      body.append(tr);
    });
    const hasRows = shown.length > 0;
    wrap.hidden = !hasRows;
    empty.hidden = rows.length > 0;
    empty.querySelector("[data-module-empty-title]").textContent = tests.length
      ? "No tests match these filters"
      : "No online tests yet";
    empty.querySelector("[data-module-empty-copy]").textContent = tests.length
      ? "Change or clear a filter to see more tests."
      : "Create a test and add its questions to share it with students.";
    pagination.hidden = rows.length === 0;
    pageSummary.textContent = rows.length
      ? `Showing ${start + 1}–${Math.min(start + perPage, rows.length)} of ${rows.length} tests`
      : "No matching tests";
    pageLabel.textContent = `Page ${currentPage} of ${count}`;
    previous.disabled = currentPage <= 1;
    next.disabled = currentPage >= count;
    const summary = $("[data-online-test-summary]");
    const totals = [
      ["Total tests", tests.length, "icon-document-text-copy", "total"],
      ["Active / live", tests.filter((test) => test.status === "ACTIVE").length, "icon-play", "active"],
      ["Drafts", tests.filter((test) => test.status === "DRAFT").length, "icon-edit-2", "draft"],
      ["Closed", tests.filter((test) => test.status === "CLOSED").length, "icon-tick-circle", "closed"],
    ];
    summary.replaceChildren(
      ...totals.map(([label, value, icon, tone]) => {
        const card = document.createElement("div");
        card.className = `online-test-stat tone-${tone}`;
        const copy = document.createElement("div"); copy.className = "online-test-stat-copy";
        const number = document.createElement("strong");
        number.textContent = value;
        const caption = document.createElement("span");
        caption.textContent = label;
        const badge = document.createElement("span"); badge.className = "online-test-stat-icon"; badge.innerHTML = `<i class="iconsax ${icon}" aria-hidden="true"></i>`;
        copy.append(caption, number); card.append(copy, badge);
        return card;
      }),
    );
    summary.hidden = false;
    dataView.hidden = false;
  }

  async function loadTests() {
    loading.hidden = false;
    feedback.hidden = true;
    try {
      const data = await request("/api/online-tests/list");
      tests = Array.isArray(data) ? data : [];
      renderTests();
    } catch (error) {
      notify(error.message, true);
      wrap.hidden = true;
      empty.hidden = false;
      dataView.hidden = false;
    } finally {
      loading.hidden = true;
    }
  }

  async function changeStatus(test) {
    const allowed = ["DRAFT", "ACTIVE", "CLOSED"];
    const value = window.prompt(
      `Set test status: ${allowed.join(", ")}`,
      test.status || "DRAFT",
    );
    if (!value) return;
    const status = value.trim().toUpperCase();
    if (!allowed.includes(status))
      return notify("Choose DRAFT, ACTIVE, or CLOSED.", true);
    try {
      await request(`/api/online-tests/${encodeURIComponent(test.id)}/status`, {
        method: "PATCH",
        body: JSON.stringify({ status }),
      });
      notify("Test status updated.");
      await loadTests();
    } catch (error) {
      notify(error.message, true);
    }
  }

  async function deleteTest(test) {
    if (!window.confirm(`Delete “${test.title}”?`)) return;
    try {
      await request(`/api/online-tests/${encodeURIComponent(test.id)}`, {
        method: "DELETE",
      });
      notify("Test deleted.");
      await loadTests();
    } catch (error) {
      notify(error.message, true);
    }
  }

  function showResults(test) {
    request(`/api/online-tests/${encodeURIComponent(test.id)}/results`)
      .then((data) => {
        const attempts = Array.isArray(data?.attempts) ? data.attempts : [];
        const questions = data?.test?.OnlineTestQuestions || [];
        const questionById = new Map(
          questions.map((question) => [String(question.id), question]),
        );
        resultsDialog.querySelector("[data-test-results-title]").textContent =
          test.title || "Test results";
        resultsDialog.querySelector("[data-test-results-summary]").textContent =
          `${attempts.length} student attempt${attempts.length === 1 ? "" : "s"}`;
        resultsRows.replaceChildren();
        attempts.forEach((attempt) => {
          const student = attempt.Student || {};
          const tr = document.createElement("tr");
          const name =
            `${student.first_name || ""} ${student.last_name || ""}`.trim() ||
            `Student ${attempt.student_id}`;
          [
            name,
            attempt.status || "—",
            attempt.marks_obtained == null
              ? "—"
              : `${attempt.marks_obtained} / ${data.test.total_marks ?? "—"}`,
            attempt.submitted_at
              ? new Date(attempt.submitted_at).toLocaleString()
              : "—",
          ].forEach((value) => {
            const td = document.createElement("td");
            td.textContent = value;
            tr.append(td);
          });
          const answerCell = document.createElement("td");
          const answers = attempt.OnlineTestAnswers || [];
          answers.forEach(answer => {
            const row = document.createElement("div");
            const prompt = document.createElement("span");
            window.EllifoTestContent.render(prompt, questionById.get(String(answer.question_id))?.question_text || `Question ${answer.question_id}`);
            row.append(prompt, document.createTextNode(`: ${answer.is_correct ? "Correct" : "Incorrect"} (${answer.marks_awarded ?? 0} marks)`));
            answerCell.append(row);
          });
          if (!answers.length) answerCell.textContent = "No answers";
          answerCell.className = "test-answer-summary";
          tr.append(answerCell);
          resultsRows.append(tr);
        });
        resultsDialog.querySelector("[data-test-results-empty]").hidden =
          attempts.length > 0;
        resultsDialog.showModal();
      })
      .catch((error) => notify(error.message, true));
  }

  function exportTests() {
    const rows = [
      ["Test", "Class", "Subject", "Status", "Duration (minutes)", "Questions"],
      ...visibleTests().map((test) => [
        test.title,
        classText(test),
        test.Subject?.name || test.subject_id,
        test.status,
        test.duration_minutes,
        test.question_count,
      ]),
    ];
    const csv = rows
      .map((row) =>
        row
          .map((value) => `"${String(value ?? "").replaceAll('"', '""')}"`)
          .join(","),
      )
      .join("\r\n");
    const url = URL.createObjectURL(
      new Blob([`\ufeff${csv}`], { type: "text/csv;charset=utf-8" }),
    );
    const anchor = document.createElement("a");
    anchor.href = url;
    anchor.download = "online-tests.csv";
    anchor.click();
    URL.revokeObjectURL(url);
  }

  const addBtn = $("[data-module-add]");
  if (addBtn) {
    addBtn.textContent = "Create Test";
    addBtn.hidden = !window.EllifoPermissions?.can("ADD_ONLINE_TEST");
    window.EllifoPermissions?.guard(addBtn, "ADD_ONLINE_TEST");
    addBtn.addEventListener("click", () => openForm());
  }
  $("[data-module-refresh]")?.addEventListener("click", loadTests);
  $("[data-module-export]")?.addEventListener("click", exportTests);
  classFilter?.addEventListener("change", () => {
    refillSubjects(subjectFilter, classFilter.value, "All subjects");
    currentPage = 1;
    renderTests();
  });
  [search, statusFilter, subjectFilter, pageSize].forEach((control) =>
    control.addEventListener("input", () => {
      currentPage = 1;
      renderTests();
    }),
  );
  previous.addEventListener("click", () => {
    currentPage = Math.max(1, currentPage - 1);
    renderTests();
  });
  next.addEventListener("click", () => {
    currentPage += 1;
    renderTests();
  });
  resultsDialog
    .querySelectorAll("[data-test-results-close], [data-test-results-dismiss]")
    .forEach((button) =>
      button.addEventListener("click", () => resultsDialog.close()),
    );
  loadOptions()
    .then(loadTests)
    .catch((error) => notify(error.message, true));
})();
