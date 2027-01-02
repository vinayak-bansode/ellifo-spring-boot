(() => {
  const root = document.querySelector("[data-document-path]");
  if (!root) return;

  const path = root.dataset.documentPath || "/templates";
  const generatedMode = path === "/templates/generated";
  const reportWorkspaceMode = path === "/templates/report-cards/lms-generation";
  const generatePageMode = /\/generate\/?$/.test(path);
  const typeByPath = {
    "/templates/report-cards": "REPORT_CARD",
    "/templates/id-cards": "ID_CARD",
    "/templates/leaving-certificates": "LC",
    "/templates/bonafide": "BF",
    "/templates/certificates": "CERTIFICATE",
  };
  const generationPathByType = {
    ID_CARD: "/templates/id-cards/generate",
    LC: "/templates/leaving-certificates/generate",
    BF: "/templates/bonafide/generate",
    CERTIFICATE: "/templates/certificates/generate",
  };
  const templatePathByType = {
    ID_CARD: "/templates/id-cards",
    LC: "/templates/leaving-certificates",
    BF: "/templates/bonafide",
    CERTIFICATE: "/templates/certificates",
  };
  const typeFromPath =
    Object.entries(typeByPath).find(([route]) => path.startsWith(route))?.[1] ||
    "";
  const $ = (selector) =>
    root.querySelector(selector) || document.querySelector(selector);
  const grid = $("[data-document-grid]");
  const generatedSection = $("[data-generated-section]");
  const toolbar = $("[data-document-toolbar]");
  const statsHost = $("[data-document-stats]");
  const statusBox = $("[data-document-status]");
  const generateDialog = document.querySelector("[data-generate-dialog]");
  const previewDialog = document.querySelector("[data-preview-dialog]");
  const generatorSummary = $("[data-generator-summary]");
  const generatorStepButtons = [...document.querySelectorAll("[data-document-generation-step]")];
  const generatorStepViews = [...document.querySelectorAll("[data-document-generation-view]")];
  const generatorBack = $("[data-document-generation-back]");
  const generatorNext = $("[data-document-generation-next]");
  const classSelect = $("[data-generate-class]");
  const studentList = $("[data-generator-student-list]");
  const reportStudentList = generatePageMode ? studentList : root.querySelector("[data-report-workspace] [data-student-list]");
  let templates = [];
  let generated = [];
  let standards = [];
  let students = [];
  let studentReports = [];
  let reportConfig = {
    exams: {},
    skills: {},
    staff: {},
    startDate: "",
    endDate: "",
  };
  let reportConfigSaved = false;
  let availableExams = [];
  let availableSkills = [];
  let availableStaff = [];
  let selectedTemplate = null;
  let selectedStudentIds = new Set();
  let busy = false;
  let reportRuns = [];
  let reportStep = "summary";
  let generatorStep = "summary";
  let userNames = new Map();

  const typeNames = {
    REPORT_CARD: "Report card",
    ID_CARD: "ID card",
    LC: "Leaving certificate",
    BF: "Bonafide",
    CERTIFICATE: "Certificate",
  };
  const iconFor = (type) =>
    type === "ID_CARD"
      ? "icon-card-copy"
      : type === "REPORT_CARD"
        ? "icon-document-text-copy"
        : "icon-medal-star-copy";
  const escapeHtml = (value) =>
    String(value ?? "").replace(
      /[&<>"']/g,
      (char) =>
        ({
          "&": "&amp;",
          "<": "&lt;",
          ">": "&gt;",
          '"': "&quot;",
          "'": "&#39;",
        })[char],
    );

  async function request(url, options = {}) {
    const response = await fetch(url, {
      credentials: "same-origin",
      headers: {
        Accept: "application/json",
        ...(options.body && typeof options.body === "string"
          ? { "Content-Type": "application/json" }
          : {}),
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

  function toast(message, error = false) {
    if (window.showToast)
      window.showToast(message, error ? "error" : "success");
    else {
      statusBox.textContent = message;
      statusBox.hidden = false;
    }
  }

  function showStatus(message, error = false) {
    statusBox.textContent = message;
    statusBox.hidden = false;
    statusBox.classList.toggle("error", error);
  }

  function titleFor(template) {
    return (
      template.display_name ||
      template.displayName ||
      String(template.title || "Document")
        .replace(/\.html$/i, "")
        .replaceAll("_", " ")
    );
  }

  function filteredTemplates() {
    const search = ($("[data-document-search]")?.value || "")
      .trim()
      .toLowerCase();
    const favorites = $("[data-document-favorites]")?.checked;
    return templates.filter((template) => {
      if (typeFromPath && template.type !== typeFromPath) return false;
      if (favorites && !(template.favorite || template.is_favorite))
        return false;
      const searchable = [
        titleFor(template),
        template.description,
        template.category,
        ...(template.tags || []),
      ]
        .join(" ")
        .toLowerCase();
      return !search || searchable.includes(search);
    });
  }

  function renderTemplates() {
    const rows = filteredTemplates();
    $("[data-document-count]").textContent =
      `${rows.length} template${rows.length === 1 ? "" : "s"}`;
    grid.replaceChildren();
    if (!rows.length) {
      grid.innerHTML =
        '<div class="document-empty"><i class="iconsax icon-document-text-copy" aria-hidden="true"></i><h3>No templates found</h3><p>Try another search or choose a different document type.</p></div>';
      return;
    }
    rows.forEach((template) => {
      const card = document.createElement("article");
      card.className = "template-card template-row";
      const image = template.image_url || template.imageUrl;
      const tags = Array.isArray(template.tags)
        ? template.tags.slice(0, 3)
        : [];
      card.innerHTML = `<div class="template-art">${image ? `<img src="${escapeHtml(image)}" alt="${escapeHtml(titleFor(template))} template preview" loading="lazy">` : `<span class="template-art-placeholder"><i class="iconsax ${iconFor(template.type)}" aria-hidden="true"></i></span>`}<span class="template-type-chip">${escapeHtml(typeNames[template.type] || template.type || "Document")}</span><button class="template-favorite" type="button" aria-label="${template.favorite || template.is_favorite ? "Remove favorite" : "Add favorite"}" title="Favorite">${template.favorite || template.is_favorite ? "★" : "☆"}</button></div><div class="template-card-body"><h3>${escapeHtml(titleFor(template))}</h3><p>${escapeHtml(template.description || "Generate a school ready document for your students.")}</p><div class="template-tags">${tags.map((tag) => `<span>${escapeHtml(tag)}</span>`).join("")}</div><div class="template-card-actions"><button class="btn btn-outline-secondary secondary-button" type="button" data-preview>Preview</button><button class="btn btn-primary primary-button" type="button" data-generate>Generate</button></div></div>`;
      const reportCard = template.type === "REPORT_CARD";
      card.innerHTML = `<div class="template-art">${image ? `<img src="${escapeHtml(image)}" alt="${escapeHtml(titleFor(template))} template preview" loading="lazy">` : `<span class="template-art-placeholder"><i class="iconsax ${iconFor(template.type)}" aria-hidden="true"></i></span>`}<button class="template-full-preview" type="button" data-preview aria-label="Preview ${escapeHtml(titleFor(template))}" title="Full preview">↗</button></div><div class="template-card-body"><h3>${escapeHtml(titleFor(template))}</h3><p>${escapeHtml(template.description || (reportCard ? "Official report card template for progress cards and marksheets." : "Official school document template."))}</p><div class="template-card-actions"><button class="btn btn-primary primary-button" type="button" data-generate><i class="iconsax icon-flash-copy" aria-hidden="true"></i> Generate ${escapeHtml(reportCard ? "Report Cards" : `${typeNames[template.type] || "Document"}s`)}</button></div></div>`;
      card
        .querySelector("[data-preview]")
        .addEventListener("click", () => openPreview(template));
      card
        .querySelector("[data-generate]")
        .addEventListener("click", () => {
          if (template.type === "REPORT_CARD")
            window.ellifoNavigate(`/templates/report-cards/lms-generation?templateId=${encodeURIComponent(template.id)}`);
          else openGenerator(template);
        });
      grid.append(card);
    });
  }

  function renderStats(stats = {}) {
    if (generatedMode) return;
    const cards = [
      ["Available templates", templates.length, "icon-document-text-copy"],
      [
        "Report cards",
        templates.filter((item) => item.type === "REPORT_CARD").length,
        "icon-book-copy",
      ],
      [
        "Student documents",
        templates.filter((item) =>
          ["ID_CARD", "LC", "BF", "CERTIFICATE"].includes(item.type),
        ).length,
        "icon-card-copy",
      ],
      [
        "Generated this year",
        stats.completed ?? stats.total ?? 0,
        "icon-tick-circle-copy",
      ],
    ];
    statsHost.innerHTML = cards
      .map(
        ([label, value, icon]) =>
          `<div class="document-stat"><i class="iconsax ${icon}" aria-hidden="true"></i><span>${label}</span><strong>${value}</strong></div>`,
      )
      .join("");
  }

  function classNameFor(id) {
    const row = standards.find((item) => Number(item.id) === Number(id));
    return [row?.class_name || row?.className || row?.name || row?.standard_name, row?.section, row?.stream].filter(Boolean).join(" - ") || row?.display_name || row?.displayName || `Class ${id}`;
  }

  function setReportStep(step) {
    reportStep = step;
    root.querySelectorAll("[data-report-step-button]").forEach((button) => {
      const active = button.dataset.reportStepButton === step;
      button.classList.toggle("active", active);
      button.setAttribute("aria-current", active ? "step" : "false");
    });
    root.querySelectorAll("[data-report-step-view]").forEach((panel) => {
      panel.hidden = panel.dataset.reportStepView !== step;
    });
    const target = $("[data-report-target]");
    if (target) target.textContent = classSelect.value ? classNameFor(classSelect.value) : "Select class";
  }

  function fillReportSelectors() {
    const templateSelect = $("[data-report-template-select]");
    const reportTemplates = templates.filter((item) => item.type === "REPORT_CARD");
    templateSelect.innerHTML = '<option value="">Choose report card template</option>' + reportTemplates.map((item) => `<option value="${escapeHtml(item.id)}">${escapeHtml(titleFor(item))}</option>`).join("");
    const reportClassSelect = $("[data-report-class-select]");
    const options = '<option value="">Choose a class</option>' + standards.map((item) => `<option value="${escapeHtml(item.id)}">${escapeHtml([item.class_name || item.className || item.name || item.standard_name, item.section, item.stream].filter(Boolean).join(" - ") || item.display_name || item.displayName || `Class ${item.id}`)}</option>`).join("");
    reportClassSelect.innerHTML = options;
    $("[data-report-summary-class]").innerHTML = '<option value="">All Classes</option>' + standards.map((item) => `<option value="${escapeHtml(item.id)}">${escapeHtml([item.class_name || item.className || item.name || item.standard_name, item.section, item.stream].filter(Boolean).join(" - ") || item.display_name || item.displayName || `Class ${item.id}`)}</option>`).join("");
  }

  async function loadReportSummary() {
    const [configs, users] = await Promise.all([
      request("/api/pdf-generation/report-card/configs"),
      request("/api/users/list"),
    ]);
    reportRuns = Array.isArray(configs) ? configs : [];
    const staff = Array.isArray(users) ? users : users?.users || [];
    userNames = new Map(staff.map((item) => [Number(item.id), staffName(item)]));
    const classIds = [...new Set(reportRuns.map((run) => Number(run.standard_id ?? run.standardId)).filter(Boolean))];
    const counts = await Promise.all(classIds.map(async (standardId) => {
      const result = await request("/api/students/getStudentByClassid", {
        method: "POST",
        body: JSON.stringify({ standard_id: standardId, limit: 1000 }),
      }).catch(() => []);
      const rows = Array.isArray(result) ? result : result?.students || [];
      return [standardId, rows.length];
    }));
    const studentCounts = new Map(counts);
    reportRuns = reportRuns.map((run) => ({ ...run, student_count: studentCounts.get(Number(run.standard_id ?? run.standardId)) ?? 0 }));
    const scopedTemplate = new URLSearchParams(window.location.search).get("templateId");
    $("[data-report-run-count]").textContent = reportRuns.filter(run => !scopedTemplate || Number(run.template_id ?? run.templateId) === Number(scopedTemplate)).length;
    renderReportSummary();
  }

  function renderReportSummary() {
    const host = $("[data-report-config-list]");
    const classFilter = $("[data-report-summary-class]").value;
    const query = $("[data-report-summary-search]").value.trim().toLowerCase();
    const selectedId = new URLSearchParams(window.location.search).get("templateId");
    $("[data-report-run-count]").textContent = reportRuns.filter(run => !selectedId || Number(run.template_id ?? run.templateId) === Number(selectedId)).length;
    const rows = reportRuns.filter((run) => {
      if (selectedId && Number(run.template_id ?? run.templateId) !== Number(selectedId)) return false;
      if (classFilter && Number(run.standard_id ?? run.standardId) !== Number(classFilter)) return false;
      const template = templates.find((item) => Number(item.id) === Number(run.template_id ?? run.templateId));
      const searchable = `${titleFor(template || {})} ${classNameFor(run.standard_id ?? run.standardId)} ${userNames.get(Number(run.updated_by ?? run.updatedBy)) || ""}`.toLowerCase();
      return !query || searchable.includes(query);
    });
    $("[data-report-summary-count]").textContent = `Showing ${rows.length} runs`;
    host.replaceChildren();
    if (!rows.length) {
      host.innerHTML = '<div class="report-summary-empty"><h3>No saved report configurations</h3><p>Start a new report run to choose a template, configure a class, and generate student report cards.</p></div>';
      return;
    }
    rows.forEach((run) => {
      const template = templates.find((item) => Number(item.id) === Number(run.template_id ?? run.templateId));
      const standardId = run.standard_id ?? run.standardId;
      const updated = run.updated_at ?? run.updatedAt;
      const updatedLabel = updated ? new Date(updated).toLocaleDateString(undefined, { weekday: "short", month: "short", day: "numeric" }) : "Saved configuration";
      const card = document.createElement("article");
      card.className = "report-run-card";
      card.innerHTML = `<span class="report-run-icon"><i class="iconsax icon-folder-open-copy" aria-hidden="true"></i></span><div class="report-run-details"><div class="report-run-title"><h3>${escapeHtml(titleFor(template || { title: "Report card" }))}</h3><span class="report-run-badge">${escapeHtml(classNameFor(standardId))}</span><span class="report-run-badge muted">${escapeHtml(run.student_count ?? "—")} Students</span><span class="report-run-status">${run.is_published || run.published ? "Published" : "Draft"}</span></div><div class="report-run-meta"><span>◷ Updated ${escapeHtml(updatedLabel)}</span><span>✎ Updated by: ${escapeHtml(userNames.get(Number(run.updated_by ?? run.updatedBy)) || "Staff")}</span><span>▣ Config ID: #${escapeHtml(run.id)}</span></div></div><button type="button" class="btn btn-outline-secondary secondary-button" data-edit-report-config="${escapeHtml(run.id)}"><i class="iconsax icon-setting-copy" aria-hidden="true"></i> Edit Config</button>`;
      card.querySelector("[data-edit-report-config]").addEventListener("click", () => openSavedReport(run));
      host.append(card);
    });
  }

  async function openSavedReport(run) {
    const requestedId = new URLSearchParams(window.location.search).get("templateId");
    if (requestedId && Number(run.template_id ?? run.templateId) !== Number(requestedId)) return toast("Choose a configuration for the selected template.", true);
    selectedTemplate = templates.find((item) => Number(item.id) === Number(run.template_id ?? run.templateId));
    if (!selectedTemplate) return toast("The report card template is unavailable.", true);
    const standardId = Number(run.standard_id ?? run.standardId);
    if (!standardId) return toast("The saved report configuration has no class.", true);
    classSelect.value = String(standardId);
    $("[data-report-template-select]").value = String(selectedTemplate.id);
    $("[data-report-class-select]").value = classSelect.value;
    for (const select of [classSelect, $("[data-report-template-select]"), $("[data-report-class-select]")]) select.dispatchEvent(new Event("ellifo:sync"));
    selectedStudentIds.clear();
    try {
      const result = await request("/api/students/getStudentByClassid", {
        method: "POST",
        body: JSON.stringify({ standard_id: standardId, limit: 1000 }),
      });
      students = Array.isArray(result) ? result : result?.students || [];
      await loadReportState(standardId);
      renderStudents();
      if (!reportConfigSaved) {
        setReportStep("summary");
        return toast("This saved configuration could not be found. Start a new report run.", true);
      }
      setReportStep("configuration");
    } catch (error) {
      toast(error.message, true);
    }
  }

  async function startNewReport() {
    const requested = new URLSearchParams(window.location.search).get("templateId");
    selectedTemplate = templates.find((item) => Number(item.id) === Number(requested)) || null;
    classSelect.value = "";
    $("[data-report-class-select]").value = "";
    $("[data-report-template-select]").value = selectedTemplate ? String(selectedTemplate.id) : "";
    students = [];
    studentReports = [];
    selectedStudentIds.clear();
    reportConfig = { exams: {}, skills: {}, staff: {}, startDate: "", endDate: "" };
    reportConfigSaved = false;
    renderStudents();
    setReportStep("configuration");
    $("[data-report-config]").hidden = !selectedTemplate;
  }

  async function loadReportWorkspace() {
    await Promise.all([loadTemplates(), loadStandards()]);
    fillReportSelectors();
    const requested = new URLSearchParams(window.location.search).get("templateId");
    selectedTemplate = templates.find((item) => Number(item.id) === Number(requested)) || null;
    $("[data-report-template-select]").value = selectedTemplate ? String(selectedTemplate.id) : "";
    await loadReportSummary();
    setReportStep("summary");
  }

  async function loadTemplates() {
    grid.innerHTML =
      '<div class="document-empty"><p>Loading document templates…</p></div>';
    try {
      const result = await request("/api/templates/list");
      templates = Array.isArray(result) ? result : result?.templates || [];
      renderTemplates();
      const stats = await request("/api/pdf-generation/statistics").catch(
        () => ({}),
      );
      renderStats(stats || {});
    } catch (error) {
      grid.innerHTML = `<div class="document-empty"><h3>Templates could not be loaded</h3><p>${escapeHtml(error.message)}</p></div>`;
    }
  }

  function openPreview(template) {
    selectedTemplate = template;
    $("[data-preview-title]").textContent = titleFor(template);
    const target = $("[data-preview-content]");
    const image = template.image_url || template.imageUrl;
    target.innerHTML = image
      ? `<img src="${escapeHtml(image)}" alt="${escapeHtml(titleFor(template))} template preview">`
      : `<div class="preview-placeholder"><i class="iconsax ${iconFor(template.type)}" aria-hidden="true"></i><strong>${escapeHtml(titleFor(template))}</strong><br>${escapeHtml(template.description || "A preview image has not been added for this template yet. You can still generate a document from it.")}</div>`;
    previewDialog.showModal();
  }

  async function loadStandards() {
    if (standards.length) return standards;
    const result = await request("/api/standards/list");
    standards = Array.isArray(result) ? result : [];
    classSelect.innerHTML =
      '<option value="">Choose a class</option>' +
      standards
        .map(
          (item) =>
            `<option value="${escapeHtml(item.id)}">${escapeHtml([item.class_name || item.className || item.name || item.standard_name, item.section, item.stream].filter(Boolean).join(" - ") || item.display_name || item.displayName || `Class ${item.id}`)}</option>`,
        )
        .join("");
    return standards;
  }

  function setGeneratorStep(step) {
    generatorStep = step;
    generatorStepViews.forEach((view) => {
      view.hidden = view.dataset.documentGenerationView !== step;
    });
    generatorStepButtons.forEach((button) => {
      const active = button.dataset.documentGenerationStep === step;
      button.classList.toggle("active", active);
      button.setAttribute("aria-current", active ? "step" : "false");
    });
    generatorBack.hidden = step === "summary";
    generatorNext.hidden = step === "students";
    generatorNext.textContent = step === "summary" ? "Next: Configuration" : "Next: Students";
    const error = $("[data-generator-page-error]");
    error.hidden = true;
    error.textContent = "";
  }

  function renderGeneratorSummary(template) {
    const image = template.image_url || template.imageUrl;
    $("[data-generator-summary-type]").textContent = typeNames[template.type] || "Document";
    generatorSummary.innerHTML = `<article class="document-generation-summary-card"><span class="document-generation-summary-art">${image ? `<img src="${escapeHtml(image)}" alt="${escapeHtml(titleFor(template))} preview">` : `<i class="iconsax ${iconFor(template.type)}" aria-hidden="true"></i>`}</span><span class="document-generation-summary-copy"><span class="document-generation-summary-type">${escapeHtml(typeNames[template.type] || "Document")}</span><h3>${escapeHtml(titleFor(template))}</h3><p>${escapeHtml(template.description || "This document will be generated for the students you select.")}</p></span></article>`;
  }

  // Preserve the class selected in the class workspace throughout ID-card generation.
  const classContext = new URLSearchParams(window.location.search).get("classId");
  function withClassContext(target) {
    if (typeFromPath !== "ID_CARD" || !classContext || !/^\d+$/.test(classContext)) return target;
    return `${target}${target.includes("?") ? "&" : "?"}classId=${encodeURIComponent(classContext)}`;
  }

  function openGenerator(template) {
    const target = generationPathByType[template.type];
    if (!target) {
      toast(`No generation page is available for ${typeNames[template.type] || "this document"}.`, true);
      return;
    }
    window.ellifoNavigate(withClassContext(`${target}?templateId=${encodeURIComponent(template.id)}`));
  }

  async function loadGeneratorPage() {
    const workspace = $("[data-document-generation-workspace]");
    workspace.hidden = false;
    const fallbackReturnPath = templatePathByType[typeFromPath] || "/templates";
    document.querySelectorAll("[data-generator-return]").forEach((link) => { link.href = withClassContext(fallbackReturnPath); });
    $("[data-generator-page-loading]").hidden = false;
    $("[data-document-generation-steps]").hidden = true;
    generatorStepViews.forEach((view) => { view.hidden = true; });
    $("[data-generator-page-navigation]").hidden = true;
    $("[data-generator-page-error]").hidden = true;
    try {
      await Promise.all([loadTemplates(), loadStandards()]);
      const templateId = new URLSearchParams(window.location.search).get("templateId");
      const template = templateId
        ? templates.find((item) =>
            Number(item.id) === Number(templateId) && item.type === typeFromPath)
        : null;
      if (!template) throw new Error("The selected document template could not be found. Return to the template list and choose it again.");

      selectedTemplate = template;
      selectedStudentIds = new Set();
      students = [];
      studentReports = [];
      reportConfig = { exams: {}, skills: {}, staff: {}, startDate: "", endDate: "" };
      reportConfigSaved = false;
      $("[data-generator-page-title]").textContent = `Generate ${titleFor(template)}`;
      $("[data-generator-page-description]").textContent = template.description || `Prepare ${titleFor(template)} for the students you select.`;
      $("[data-generator-page-error]").hidden = true;
      $("[data-generate-search]").value = "";
      $("[data-document-config]").hidden = !["LC", "BF"].includes(template.type);
      $("[data-config-purpose]").hidden = template.type !== "BF";
      for (const selector of ["[data-config-reason]", "[data-config-conduct]", "[data-config-remarks]"])
        $(selector).hidden = template.type !== "LC";
      classSelect.value = "";
      studentList.innerHTML = '<tr><td colspan="4">Choose a class to load students.</td></tr>';
      $("[data-generator-progress]").hidden = true;
      $("[data-generator-current-target]").textContent = "Select class";
      const returnPath = templatePathByType[template.type] || "/templates";
      document.querySelectorAll("[data-generator-return]").forEach((link) => { link.href = withClassContext(returnPath); });
      renderGeneratorSummary(template);
      $("[data-generator-page-loading]").hidden = true;
      $("[data-document-generation-steps]").hidden = false;
      $("[data-generator-page-navigation]").hidden = false;
      setGeneratorStep("summary");
      if (typeFromPath === "ID_CARD" && classContext
          && standards.some(standard => String(standard.id) === classContext)) {
        classSelect.value = classContext;
        classSelect.dispatchEvent(new Event("change", { bubbles: true }));
      }
    } catch (cause) {
      $("[data-generator-page-loading]").hidden = true;
      const error = $("[data-generator-page-error]");
      error.textContent = cause.message || "The document generator could not be loaded.";
      error.hidden = false;
    }
  }

  async function loadStudents() {
    const standardId = Number(classSelect.value);
    selectedStudentIds.clear();
    studentReports = [];
    $("[data-generator-current-target]").textContent = standardId
      ? classNameFor(standardId)
      : "Select class";
    if (!standardId) {
      students = [];
      renderStudents();
      return;
    }
    studentList.innerHTML = generatePageMode
      ? '<tr><td colspan="4">Loading students…</td></tr>'
      : '<div class="student-list-empty">Loading students…</div>';
    try {
      const result = await request("/api/students/getStudentByClassid", {
        method: "POST",
        body: JSON.stringify({ standard_id: standardId, limit: 1000 }),
      });
      students = Array.isArray(result) ? result : result?.students || [];
      if (selectedTemplate?.type === "REPORT_CARD")
        await loadReportState(standardId);
      if (generatePageMode) await loadDocumentState(standardId);
      renderStudents();
    } catch (error) {
      studentList.innerHTML = generatePageMode ? `<tr><td colspan="4">${escapeHtml(error.message)}</td></tr>` : `<div class="student-list-empty">${escapeHtml(error.message)}</div>`;
    }
  }

  function studentName(student) {
    return (
      [student.first_name, student.middle_name, student.last_name]
        .filter(Boolean)
        .join(" ") ||
      student.name ||
      student.full_name ||
      `Student ${student.id}`
    );
  }
  function filteredStudents() {
    const query = ($(reportWorkspaceMode ? "[data-report-student-search]" : "[data-generate-search]").value || "")
      .toLowerCase()
      .trim();
    return students.filter(
      (student) =>
        !query ||
        `${studentName(student)} ${student.roll_number || student.rollNumber || ""} ${student.admission_number || student.admissionNumber || ""}`
          .toLowerCase()
          .includes(query),
    );
  }
  function renderStudents() {
    const rows = filteredStudents();
    if (reportWorkspaceMode || generatePageMode) {
      renderReportDispatch(rows);
      return;
    }
    const stepCount = $("[data-generator-student-count]");
    if (stepCount) stepCount.textContent = String(students.length);
    $("[data-student-count]").textContent =
      `${selectedStudentIds.size} selected · ${rows.length} shown`;
    studentList.replaceChildren();
    if (!rows.length) {
      studentList.innerHTML = `<div class="student-list-empty">${students.length ? "No students match this search." : "No students found in this class."}</div>`;
      return;
    }
    rows.forEach((student) => {
      const id = Number(student.id);
      const label = document.createElement("label");
      label.className = "document-student";
      const report =
        selectedTemplate?.type === "REPORT_CARD"
          ? studentReports.find((item) => Number(item.studentId) === id)
          : null;
      label.innerHTML = `<input type="checkbox" ${selectedStudentIds.has(id) ? "checked" : ""}><span class="student-avatar">${escapeHtml(studentName(student).slice(0, 1).toUpperCase())}</span><span><strong>${escapeHtml(studentName(student))}</strong><small>${escapeHtml(student.roll_number || student.rollNumber || "Student")}</small></span>${report ? `<span class="student-report-state"><small>${escapeHtml(report.status || "NOT_GENERATED")}</small><span class="student-report-actions">${report.public_url ? '<button type="button" data-report-preview>View</button>' : ""}${report.status === "COMPLETED" ? `<button type="button" data-report-publish>${report.isPublished ? "Unpublish" : "Publish"}</button><button type="button" data-report-lock>${report.isLocked ? "Unlock" : "Lock"}</button>${report.isPublished ? "" : '<button type="button" data-report-delete>Delete</button>'}` : ""}${report.isPublished ? "" : `<button type="button" data-report-generate>${report.public_url ? "Regenerate" : "Generate"}</button>`}</span></span>` : ""}`;
      label.querySelector("input").addEventListener("change", (event) => {
        if (event.target.checked) selectedStudentIds.add(id);
        else selectedStudentIds.delete(id);
        renderStudents();
      });
      label
        .querySelector("[data-report-generate]")
        ?.addEventListener("click", (event) => {
          event.preventDefault();
          generateOneReport(id);
        });
      label
        .querySelector("[data-report-preview]")
        ?.addEventListener("click", (event) => {
          event.preventDefault();
          previewGeneratedPdf(report?.public_url);
        });
      label
        .querySelector("[data-report-publish]")
        ?.addEventListener("click", (event) => {
          event.preventDefault();
          setReportPublished(report, !report.isPublished);
        });
      label
        .querySelector("[data-report-lock]")
        ?.addEventListener("click", (event) => {
          event.preventDefault();
          setReportLock(report, !report.isLocked);
        });
      label
        .querySelector("[data-report-delete]")
        ?.addEventListener("click", (event) => {
          event.preventDefault();
          deleteReport(report);
        });
      studentList.append(label);
    });
  }

  $("[data-report-generate-selected]")?.addEventListener("click", generateSelected);

  function renderReportDispatch(rows = filteredStudents()) {
    reportStudentList.replaceChildren();
    const selectedAction = $(generatePageMode ? "[data-generate-submit]" : "[data-report-generate-selected]");
    if (selectedAction) { selectedAction.hidden = selectedStudentIds.size === 0; selectedAction.textContent = `Generate selected (${selectedStudentIds.size})`; }
    $(generatePageMode ? "[data-generator-student-count]" : "[data-report-student-count]").textContent = students.length;
    if (generatePageMode) {
      $("[data-student-count]").textContent = `${selectedStudentIds.size} selected · ${rows.length} shown`;
      $("[data-download-combined]").textContent = selectedStudentIds.size ? "Download selected" : "Download All";
      $("[data-generator-run-summary]").textContent = `${studentReports.filter(row => row.status === "COMPLETED").length} of ${students.length} students have completed documents.`;
      const completed = studentReports.filter(row => row.status === "COMPLETED");
      $("[data-generator-publish-all]").checked = completed.length > 0 && completed.every(row => row.isPublished);
      root.querySelectorAll("[data-document-generation-view='students'] button, [data-generator-publish-all]").forEach(control => control.disabled = busy);
    }
    if (!selectedTemplate || !classSelect.value) {
      reportStudentList.innerHTML = '<tr><td colspan="4">Choose a template and class in Configuration to load students.</td></tr>';
      return;
    }
    if (!rows.length) {
      reportStudentList.innerHTML = `<tr><td colspan="4">${students.length ? "No students match this search." : "No students are enrolled in this class."}</td></tr>`;
      return;
    }
    [...rows].sort((a,b) => Number(selectedStudentIds.has(Number(b.id))) - Number(selectedStudentIds.has(Number(a.id)))).forEach((student) => {
      const id = Number(student.id);
      const report = studentReports.find((item) => Number(item.studentId) === id);
      const row = document.createElement("tr");
      const status = report?.status || "NOT_GENERATED";
      row.innerHTML = `<td><label class="report-student-name"><input type="checkbox" ${selectedStudentIds.has(id) ? "checked" : ""} aria-label="Select ${escapeHtml(studentName(student))}"><span class="report-student-avatar">${escapeHtml(studentName(student).slice(0, 1).toUpperCase())}</span><span><strong>${escapeHtml(studentName(student))}</strong><small>${escapeHtml(student.admission_number || student.admissionNumber || "")}</small></span></label></td><td>${escapeHtml(student.roll_number || student.rollNumber || "—")}</td><td><span class="report-pdf-status ${escapeHtml(String(status).toLowerCase())}"><i></i>${status === "COMPLETED" ? `PDF Ready · ${report?.isPublished ? "Published" : "Draft"}${report?.isLocked ? " · Locked" : ""}` : escapeHtml(status.replaceAll("_", " "))}</span></td><td><div class="report-student-actions">${report?.public_url ? '<button type="button" data-report-preview>View</button>' : ""}<button type="button" data-report-generate>${report?.id ? "Regenerate" : "Generate"}</button>${report?.id ? `<button type="button" data-report-publish>${report.isPublished ? "Unpublish" : "Publish"}</button><button type="button" data-report-lock>${report.isLocked ? "Unlock" : "Lock"}</button><button type="button" data-report-delete>Delete</button>` : ""}</div></td>`;
      row.querySelector("input").addEventListener("change", (event) => {
        if (event.target.checked) selectedStudentIds.add(id);
        else selectedStudentIds.delete(id);
        renderReportDispatch();
      });
      row.querySelectorAll("button").forEach(button => button.disabled = busy);
      if (report?.isLocked || report?.isPublished) {
        const generate = row.querySelector("[data-report-generate]");
        generate.disabled = true;
        generate.title = report.isPublished ? "Unpublish and unlock this document before regenerating." : "Unlock this document before regenerating.";
      }
      const publish = row.querySelector("[data-report-publish]");
      if (publish && report.status !== "COMPLETED" && !report.isPublished) { publish.disabled = true; publish.title = "Generate a completed PDF before publishing."; }
      const remove = row.querySelector("[data-report-delete]");
      if (remove && report.isPublished) { remove.disabled = true; remove.title = "Unpublish this document before deleting."; }
      row.querySelector("[data-report-generate]")?.addEventListener("click", () => generateOneReport(id));
      row.querySelector("[data-report-preview]")?.addEventListener("click", () => previewGeneratedPdf(report?.public_url));
      row.querySelector("[data-report-publish]")?.addEventListener("click", () => setReportPublished(report, !report.isPublished));
      row.querySelector("[data-report-lock]")?.addEventListener("click", () => setReportLock(report, !report.isLocked));
      row.querySelector("[data-report-delete]")?.addEventListener("click", () => deleteReport(report));
      reportStudentList.append(row);
    });
  }

  function setDialogError(message) {
    if (reportWorkspaceMode) {
      const box = $("[data-report-error]");
      box.textContent = message;
      box.hidden = false;
      return;
    }
    const box = $(generatePageMode ? "[data-generator-page-error]" : "[data-generate-error]");
    box.textContent = message;
    box.hidden = false;
  }

  function reportSchema() {
    return (
      selectedTemplate?.schema_data?.config ||
      selectedTemplate?.schemaData?.config ||
      {}
    );
  }
  function reportGroups() {
    const schema = reportSchema();
    const preschool = /preschool/i.test([
      selectedTemplate?.title, selectedTemplate?.display_name, selectedTemplate?.displayName,
    ].filter(Boolean).join(" "));
    let skills =
      schema.skills && typeof schema.skills === "object" ? schema.skills : {};
    if (skills.config?.skills && typeof skills.config.skills === "object")
      skills = skills.config.skills;
    if (preschool && !Object.values(skills).some(value => !value?.type || value.type === "skill"))
      skills = { StandardSkills: { type: "skill", label: "Activities", level: "class", required: true } };
    return {
      exams: Object.entries(
        schema.exams && typeof schema.exams === "object"
          ? schema.exams
          : Object.keys(schema).length || preschool
            ? {}
            : { default: { required: true } },
      ).map(([key, value]) => ({
        key,
        label: value?.label || key,
        required: value?.required === true,
      })),
      skills: Object.entries(skills)
        .filter(([, value]) => !value?.type || value.type === "skill")
        .map(([key, value]) => ({
          key,
          label: value?.label || key,
          required: value?.required === true || (preschool && Object.keys(skills).length === 1),
          level: String(value?.level || (key === "StandardSkills" ? "class" : "school")).toLowerCase(),
        })),
      staff: Object.entries(schema)
        .filter(([, value]) => value?.type === "teacher")
        .map(([key, value]) => ({
          key,
          label: value.label || key,
          required: value.required === true,
          role: value.role || "",
        })),
      attendance:
        Object.entries(schema).find(
          ([, value]) => value?.type === "attendance",
        )?.[1] ||
        schema.attendance ||
        Object.values(skills).find(value => value?.type === "attendance") || null,
    };
  }

  function isExcelReportTemplate() {
    const config = reportSchema();
    const nestedSkills = config.skills?.config?.skills || config.skills || {};
    return [...Object.values(config), ...Object.values(nestedSkills)].some(
      (value) => value && typeof value === "object" && value.type === "excel",
    );
  }

  function staffName(person) {
    return person.name || person.full_name || person.display_name ||
      [person.first_name || person.firstName, person.middle_name || person.middleName, person.last_name || person.lastName].filter(Boolean).join(" ") || person.email || "Staff member";
  }

  function selectionIds(values) {
    return [...new Set((Array.isArray(values) ? values : []).map(Number).filter(id => Number.isFinite(id) && id > 0))];
  }

  function selectionRows(rows, ids, kind) {
    const result = [...rows];
    ids.forEach(id => {
      if (!result.some(row => Number(row.id) === id)) result.push({id, name: `Saved ${kind} (unavailable)`, unavailable: true});
    });
    return result.sort((a, b) => Number(ids.includes(Number(b.id))) - Number(ids.includes(Number(a.id))) || String(a.name || a.title || "").localeCompare(String(b.name || b.title || "")));
  }

  function reportChanged() {
    reportConfigSaved = false;
    $("[data-report-config-dot]").hidden = true;
    $("[data-report-config-state]").textContent = "Unsaved changes. Save before generating reports.";
    $("[data-report-validation]").textContent = "Review your selections, then save to continue.";
  }

  async function loadReportOptions(standardId) {
    const [exams, skills, team] = await Promise.all([
      request(`/api/exams/list?standard_id=${standardId}`),
      request("/api/skills/list"),
      request("/api/users/list"),
    ]);
    availableExams = Array.isArray(exams) ? exams : [];
    availableSkills = Array.isArray(skills) ? skills : [];
    availableStaff = (Array.isArray(team) ? team : team?.users || []).filter(
      (item) => item?.role || item?.role_name,
    );
  }

  function renderReportConfiguration() {
    const host = $(`[data-report-config-fields]`);
    const groups = reportGroups();
    const parts = [];
    for (const group of groups.exams) {
      const ids = selectionIds(reportConfig.exams[group.key]);
      const rows = selectionRows(availableExams.filter(
        (exam) =>
          Number(exam.standard_id || exam.standardId) ===
          Number(classSelect.value),
      ), ids, "exam");
      parts.push(
        `<div class="report-config-group"><strong>${escapeHtml(group.label)}${group.required ? " · Required" : ""}</strong><div class="report-config-options">${rows.length ? rows.map((exam) => `<label><input type="checkbox" data-report-kind="exams" data-report-group="${escapeHtml(group.key)}" value="${exam.id}" ${ids.includes(Number(exam.id)) ? "checked" : ""}><span>${escapeHtml([exam.title || exam.name || `Exam ${exam.id}`, exam.subject_name || exam.subjectName].filter(Boolean).join(" · "))}</span></label>`).join("") : "<small>No exams are available for this class.</small>"}</div></div>`,
      );
    }
    for (const group of groups.skills) {
      const ids = selectionIds(reportConfig.skills[group.key]);
      const rows = selectionRows(availableSkills.filter((skill) => {
        const level = String(skill.level || "School").toLowerCase();
        if (group.level === "subject") return level === "subject" && availableExams.some(exam => Number(exam.subject_id || exam.subjectId) === Number(skill.subject_id || skill.subjectId));
        if (["class", "standard"].includes(group.level))
          return (
            ["class", "standard"].includes(level) &&
            Number(skill.standard_id || skill.standardId) ===
              Number(classSelect.value)
          );
        return level === "school";
      }), ids, "skill");
      parts.push(
        `<div class="report-config-group"><strong>${escapeHtml(group.label)}${group.required ? " · Required" : ""}</strong><div class="report-config-options">${rows.length ? rows.map((skill) => `<label><input type="checkbox" data-report-kind="skills" data-report-group="${escapeHtml(group.key)}" value="${skill.id}" ${ids.includes(Number(skill.id)) ? "checked" : ""}><span>${escapeHtml(skill.name || skill.title || `Skill ${skill.id}`)}</span></label>`).join("") : "<small>No matching skills are available.</small>"}</div></div>`,
      );
    }
    for (const group of groups.staff) {
      const rows = availableStaff.filter(person => {
        if (Number(reportConfig.staff[group.key]) === Number(person.id)) return true;
        const role = String(person.role || person.role_name).toLowerCase();
        return group.role ? role === group.role.toLowerCase() : group.key.toLowerCase().includes("principal") ? ["admin", "principal"].includes(role) : role === "teacher";
      });
      parts.push(
        `<label class="document-field"><span>${escapeHtml(group.label)}${group.required ? " · Required" : ""}</span><select data-report-staff="${escapeHtml(group.key)}"><option value="">Choose staff member</option>${rows.map((person) => `<option value="${person.id}" ${Number(reportConfig.staff[group.key]) === Number(person.id) ? "selected" : ""}>${escapeHtml(staffName(person))}</option>`).join("")}</select></label>`,
      );
    }
    if (groups.attendance)
      parts.push(
        `<label class="document-field"><span>Attendance start date${groups.attendance.required ? " · Required" : ""}</span><input type="date" data-report-date="startDate" value="${escapeHtml(String(reportConfig.startDate || "").slice(0, 10))}"></label><label class="document-field"><span>Attendance end date${groups.attendance.required ? " · Required" : ""}</span><input type="date" data-report-date="endDate" value="${escapeHtml(String(reportConfig.endDate || "").slice(0, 10))}"></label>`,
      );
    host.innerHTML =
      parts.join("") ||
      '<div class="student-list-empty">No additional report options are required for this template.</div>';
    const nodes = [...host.children];
    const assessment = document.createElement("section");
    assessment.className = "report-config-card report-assessment-config";
    assessment.innerHTML = '<header><span class="report-config-card-icon">✧</span><div><h3>Exams &amp; Skill Assessments</h3><p>Select the exam groups and skills included in this report card.</p></div></header>';
    const side = document.createElement("div");
    side.className = "report-config-aside";
    const staffSection = document.createElement("section");
    staffSection.className = "report-config-card report-staff-config";
    staffSection.innerHTML = '<header><span class="report-config-card-icon">♙</span><div><h3>Signatories &amp; Staff</h3><p>Choose staff members whose stored signatures will appear on the report.</p></div></header>';
    const attendanceSection = document.createElement("section");
    attendanceSection.className = "report-config-card report-attendance-config";
    attendanceSection.innerHTML = '<header><span class="report-config-card-icon">▦</span><div><h3>Attendance</h3><p>Calculate working and present days for the academic evaluation cycle.</p></div></header>';
    nodes.forEach((node) => {
      if (node.classList.contains("report-config-group") || !node.matches(".document-field")) assessment.append(node);
      else if (node.querySelector("[data-report-staff]")) staffSection.append(node);
      else attendanceSection.append(node);
    });
    side.append(staffSection);
    if (attendanceSection.querySelector(".document-field")) side.append(attendanceSection);
    host.replaceChildren(assessment, side);
    host.querySelectorAll(".report-config-group").forEach((group) => {
      const skillInput = group.querySelector('[data-report-kind="skills"]');
      if (!skillInput) return;
      const key = skillInput.dataset.reportGroup;
      const heading = group.querySelector("strong");
      const headingRow = document.createElement("div");
      headingRow.className = "report-config-group-heading";
      heading?.replaceWith(headingRow);
      if (heading) headingRow.append(heading);
      const selected = document.createElement("span");
      selected.className = "report-skill-selected-count";
      selected.dataset.skillSelectedCount = key;
      selected.textContent = `${(reportConfig.skills[key] || []).length} selected`;
      headingRow.append(selected);
      const search = document.createElement("input");
      search.type = "search";
      search.className = "report-skill-search";
      search.placeholder = "Search skills…";
      search.setAttribute("aria-label", `Search ${heading?.textContent || "skills"}`);
      group.insertBefore(search, group.querySelector(".report-config-options"));
      search.addEventListener("input", () => {
        const query = search.value.trim().toLowerCase();
        group.querySelectorAll(".report-config-options label").forEach((label) => {
          label.hidden = !label.textContent.toLowerCase().includes(query);
        });
      });
    });
    host.querySelectorAll("[data-report-kind]").forEach((input) =>
      input.addEventListener("change", () => {
        const target =
          input.dataset.reportKind === "exams"
            ? reportConfig.exams
            : reportConfig.skills;
        const ids = new Set(selectionIds(target[input.dataset.reportGroup]));
        if (input.checked) ids.add(Number(input.value));
        else ids.delete(Number(input.value));
        target[input.dataset.reportGroup] = [...ids];
        reportChanged();
        const options = input.closest(".report-config-options");
        [...options.children].sort((a,b) => Number(b.querySelector("input")?.checked) - Number(a.querySelector("input")?.checked)).forEach(row => options.append(row));
        const selected = host.querySelector(`[data-skill-selected-count="${CSS.escape(input.dataset.reportGroup)}"]`);
        if (selected) selected.textContent = `${target[input.dataset.reportGroup].length} selected`;
      }),
    );
    host.querySelectorAll("[data-report-staff]").forEach((select) =>
      select.addEventListener("change", () => {
        if (select.value)
          reportConfig.staff[select.dataset.reportStaff] = Number(select.value);
        else delete reportConfig.staff[select.dataset.reportStaff];
        reportChanged();
      }),
    );
    host.querySelectorAll("[data-report-date]").forEach((input) =>
      input.addEventListener("change", () => {
        reportConfig[input.dataset.reportDate] = input.value;
        reportChanged();
      }),
    );
    const published = studentReports.some(row => row.isPublished);
    host.querySelectorAll("input,select").forEach(input => input.disabled = published);
    $("[data-report-validation]").textContent = published ? "Unpublish reports to change this configuration." : reportConfigSaved ? "Configuration is ready. Continue to students and generate reports." : "Review your selections, then save to continue.";
    $(`[data-report-config-state]`).textContent = reportConfigSaved
      ? "Configuration saved for this class."
      : "Save these selections before generating report cards.";
  }

  async function loadReportState(standardId) {
    if (selectedTemplate?.type !== "REPORT_CARD") return;
    const templateId = selectedTemplate.id;
    const isCurrentSelection = () => Number(selectedTemplate?.id) === Number(templateId) && Number(classSelect.value) === Number(standardId);
    $(`[data-report-config]`).hidden = false;
    reportConfig = {
      exams: {},
      skills: {},
      staff: {},
      startDate: "",
      endDate: "",
    };
    reportConfigSaved = false;
    studentReports = [];
    await loadReportOptions(standardId);
    if (!isCurrentSelection()) return;
    const [saved, rows] = await Promise.all([
      request(
        `/api/pdf-generation/report-card/config?templateId=${encodeURIComponent(templateId)}&standardId=${standardId}`,
      ),
      request(
        `/api/pdf-generation/report-card/students?templateId=${encodeURIComponent(templateId)}&standardId=${standardId}`,
      ),
    ]);
    if (!isCurrentSelection()) return;
    let stored = saved?.config_data || saved?.configData;
    if (stored?.config) stored = {...stored, ...stored.config};
    if (stored) {
      reportConfig = {
        exams: Object.fromEntries(Object.entries(stored.exams || {}).map(([key, ids]) => [key, selectionIds(ids)])),
        skills: Object.fromEntries(Object.entries(stored.skills || {}).map(([key, ids]) => [key, selectionIds(ids)])),
        staff: stored.staff || Object.fromEntries([["principal", stored.principalId], ["classTeacher", stored.classTeacherId]].filter(([,id]) => id)),
        startDate: stored.startDate || stored.fromDate || "",
        endDate: stored.endDate || stored.toDate || "",
      };
      reportConfigSaved = true;
    }
    if (stored && !Object.keys(reportConfig.skills).length && Array.isArray(stored.skillIds)) {
      const firstGroup = reportGroups().skills[0];
      if (firstGroup) reportConfig.skills[firstGroup.key] = selectionIds(stored.skillIds);
    }
    // Resolve saved selections even when they are inactive or absent from the current catalogue.
    await Promise.all([
      ...selectionIds(Object.values(reportConfig.skills).flat()).filter(id => !availableSkills.some(row => Number(row.id) === id)).map(async id => {
        try { const skill = await request(`/api/skills/${id}`); if (skill?.id) availableSkills.push(skill); } catch (_) { /* Keep an explicit unavailable selection so it can be removed. */ }
      }),
    ]);
    if (!isCurrentSelection()) return;
    studentReports = Array.isArray(rows)
      ? rows.map((row) => ({
          ...row,
          isPublished: row.isPublished ?? row.is_published,
          isLocked: row.isLocked ?? row.is_locked,
        }))
      : [];
    const hasPublished = studentReports.some((row) => row.isPublished);
    $(`[data-report-config-state]`).textContent = hasPublished
      ? "Unpublish reports before editing this configuration."
      : reportConfigSaved
        ? "Configuration saved for this class."
        : "No saved configuration. Set options and save.";
    $(`[data-report-run-summary]`).textContent =
      `${studentReports.filter((row) => row.status === "COMPLETED").length} of ${studentReports.length} students have completed reports.`;
    const publishToggle = $("[data-report-publish-all]");
    if (publishToggle) {
      const completed = studentReports.filter((row) => row.status === "COMPLETED");
      publishToggle.checked = completed.length > 0 && completed.every((row) => row.isPublished);
      publishToggle.disabled = completed.length === 0;
    }
    const target = $("[data-report-target]");
    if (target) target.textContent = classNameFor(standardId);
    $("[data-report-config-dot]").hidden = !reportConfigSaved;
    $("[data-report-student-count]").textContent = students.length;
    $("[data-report-excel-tools]").hidden = !isExcelReportTemplate();
    $("[data-report-save-next]").disabled = hasPublished;
    renderReportConfiguration();
    renderStudents();
  }

  async function saveReportConfiguration() {
    const standardId = Number(classSelect.value);
    if (!standardId || !selectedTemplate)
      return setDialogError("Choose a class and template first.");
    if (studentReports.some(row => row.isPublished)) return setDialogError("Unpublish reports before changing configuration.");
    const groups = reportGroups();
    if (!isExcelReportTemplate() && groups.exams.length &&
        !Object.values(reportConfig.exams || {}).some(values => selectionIds(values).length))
      return setDialogError("Choose at least one exam before saving the report card configuration.");
    const missingExamIds = selectionIds(Object.values(reportConfig.exams || {}).flat())
      .filter(id => !availableExams.some(exam => Number(exam.id) === id));
    if (missingExamIds.length)
      return setDialogError(`Remove the ${missingExamIds.length} unavailable saved exam selection(s) before saving. Their exams have been deleted or are outside this class/year.`);
    for (const group of groups.exams)
      if (group.required && !(reportConfig.exams[group.key] || []).length)
        return setDialogError(`Choose at least one exam for ${group.label}.`);
    for (const group of groups.skills)
      if (group.required && !(reportConfig.skills[group.key] || []).length)
        return setDialogError(`Choose at least one skill for ${group.label}.`);
    for (const group of groups.staff)
      if (group.required && !reportConfig.staff[group.key])
        return setDialogError(`Choose ${group.label}.`);
    if (
      groups.attendance?.required &&
      (!reportConfig.startDate || !reportConfig.endDate)
    )
      return setDialogError("Choose an attendance date range.");
    if (
      reportConfig.startDate &&
      reportConfig.endDate &&
      reportConfig.startDate > reportConfig.endDate
    )
      return setDialogError(
        "Attendance start date must come before the end date.",
      );
    const config = {
      exams: reportConfig.exams,
      skills: reportConfig.skills,
      staff: reportConfig.staff,
      startDate: reportConfig.startDate || null,
      endDate: reportConfig.endDate || null,
    };
    try {
      await request("/api/pdf-generation/report-card/config", {
        method: "PUT",
        body: JSON.stringify({
          templateId: selectedTemplate.id,
          standardId,
          config,
        }),
      });
      reportConfigSaved = true;
      await loadReportSummary().catch(() => {});
      $(`[data-report-config-state]`).textContent =
        "Configuration saved for this class.";
      toast("Report card configuration saved.");
      $("[data-report-config-dot]").hidden = false;
      return true;
    } catch (error) {
      setDialogError(error.message);
      toast(error.message, true);
      return false;
    }
  }

  function reportPayload(studentId = null) {
    const payload = generationPayload(studentId, Number(classSelect.value));
    payload.exams = reportConfig.exams;
    payload.skillIds = [...new Set(Object.values(reportConfig.skills).flat())];
    payload.staff = reportConfig.staff;
    payload.config = {...payload.config, staff: reportConfig.staff};
    payload.classTeacherId = reportConfig.staff.classTeacher || null;
    payload.principalId = reportConfig.staff.principal || null;
    payload.startDate = reportConfig.startDate || null;
    payload.endDate = reportConfig.endDate || null;
    payload.fromDate = payload.startDate;
    payload.toDate = payload.endDate;
    return payload;
  }

  async function generateExcelReportStudent(studentId, standardId) {
    const file = $(`[data-marks-file]`).files?.[0];
    if (!file) throw new Error("Choose the filled report card workbook first.");
    const form = new FormData();
    form.append("file", file);
    form.append("templateId", selectedTemplate.id);
    form.append("templateType", "REPORT_CARD");
    form.append("standardId", standardId);
    form.append("studentId", studentId);
    form.append("staff", JSON.stringify(reportConfig.staff));
    if (reportConfig.staff.classTeacher)
      form.append("classTeacherId", reportConfig.staff.classTeacher);
    if (reportConfig.staff.principal)
      form.append("principalId", reportConfig.staff.principal);
    const response = await fetch("/api/pdf-generation/generate-single-server", {
      method: "POST",
      credentials: "same-origin",
      headers: { Accept: "application/json" },
      body: form,
    });
    const result = await response.json().catch(() => null);
    if (!response.ok || result?.success === false)
      throw new Error(
        result?.message || `Request failed (${response.status}).`,
      );
    return result.data ?? result;
  }

  async function loadDocumentState(standardId) {
    const templateId = selectedTemplate.id;
    const rows = await request(`/api/pdf-generation/documents/students?templateId=${encodeURIComponent(templateId)}&standardId=${standardId}`, { cache: "no-store" });
    if (Number(selectedTemplate?.id) !== Number(templateId) || Number(classSelect.value) !== Number(standardId)) return;
    studentReports = Array.isArray(rows) ? rows : [];
    renderStudents();
  }
  async function refreshDispatchState(standardId) {
    return generatePageMode ? loadDocumentState(standardId) : loadReportState(standardId);
  }
  async function generateOneDocument(studentId) {
    if (busy) return;
    const previewWindow = window.open("about:blank", "_blank");
    busy = true;
    renderStudents();
    try {
      const result = await request("/api/pdf-generation/generate-single-server", {
        method: "POST", body: JSON.stringify(generationPayload(studentId, Number(classSelect.value))),
      });
      await previewGeneratedPdf(result.public_url || result.file_path, previewWindow);
      await loadDocumentState(Number(classSelect.value));
      toast("Student document generated.");
    } catch (error) {
      previewWindow?.close();
      setDialogError(error.message);
      toast(error.message, true);
      try { await loadDocumentState(Number(classSelect.value)); } catch (_) { /* Keep the generation error visible. */ }
    } finally { busy = false; renderStudents(); }
  }
  async function generateOneReport(studentId) {
    if (generatePageMode) return generateOneDocument(studentId);
    if (!reportConfigSaved)
      return setDialogError("Save the report configuration first.");
    if (busy) return;
    if (studentReports.some(row => Number(row.studentId) === Number(studentId) && (row.isPublished || row.isLocked))) return setDialogError("Unpublish and unlock this report before regenerating.");
    const previewWindow = window.open("about:blank", "_blank");
    try {
      busy = true;
      renderReportDispatch();
      const result = isExcelReportTemplate() ? await generateExcelReportStudent(studentId, Number(classSelect.value)) : await request(
        "/api/pdf-generation/generate-single-server",
        { method: "POST", body: JSON.stringify(reportPayload(studentId)) },
      );
      const row = result?.data || result;
      toast("Student report card generated.");
      if (row.public_url || row.file_path)
        previewGeneratedPdf(row.public_url || row.file_path, previewWindow);
      else previewWindow?.close();
      await loadReportState(Number(classSelect.value));
    } catch (error) {
      previewWindow?.close();
      setDialogError(error.message);
      toast(error.message, true);
    } finally { busy = false; renderReportDispatch(); }
  }

  async function previewGeneratedPdf(key, previewWindow = null) {
    if (!key) return toast("PDF file URL is not available.", true);
    try {
      const response = await fetch("/api/pdf-generation/downloadsingleFile", {
        method: "POST",
        credentials: "same-origin",
        headers: {
          Accept: "application/pdf",
          "Content-Type": "application/json",
        },
        body: JSON.stringify({ key }),
      });
      if (!response.ok) throw new Error("Could not load this document PDF.");
      const url = URL.createObjectURL(await response.blob());
      if (previewWindow) previewWindow.location.href = url;
      else window.open(url, "_blank", "noopener");
      window.setTimeout(() => URL.revokeObjectURL(url), 60000);
    } catch (error) {
      previewWindow?.close();
      toast(error.message, true);
    }
  }

  async function setReportPublished(report, published) {
    if (!report?.studentId) return;
    try {
      await request(generatePageMode ? "/api/pdf-generation/documents/publish" : "/api/pdf-generation/report-card/publish", {
        method: "POST",
        body: JSON.stringify({
          templateId: selectedTemplate.id,
          standardId: Number(classSelect.value),
          studentId: report.studentId,
          published,
        }),
      });
      toast(published ? "Document published." : "Document unpublished.");
      await refreshDispatchState(Number(classSelect.value));
      if (generatePageMode) $("[data-generator-page-error]").hidden = true;
    } catch (error) {
      toast(error.message, true);
    }
  }
  async function setReportLock(report, locked) {
    if (!report?.id) return;
    try {
      await request("/api/pdf-generation/toggle-lock", {
        method: "POST",
        body: JSON.stringify({ id: report.id, is_locked: locked }),
      });
      toast(locked ? "Document locked." : "Document unlocked.");
      await refreshDispatchState(Number(classSelect.value));
      if (generatePageMode) $("[data-generator-page-error]").hidden = true;
    } catch (error) {
      toast(error.message, true);
    }
  }
  async function deleteReport(report) {
    if (!report?.id || !window.confirm("Delete this generated document?"))
      return;
    try {
      await request(`/api/pdf-generation/${report.id}`, { method: "DELETE" });
      toast("Document deleted.");
      await refreshDispatchState(Number(classSelect.value));
      if (generatePageMode) $("[data-generator-page-error]").hidden = true;
    } catch (error) {
      toast(error.message, true);
    }
  }
  function docConfig() {
    const form = generatePageMode ? $("[data-document-generation-workspace]") : document.querySelector("[data-generate-form]");
    const config = {};
    for (const name of ["purpose", "leavingReason", "conduct", "remarks"]) {
      const input = form.querySelector(`[name="${name}"]`);
      if (input && !input.closest("[hidden]")) config[name] = input.value;
    }
    return config;
  }

  function downloadUrl(url, filename) {
    if (!url)
      throw new Error("The generated document did not include a download URL.");
    if (url.startsWith("data:application/pdf")) {
      const link = document.createElement("a");
      link.href = url;
      link.download = filename || "document.pdf";
      link.click();
      return;
    }
    const link = document.createElement("a");
    link.href = url;
    link.download = filename || "document.pdf";
    link.target = "_blank";
    link.rel = "noopener";
    link.click();
  }

  function generationPayload(studentId, standardId) {
    const type = selectedTemplate.type;
    const typeFolder =
      {
        REPORT_CARD: "report-cards",
        ID_CARD: "id_card",
        LC: "lc",
        BF: "BF",
        CERTIFICATE: "certificate",
      }[type] || type.toLowerCase();
    const title = String(selectedTemplate.title || "").replace(/\.html$/i, "");
    return {
      templateId: selectedTemplate.id,
      templateType: type,
      templateName: `${typeFolder}/${title}`,
      studentId,
      standardId,
      config: docConfig(),
    };
  }

  async function generateSelected(requestedIds) {
    if (busy) return;
    const standardId = Number(classSelect.value);
    const ids = (Array.isArray(requestedIds) ? requestedIds : [...selectedStudentIds]).filter(id => !studentReports.some(row => Number(row.studentId) === id && (row.isPublished || row.isLocked)));
    if (!standardId) return setDialogError("Choose a class first.");
    if (!ids.length) return setDialogError("Select at least one unpublished, unlocked student document.");
    const button = $("[data-generate-submit]");
    button.disabled = true;
    busy = true;
    if (generatePageMode) renderStudents();
    try {
      if (selectedTemplate.type === "REPORT_CARD" && !reportConfigSaved) {
        if (!(await saveReportConfiguration())) return;
      }
      let generatedCount = 0;
      for (const studentId of ids) {
        const result =
          selectedTemplate.type === "REPORT_CARD" && isExcelReportTemplate()
            ? await generateExcelReportStudent(studentId, standardId)
            : await request("/api/pdf-generation/generate-single-server", {
                method: "POST",
                body: JSON.stringify(
                  selectedTemplate.type === "REPORT_CARD"
                    ? reportPayload(studentId)
                    : generationPayload(studentId, standardId),
                ),
              });
        const document = result?.document || result;
        generatedCount++;
        if (generatePageMode) {
          const progress = $("[data-generator-progress]");
          progress.hidden = false;
          progress.textContent = `Generated ${generatedCount} of ${ids.length} documents…`;
        }
        if (ids.length === 1)
          downloadUrl(
            document.public_url || document.file_path,
            document.filename || `${titleFor(selectedTemplate)}.pdf`,
          );
      }
      if (!reportWorkspaceMode && !generatePageMode) generateDialog.close();
      toast(
        `${generatedCount} ${generatedCount === 1 ? "document" : "documents"} generated successfully.`,
      );
      if (selectedTemplate.type === "REPORT_CARD")
        await loadReportState(standardId);
      if (generatedMode) loadGenerated();
    } catch (error) {
      setDialogError(error.message);
      toast(error.message, true);
    } finally {
      button.disabled = false;
      busy = false;
      if (generatePageMode) {
        $("[data-generator-progress]").hidden = true;
        try { await loadDocumentState(standardId); } catch (error) { setDialogError(error.message); }
        renderStudents();
      }
    }
  }

  async function downloadCombined() {
    const ids = generatePageMode
      ? studentReports.filter(row => row.status === "COMPLETED" && (!selectedStudentIds.size || selectedStudentIds.has(Number(row.studentId)))).map(row => Number(row.studentId))
      : [...selectedStudentIds];
    if (!classSelect.value) return setDialogError("Choose a class first.");
    if (!ids.length && selectedTemplate?.type !== "REPORT_CARD")
      return setDialogError("Select at least one student.");
    const button = $(reportWorkspaceMode ? "[data-report-download-all]" : "[data-download-combined]");
    button.disabled = true;
    try {
      if (selectedTemplate.type === "REPORT_CARD") {
        const response = await fetch(
          "/api/pdf-generation/report-card/download-combined",
          {
            method: "POST",
            credentials: "same-origin",
            headers: {
              Accept: "application/pdf",
              "Content-Type": "application/json",
            },
            body: JSON.stringify({
              templateId: selectedTemplate.id,
              standardId: Number(classSelect.value),
            }),
          },
        );
        if (!response.ok) {
          const data = await response.json().catch(() => null);
          throw new Error(
            data?.message ||
              "Generate student reports before downloading the combined PDF.",
          );
        }
        const url = URL.createObjectURL(await response.blob());
        const anchor = document.createElement("a");
        anchor.href = url;
        anchor.download = `report_cards_class_${classSelect.value}.pdf`;
        anchor.click();
        URL.revokeObjectURL(url);
        toast("Combined report card PDF downloaded.");
        return;
      }
      if (selectedTemplate.type === "ID_CARD" && !generatePageMode) {
        for (const studentId of ids) {
          const result = await request(
            "/api/pdf-generation/generate-single-server",
            {
              method: "POST",
              body: JSON.stringify(
                generationPayload(studentId, Number(classSelect.value)),
              ),
            },
          );
          downloadUrl(
            result.public_url || result.file_path,
            `${titleFor(selectedTemplate)}-${studentId}.pdf`,
          );
        }
        toast(
          `${ids.length} ID card PDF${ids.length === 1 ? "" : "s"} downloaded.`,
        );
        if (!generatePageMode) generateDialog.close();
        return;
      }
      // The server combines completed records. Generate missing documents first.
      if (!generatePageMode) for (const studentId of ids)
        await request("/api/pdf-generation/generate-single-server", {
          method: "POST",
          body: JSON.stringify(
            generationPayload(studentId, Number(classSelect.value)),
          ),
        });
      const response = await fetch(
        "/api/pdf-generation/documents/download-combined",
        {
          method: "POST",
          credentials: "same-origin",
          headers: {
            Accept: "application/pdf",
            "Content-Type": "application/json",
          },
          body: JSON.stringify({
            templateType: selectedTemplate.type,
            templateId: selectedTemplate.id,
            standardId: Number(classSelect.value),
            studentIds: ids,
          }),
        },
      );
      if (!response.ok) {
        const result = await response.json().catch(() => null);
        throw new Error(
          result?.message || "Could not combine the selected documents.",
        );
      }
      const blob = await response.blob();
      const url = URL.createObjectURL(blob);
      const anchor = document.createElement("a");
      anchor.href = url;
      anchor.download = `${selectedTemplate.type.toLowerCase()}_class_${classSelect.value}.pdf`;
      anchor.click();
      URL.revokeObjectURL(url);
      toast("Combined PDF downloaded.");
      if (!generatePageMode) generateDialog.close();
    } catch (error) {
      setDialogError(error.message);
      toast(error.message, true);
    } finally {
      button.disabled = false;
    }
  }

  async function generateWholeClass() {
    if (generatePageMode) return generateSelected(students.map(student => Number(student.id)));
    const standardId = Number(classSelect.value);
    if (!standardId) return setDialogError("Choose a class first.");
    const button = $(reportWorkspaceMode ? "[data-report-generate-all]" : "[data-generate-class-all]");
    button.disabled = true;
    try {
      if (selectedTemplate.type === "REPORT_CARD" && !reportConfigSaved) {
        if (!(await saveReportConfiguration())) return;
      }
      const payload =
        selectedTemplate.type === "REPORT_CARD"
          ? reportPayload(null)
          : generationPayload(null, standardId);
      const started = await request(
        "/api/pdf-generation/bulk/generate-by-provider",
        { method: "POST", body: JSON.stringify(payload) },
      );
      if (!reportWorkspaceMode && !generatePageMode) generateDialog.close();
      toast(
        `Started document generation for ${started.totalStudents || "the"} students.`,
      );
      if (started.bulkRequestId) {
        const progressBox = $(generatePageMode ? "[data-generator-progress]" : "[data-report-progress]");
        progressBox.hidden = false;
        progressBox.textContent = `Generation started for ${started.totalStudents || "the class"} students…`;
        for (let attempt = 0; attempt < 30; attempt++) {
          await new Promise((resolve) => window.setTimeout(resolve, 1000));
          const progress = await request(
            `/api/pdf-generation/bulk/status/${encodeURIComponent(started.bulkRequestId)}`,
          ).catch(() => null);
          if (
            progress &&
            ["COMPLETED", "FAILED"].includes(
              String(progress.status).toUpperCase(),
            )
          ) {
            progressBox.textContent = `${progress.completed || 0} of ${progress.total || started.totalStudents || 0} completed · ${progress.failed || 0} failed.`;
            toast(
              progress.status === "COMPLETED"
                ? "Class document generation completed."
                : `${progress.failed || 0} document(s) failed to generate.`,
              progress.status !== "COMPLETED",
            );
            if (generatedMode) loadGenerated();
            if (selectedTemplate?.type === "REPORT_CARD") {
              await loadReportState(standardId);
              renderStudents();
            }
            break;
          }
          if (progress)
            progressBox.textContent = `${progress.completed || 0} of ${progress.total || started.totalStudents || 0} completed · ${progress.failed || 0} failed.`;
        }
      }
    } catch (error) {
      setDialogError(error.message);
      toast(error.message, true);
    } finally {
      button.disabled = false;
    }
  }

  async function downloadMarksTemplate() {
    const standardId = Number(classSelect.value);
    if (!standardId) return setDialogError("Choose a class first.");
    try {
      const response = await fetch(
        `/api/pdf-generation/report-card-excel/template?standardId=${standardId}`,
        {
          credentials: "same-origin",
          headers: {
            Accept:
              "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
          },
        },
      );
      if (!response.ok) {
        const result = await response.json().catch(() => null);
        throw new Error(
          result?.message || "Could not download the marks sheet.",
        );
      }
      const url = URL.createObjectURL(await response.blob());
      const anchor = document.createElement("a");
      anchor.href = url;
      anchor.download = `marks_class_${standardId}.xlsx`;
      anchor.click();
      URL.revokeObjectURL(url);
    } catch (error) {
      setDialogError(error.message);
      toast(error.message, true);
    }
  }

  async function generateFromMarksSheet() {
    const file = $("[data-marks-file]").files?.[0];
    const standardId = Number(classSelect.value);
    if (!standardId) return setDialogError("Choose a class first.");
    if (!file) return setDialogError("Choose a filled Excel workbook first.");
    if (!reportConfigSaved && !(await saveReportConfiguration())) return;
    const form = new FormData();
    form.append("file", file);
    form.append("staff", JSON.stringify(reportConfig.staff));
    const query = new URLSearchParams({
      templateId: selectedTemplate.id,
      templateType: "REPORT_CARD",
      standardId,
    });
    const button = $("[data-upload-marks]");
    button.disabled = true;
    try {
      const response = await fetch(
        `/api/pdf-generation/bulk/generate-from-excel?${query}`,
        {
          method: "POST",
          credentials: "same-origin",
          headers: { Accept: "application/json" },
          body: form,
        },
      );
      const result = await response.json().catch(() => null);
      if (!response.ok || result?.success === false)
        throw new Error(
          result?.message || `Request failed (${response.status}).`,
        );
      generateDialog.close();
      toast(result?.message || "Report card generation started.");
      if (generatedMode) loadGenerated();
      const job = result?.data || result;
      if (job.bulkRequestId) {
        $(`[data-report-progress]`).hidden = false;
        $(`[data-report-progress]`).textContent =
          "Generating report cards from the uploaded marks sheet…";
        for (let attempt = 0; attempt < 40; attempt++) {
          await new Promise((resolve) => window.setTimeout(resolve, 2500));
          const progress = await request(
            `/api/pdf-generation/bulk/status/${encodeURIComponent(job.bulkRequestId)}`,
          ).catch(() => null);
          if (
            progress &&
            ["COMPLETED", "FAILED"].includes(
              String(progress.status).toUpperCase(),
            )
          ) {
            $(`[data-report-progress]`).textContent =
              `${progress.completed || 0} report cards completed · ${progress.failed || 0} failed.`;
            await loadReportState(standardId);
            renderStudents();
            break;
          }
        }
      }
    } catch (error) {
      setDialogError(error.message);
      toast(error.message, true);
      button.disabled = false;
    }
  }

  async function loadGenerated() {
    const body = $("[data-generated-body]");
    body.innerHTML =
      '<tr><td colspan="6">Loading generated documents…</td></tr>';
    try {
      const result = await request(
        "/api/pdf-generation/organization/documents",
      );
      generated = Array.isArray(result) ? result : [];
      renderGenerated();
    } catch (error) {
      body.innerHTML = `<tr><td colspan="6">${escapeHtml(error.message)}</td></tr>`;
    }
  }

  function filteredGenerated() {
    const query = ($("[data-generated-search]").value || "")
      .toLowerCase()
      .trim();
    const type = $("[data-generated-type]").value;
    return generated.filter(
      (item) =>
        (!type || item.template_type === type) &&
        (!query ||
          [item.filename, titleFor(item), item.template_type, item.status]
            .join(" ")
            .toLowerCase()
            .includes(query)),
    );
  }
  function renderGenerated() {
    const body = $("[data-generated-body]");
    body.replaceChildren();
    const rows = filteredGenerated();
    rows.forEach((item) => {
      const tr = document.createElement("tr");
      tr.innerHTML = `<td><input type="checkbox" data-select-document="${escapeHtml(item.id)}" aria-label="Select document"></td><td><span class="generated-name">${escapeHtml(item.filename || `${typeNames[item.template_type] || "Document"} PDF`)}</span><span class="generated-meta">${escapeHtml(item.bulk ? `${item.bulk_count || 1} documents in batch` : `Document #${item.id}`)}</span></td><td>${escapeHtml(typeNames[item.template_type] || item.template_type || "Document")}</td><td><span class="status-pill ${escapeHtml(String(item.status || "").toLowerCase())}">${escapeHtml(item.status || "COMPLETED")}</span></td><td>${escapeHtml(item.created_at ? new Date(item.created_at).toLocaleString() : "—")}</td><td><div class="generated-actions"><button type="button" data-download>Download</button>${item.template_type === "REPORT_CARD" ? `<button type="button" data-publish>${item.is_published ? "Unpublish" : "Publish"}</button>` : ""}<button type="button" data-lock>${item.is_locked ? "Unlock" : "Lock"}</button><button type="button" data-delete>Delete</button></div></td>`;
      tr.querySelector("[data-download]").addEventListener("click", () => {
        try {
          downloadUrl(item.public_url || item.file_path, item.filename);
        } catch (error) {
          toast(error.message, true);
        }
      });
      tr.querySelector("[data-lock]").addEventListener(
        "click",
        async (event) => {
          const button = event.currentTarget;
          button.disabled = true;
          try {
            await request(`/api/pdf-generation/${item.id}/lock`, {
              method: "PUT",
              body: JSON.stringify({ is_locked: !item.is_locked }),
            });
            item.is_locked = !item.is_locked;
            renderGenerated();
            toast(item.is_locked ? "Document locked." : "Document unlocked.");
          } catch (error) {
            toast(error.message, true);
            button.disabled = false;
          }
        },
      );
      tr.querySelector("[data-publish]")?.addEventListener(
        "click",
        async (event) => {
          const button = event.currentTarget;
          button.disabled = true;
          try {
            const payload = item.request_payload || {};
            await request("/api/pdf-generation/report-card/publish", {
              method: "POST",
              body: JSON.stringify({
                templateId: item.template_id,
                standardId: payload.standardId || payload.standard_id,
                studentId: item.reference_id,
                published: !item.is_published,
              }),
            });
            item.is_published = !item.is_published;
            renderGenerated();
            toast(
              item.is_published
                ? "Report card published."
                : "Report card unpublished.",
            );
          } catch (error) {
            toast(error.message, true);
            button.disabled = false;
          }
        },
      );
      tr.querySelector("[data-delete]").addEventListener("click", async () => {
        if (!window.confirm(`Delete ${item.filename || "this document"}?`))
          return;
        try {
          await request(`/api/pdf-generation/${item.id}`, { method: "DELETE" });
          generated = generated.filter((row) => row.id !== item.id);
          renderGenerated();
          toast("Generated document deleted.");
        } catch (error) {
          toast(error.message, true);
        }
      });
      body.append(tr);
    });
    $("[data-generated-empty]").hidden = rows.length > 0;
    $("[data-generated-select-all]").checked =
      rows.length > 0 &&
      rows.every(
        (item) =>
          body.querySelector(`[data-select-document="${item.id}"]`)?.checked,
      );
    updateBulkButtons();
  }
  function selectedGeneratedIds() {
    return [...document.querySelectorAll("[data-select-document]:checked")].map(
      (input) => Number(input.dataset.selectDocument),
    );
  }
  function updateBulkButtons() {
    const count = selectedGeneratedIds().length;
    $("[data-generated-download-selected]").disabled = count === 0;
    $("[data-generated-delete-selected]").disabled = count === 0;
  }
  async function downloadGeneratedSelection() {
    const selected = generated.filter((item) =>
      selectedGeneratedIds().includes(item.id),
    );
    const selectedBulkIds = [
      ...new Set(selected.map((item) => item.bulk_request_id).filter(Boolean)),
    ];
    const bulkId =
      selectedBulkIds.length === 1 &&
      selected.every((item) => item.bulk_request_id === selectedBulkIds[0])
        ? selectedBulkIds[0]
        : null;
    try {
      if (bulkId) {
        const response = await fetch("/api/pdf-generation/downloadBulkFile", {
          method: "POST",
          credentials: "same-origin",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ bulkRequestId: bulkId }),
        });
        if (!response.ok) throw new Error("Could not download this batch.");
        const url = URL.createObjectURL(await response.blob());
        const link = document.createElement("a");
        link.href = url;
        link.download = "documents.zip";
        link.click();
        URL.revokeObjectURL(url);
      } else if (selected.length === 1)
        downloadUrl(
          selected[0].public_url || selected[0].file_path,
          selected[0].filename,
        );
      else if (selected[0]?.template_type === "REPORT_CARD") {
        const standardId =
          selected[0].request_payload?.standardId ||
          selected[0].request_payload?.standard_id;
        if (
          !standardId ||
          selected.some(
            (item) =>
              Number(
                item.request_payload?.standardId ||
                  item.request_payload?.standard_id,
              ) !== Number(standardId),
          )
        )
          throw new Error(
            "Select report cards from one class to combine them.",
          );
        const response = await fetch(
          "/api/pdf-generation/report-card/download-combined",
          {
            method: "POST",
            credentials: "same-origin",
            headers: {
              Accept: "application/pdf",
              "Content-Type": "application/json",
            },
            body: JSON.stringify({
              templateId: selected[0].template_id,
              standardId,
            }),
          },
        );
        if (!response.ok) {
          const data = await response.json().catch(() => null);
          throw new Error(
            data?.message || "Could not combine these report cards.",
          );
        }
        const url = URL.createObjectURL(await response.blob());
        const link = document.createElement("a");
        link.href = url;
        link.download = `report_cards_class_${standardId}.pdf`;
        link.click();
        URL.revokeObjectURL(url);
      } else {
        const types = new Set(selected.map((item) => item.template_type));
        if (types.size !== 1)
          throw new Error("Select documents of one type to combine them.");
        const response = await fetch(
          "/api/pdf-generation/documents/download-combined",
          {
            method: "POST",
            credentials: "same-origin",
            headers: {
              Accept: "application/pdf",
              "Content-Type": "application/json",
            },
            body: JSON.stringify({
              templateType: selected[0].template_type,
              templateId: selected[0].template_id,
              studentIds: selected.map((item) => item.reference_id),
            }),
          },
        );
        if (!response.ok) {
          const data = await response.json().catch(() => null);
          throw new Error(
            data?.message || "Could not combine these documents.",
          );
        }
        const url = URL.createObjectURL(await response.blob());
        const link = document.createElement("a");
        link.href = url;
        link.download = "selected_documents.pdf";
        link.click();
        URL.revokeObjectURL(url);
      }
    } catch (error) {
      toast(error.message, true);
    }
  }
  async function deleteGeneratedSelection() {
    const ids = selectedGeneratedIds();
    if (
      !ids.length ||
      !window.confirm(`Delete ${ids.length} selected generated document(s)?`)
    )
      return;
    try {
      await request("/api/pdf-generation/bulk-delete", {
        method: "POST",
        body: JSON.stringify({ ids }),
      });
      generated = generated.filter((item) => !ids.includes(item.id));
      renderGenerated();
      toast("Selected generated documents deleted.");
    } catch (error) {
      toast(error.message, true);
    }
  }

  document.querySelectorAll("[data-document-type]").forEach((link) => {
    if (link.dataset.documentType === typeFromPath)
      link.classList.add("active");
  });
  document
    .querySelector('[data-document-tab="generated"]')
    ?.classList.toggle("active", generatedMode);
  document
    .querySelector('[data-document-tab="templates"]')
    ?.classList.toggle("active", !generatedMode && !typeFromPath);
  $("[data-doc-title]").textContent = generatedMode
    ? "Generated documents"
    : typeNames[typeFromPath]
      ? `${typeNames[typeFromPath]} templates`
      : "Document templates";
  $("[data-doc-subtitle]").textContent = generatedMode
    ? "Download, lock, or remove previously generated files."
    : "Browse templates, choose students, and generate ready to download PDFs.";
  if (!reportWorkspaceMode && !generatePageMode && !generatedMode && typeFromPath) {
    root.classList.add("template-list-mode");
    document.querySelector(".documents-heading").hidden = true;
    statsHost.hidden = true;
    const category = $("[data-document-category]");
    category.hidden = false;
    const categoryName = typeFromPath === "REPORT_CARD" ? "Student report card" : typeNames[typeFromPath] || "Document";
    category.textContent = `CATEGORY: ${categoryName.toUpperCase()}`;
    $("[data-document-search]").placeholder = `Search ${typeNames[typeFromPath]?.toLowerCase() || "document"} templates…`;
  }
  if (generatePageMode) {
    root.classList.add("document-generator-page-mode");
    document.querySelector(".documents-heading").hidden = true;
    statsHost.hidden = true;
    toolbar.hidden = true;
    grid.hidden = true;
    generatedSection.hidden = true;
    $("[data-document-generation-workspace]").hidden = false;
    loadGeneratorPage();
  } else if (reportWorkspaceMode) {
    root.classList.add("report-workspace-mode");
    $("[data-doc-heading]")?.setAttribute("hidden", "");
    document.querySelector(".documents-heading").hidden = true;
    statsHost.hidden = true;
    toolbar.hidden = true;
    grid.hidden = true;
    generatedSection.hidden = true;
    $("[data-report-workspace]").hidden = false;
    loadReportWorkspace().catch((error) => showStatus(error.message, true));
  } else if (generatedMode) {
    toolbar.hidden = true;
    grid.hidden = true;
    generatedSection.hidden = false;
    statsHost.hidden = true;
    loadGenerated();
  } else loadTemplates();

  $("[data-document-search]")?.addEventListener("input", renderTemplates);
  $("[data-document-favorites]")?.addEventListener("change", renderTemplates);
  $("[data-doc-refresh]")?.addEventListener(
    "click",
    generatedMode ? loadGenerated : loadTemplates,
  );
  $("[data-generator-edit-config]")?.addEventListener("click", () => setGeneratorStep("configuration"));
  $("[data-generator-publish-all]")?.addEventListener("change", async (event) => {
    const published = event.target.checked;
    busy = true;
    renderStudents();
    try {
      await request("/api/pdf-generation/documents/publish", { method: "POST", body: JSON.stringify({ templateId: selectedTemplate.id, standardId: Number(classSelect.value), published }) });
      await loadDocumentState(Number(classSelect.value));
      toast(published ? "Documents published." : "Documents unpublished.");
    } catch (error) { toast(error.message, true); }
    finally { busy = false; renderStudents(); }
  });
  classSelect.addEventListener("change", loadStudents);
  $("[data-document-generation-steps]").addEventListener("click", (event) => {
    const button = event.target.closest("[data-document-generation-step]");
    if (!button) return;
    const step = button.dataset.documentGenerationStep;
    if (step === "students" && !classSelect.value) {
      setDialogError("Choose a class before continuing to students.");
      return;
    }
    setGeneratorStep(step);
  });
  generatorBack.addEventListener("click", () => {
    setGeneratorStep(generatorStep === "students" ? "configuration" : "summary");
  });
  generatorNext.addEventListener("click", () => {
    if (generatorStep === "summary") {
      setGeneratorStep("configuration");
      return;
    }
    if (!classSelect.value) {
      setDialogError("Choose a class before continuing to students.");
      return;
    }
    setGeneratorStep("students");
  });
  $("[data-generate-search]").addEventListener("input", renderStudents);
  $("[data-student-select-all]").addEventListener("click", () => {
    const rows = filteredStudents();
    const allSelected = rows.every((item) =>
      selectedStudentIds.has(Number(item.id)),
    );
    rows.forEach((item) =>
      allSelected
        ? selectedStudentIds.delete(Number(item.id))
        : selectedStudentIds.add(Number(item.id)),
    );
    renderStudents();
  });
  $("[data-generate-submit]").addEventListener("click", generateSelected);
  root.querySelectorAll("[data-report-step-button]").forEach((button) => button.addEventListener("click", () => {
    const step = button.dataset.reportStepButton;
    if (step === "students" && !reportConfigSaved) return toast("Save the report configuration first.", true);
    setReportStep(step);
  }));
  $("[data-report-new]").addEventListener("click", startNewReport);
  $("[data-report-summary-class]").addEventListener("change", renderReportSummary);
  $("[data-report-summary-search]").addEventListener("input", renderReportSummary);
  $("[data-report-template-select]").addEventListener("change", async (event) => {
    selectedTemplate = templates.find((item) => Number(item.id) === Number(event.target.value)) || null;
    const url = new URL(window.location.href);
    if (selectedTemplate) url.searchParams.set('templateId', selectedTemplate.id);
    else url.searchParams.delete('templateId');
    history.replaceState({}, '', url);
    classSelect.value = '';
    $("[data-report-class-select]").value = '';
    $("[data-report-class-select]").dispatchEvent(new Event('ellifo:sync'));
    students = [];
    selectedStudentIds.clear();
    renderReportSummary();
    renderStudents();
    reportConfigSaved = false;
    studentReports = [];
    reportConfig = { exams: {}, skills: {}, staff: {}, startDate: "", endDate: "" };
    $("[data-report-config]").hidden = !selectedTemplate || !classSelect.value;
    if (selectedTemplate && classSelect.value) await loadStudents();
  });
  $("[data-report-class-select]").addEventListener("change", async (event) => {
    classSelect.value = event.target.value;
    selectedStudentIds.clear();
    if (selectedTemplate && classSelect.value) await loadStudents();
    else renderStudents();
    setReportStep("configuration");
  });
  $("[data-report-student-search]").addEventListener("input", renderStudents);
  $("[data-report-save-next]").addEventListener("click", async () => {
    if (!selectedTemplate || !classSelect.value) return setDialogError("Choose a report template and class first.");
    if (await saveReportConfiguration()) setReportStep("students");
  });
  $("[data-report-edit-config]").addEventListener("click", () => setReportStep("configuration"));
  $("[data-report-revert]").addEventListener("click", async () => {
    if (selectedTemplate && classSelect.value) await loadReportState(Number(classSelect.value));
    else await startNewReport();
    setReportStep("summary");
  });
  $("[data-report-generate-all]").addEventListener("click", generateWholeClass);
  $("[data-report-download-all]").addEventListener("click", downloadCombined);
  $("[data-report-publish-all]").addEventListener("change", async (event) => {
    const completed = studentReports.filter((item) => item.status === "COMPLETED");
    try {
      await request("/api/pdf-generation/report-card/publish", {
        method: "POST",
        body: JSON.stringify({ templateId: selectedTemplate.id, standardId: Number(classSelect.value), published: event.target.checked }),
      });
      toast(event.target.checked ? "Class report cards published." : "Class report cards unpublished.");
      await loadReportState(Number(classSelect.value));
    } catch (error) {
      event.target.checked = completed.length > 0 && completed.every((item) => item.isPublished);
      toast(error.message, true);
    }
  });
  $("[data-generate-class-all]").addEventListener("click", generateWholeClass);
  $("[data-download-marks-template]").addEventListener(
    "click",
    downloadMarksTemplate,
  );
  $("[data-marks-file]").addEventListener("change", (event) => {
    $("[data-upload-marks]").disabled = !event.target.files?.length;
  });
  $("[data-upload-marks]").addEventListener("click", generateFromMarksSheet);
  $("[data-download-combined]").addEventListener("click", downloadCombined);
  document
    .querySelectorAll("[data-dialog-close], [data-dialog-cancel]")
    .forEach((button) =>
      button.addEventListener("click", () => generateDialog.close()),
    );
  document
    .querySelectorAll("[data-preview-close]")
    .forEach((button) =>
      button.addEventListener("click", () => previewDialog.close()),
    );
  $("[data-preview-generate]").addEventListener("click", () => {
    const template = selectedTemplate;
    previewDialog.close();
    if (template?.type === "REPORT_CARD")
      window.ellifoNavigate(`/templates/report-cards/lms-generation?templateId=${encodeURIComponent(template.id)}`);
    else openGenerator(template);
  });
  $("[data-generated-search]")?.addEventListener("input", renderGenerated);
  $("[data-generated-type]")?.addEventListener("change", renderGenerated);
  $("[data-generated-body]")?.addEventListener("change", updateBulkButtons);
  $("[data-generated-select-all]")?.addEventListener("change", (event) => {
    document.querySelectorAll("[data-select-document]").forEach((item) => {
      item.checked = event.target.checked;
    });
    updateBulkButtons();
  });
  $("[data-generated-download-selected]")?.addEventListener(
    "click",
    downloadGeneratedSelection,
  );
  $("[data-generated-delete-selected]")?.addEventListener(
    "click",
    deleteGeneratedSelection,
  );
  document.querySelectorAll("dialog").forEach((dialog) =>
    dialog.addEventListener("click", (event) => {
      if (event.target === dialog) dialog.close();
    }),
  );
})();
