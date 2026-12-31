(() => {
  const page = document.querySelector("[data-api-path]");
  if (!page) return;
  const loading = page.querySelector("[data-module-loading]");
  const empty = page.querySelector("[data-module-empty]"),
    feedback = page.querySelector("[data-module-feedback]");
  const dialog = document.querySelector("[data-module-dialog]");
  const form = dialog?.querySelector("[data-module-form]");
  const view = page.querySelector("[data-module-data-view]");
  if (!form || !view) return;
  view.replaceChildren(form);
  view.hidden = false;
  form.removeAttribute("method");
  form.classList.add("fee-assignment-form");
  form.querySelector(":scope > header")?.remove();
  dialog?.remove();
  document.querySelector("[data-module-details-dialog]")?.remove();
  empty.hidden = true;
  const stepGrid = form.querySelector(".fee-assignment-step-grid");
  const academicYearLabel = document.createElement("label");
  academicYearLabel.className = "module-form-field";
  academicYearLabel.innerHTML = '<span>Academic year <b>*</b></span><select name="academic_year_id" data-fee-academic-year required><option value="">Select academic year</option></select>';
  stepGrid?.insertBefore(academicYearLabel, stepGrid.children[1] || null);
  const feeSelect = form.querySelector("[data-fee-structure]"),
    studentOptions = form.querySelector("[data-fee-student-options]");
  const academicYearSelect = form.querySelector("[data-fee-academic-year]");
  const search = form.querySelector("[data-fee-student-search]"),
    count = form.querySelector("[data-fee-selection-count]");
  const classFilter = form.querySelector("[data-fee-student-class]");
  feeSelect.multiple = false;
  feeSelect.size = 1;
  form.querySelector("[data-fee-select-all]")?.closest(".fee-selection-actions")?.remove();
  let students = [],
    feeStructures = [],
    academicYears = [],
    standards = [],
    selected = new Set();
  const money = (value) =>
    new Intl.NumberFormat("en-IN", {
      style: "currency",
      currency: "INR",
      maximumFractionDigits: 0,
    }).format(Number(value) || 0);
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
        ...(options.body ? { "Content-Type": "application/json" } : {}),
      },
      ...options,
    });
    const result = await response.json().catch(() => null);
    if (!response.ok || result == null || result?.success === false)
      throw new Error(
        result?.message || `Request failed (${response.status}).`,
      );
    return result?.data ?? result;
  }
  function notify(message, error = false) {
    if (window.showToast) {
      window.showToast(message, error ? "error" : "success");
    } else {
      feedback.textContent = message;
      feedback.classList.toggle("error", error);
      feedback.hidden = false;
    }
  }
  function studentName(student) {
    return (
      [student.first_name, student.middle_name, student.last_name]
        .filter(Boolean)
        .join(" ") || `Student ${student.id}`
    );
  }
  function updateSelectionCount() {
    count.textContent = `${selected.size} selected`;
    const save = form.querySelector("[data-module-dialog-save]");
    if (save) save.textContent = `Assign fees to ${selected.size} student${selected.size === 1 ? "" : "s"}`;
  }
  function renderStudentOptions() {
    const query = search.value.trim().toLowerCase();
    const matches = students.filter((student) => {
      return (
        [
          studentName(student),
          student.class_name,
          student.section,
          student.roll_number,
        ]
          .join(" ")
          .toLowerCase()
          .includes(query)
      );
    });
    if (!matches.length) {
      studentOptions.innerHTML = `<p class="fee-student-loading">${students.length ? "No students match this search." : "No students are available."}</p>`;
      updateSelectionCount();
      return;
    }
    studentOptions.innerHTML = matches
      .map((student) => {
        const id = String(student.id);
        const name = studentName(student);
        const className =
          [student.class_name, student.section].filter(Boolean).join(" - ") ||
          "Class not assigned";
        return `<label class="fee-student-option"><input type="checkbox" value="${escapeHtml(id)}" ${selected.has(id) ? "checked" : ""}><span class="fee-student-avatar">${escapeHtml(
          name
            .trim()
            .split(/\s+/)
            .slice(0, 2)
            .map((part) => part[0])
            .join("")
            .toUpperCase(),
        )}</span><span class="fee-student-copy"><b>${escapeHtml(name)}</b><small>${escapeHtml(className)}${student.roll_number ? ` · Roll ${escapeHtml(student.roll_number)}` : ""}</small></span><span class="fee-student-check" aria-hidden="true">âœ“</span></label>`;
      })
      .join("");
    studentOptions
      .querySelectorAll('input[type="checkbox"]')
      .forEach((checkbox) =>
        checkbox.addEventListener("change", () => {
          if (checkbox.checked) selected.add(checkbox.value);
          else selected.delete(checkbox.value);
          updateSelectionCount();
        }),
      );
    updateSelectionCount();
  }
  async function loadChoices() {
    loading.hidden = false;
    const [structuresResult, yearsResult, currentYearResult, standardsResult] = await Promise.allSettled([
      request("/api/fee/structure"),
      request("/api/academic-years/list"),
      request("/api/academic-years/current/me"),
      request("/api/standards/list"),
    ]);
    if (structuresResult.status === "rejected") throw structuresResult.reason;
    feeStructures = Array.isArray(structuresResult.value) ? structuresResult.value : [];
    feeSelect.replaceChildren(new Option("Select fee template", ""));
    feeStructures.filter((fee) => fee.is_active !== false).forEach((fee) => {
      feeSelect.add(new Option(`${fee.fee_name} · ${money(fee.amount)}`, fee.id));
    });
    if (yearsResult.status === "fulfilled") {
      academicYears = Array.isArray(yearsResult.value) ? yearsResult.value : [];
      academicYearSelect.replaceChildren(new Option("Select academic year", ""));
      academicYears.forEach((year) => academicYearSelect.add(new Option(year.name || year.year_name || `Year ${year.id}`, year.id)));
      const currentYear = currentYearResult.status === "fulfilled" ? currentYearResult.value : null;
      const currentId = currentYear?.id ?? currentYear?.academic_year_id;
      if (currentId != null) academicYearSelect.value = String(currentId);
      else {
        const markedCurrent = academicYears.find((year) => year.is_current || year.isCurrent || year.current);
        if (markedCurrent) academicYearSelect.value = String(markedCurrent.id);
      }
    }
    if (standardsResult.status === "fulfilled") {
      const result = standardsResult.value;
      standards = Array.isArray(result) ? result : result?.items || result?.content || result?.records || [];
      classFilter.replaceChildren(new Option(standards.length ? "Select standard" : "No standards available", ""));
      standards.forEach((standard) => classFilter.add(new Option(
        standard.display_name || standard.displayName || [standard.class_name || standard.className || standard.name, standard.section, standard.stream].filter(Boolean).join(" · ") || `Class ${standard.id}`,
        standard.id,
      )));
      classFilter.disabled = !standards.length;
    } else {
      standards = [];
      classFilter.replaceChildren(new Option("Unable to load standards", ""));
      classFilter.disabled = true;
      notify(standardsResult.reason?.message || "Unable to load standards. Please refresh and try again.", true);
    }
    const dateInput = (value) => `${value.getFullYear()}-${String(value.getMonth() + 1).padStart(2, "0")}-${String(value.getDate()).padStart(2, "0")}`;
    const today = new Date();
    const due = new Date(today);
    due.setDate(due.getDate() + 30);
    form.elements.namedItem("start_date").value ||= dateInput(today);
    form.elements.namedItem("due_date").value ||= dateInput(due);
    students = [];
    selected.clear();
    studentOptions.innerHTML = '<p class="fee-student-loading">Select a standard above to load students.</p>';
    updateSelectionCount();
    view.hidden = false;
    loading.hidden = true;
  }
  async function loadClassStudents() {
    selected.clear();
    students = [];
    search.value = "";
    if (!classFilter.value) {
      studentOptions.innerHTML = '<p class="fee-student-loading">Select a standard above to load students.</p>';
      updateSelectionCount();
      return;
    }
    studentOptions.innerHTML = '<p class="fee-student-loading">Loading students…</p>';
    try {
      const result = await request("/api/students/getStudentByClassid", {
        method: "POST",
        body: JSON.stringify({ standard_id: Number(classFilter.value), limit: 1000 }),
      });
      students = Array.isArray(result) ? result : result?.students || [];
      renderStudentOptions();
      if (!students.length) studentOptions.innerHTML = '<p class="fee-student-loading">No students found for this standard.</p>';
    } catch (error) {
      studentOptions.innerHTML = `<p class="fee-student-loading">${escapeHtml(error.message)}</p>`;
    }
  }
  async function refreshAssignmentChoices() {
    const selectedStandard = classFilter.value;
    await loadChoices();
    if (selectedStandard && standards.some((standard) => String(standard.id) === String(selectedStandard))) {
      classFilter.value = selectedStandard;
      await loadClassStudents();
    }
  }  form.addEventListener("submit", async (event) => {
    event.preventDefault();
    const save = form.querySelector("[data-module-dialog-save]");
    const errorBox = form.querySelector("[data-module-dialog-error]");
    save.disabled = true;
    errorBox.hidden = true;
    try {
      if (!feeSelect.value) throw new Error("Select a fee template.");
      if (!academicYearSelect.value) throw new Error("Select an academic year.");
      if (!classFilter.value) throw new Error("Select a standard or class.");
      if (!selected.size) throw new Error("Select at least one student.");
      const values = Object.fromEntries(new FormData(form).entries());
      const result = await request("/api/fee/assign/bulk", {
        method: "POST",
        body: JSON.stringify({
          fee_structure_id: Number(feeSelect.value),
          academic_year_id: Number(academicYearSelect.value),
          student_ids: [...selected].map(Number),
          start_date: values.start_date || null,
          due_date: values.due_date || null,
        }),
      });
      const assignedCount = Array.isArray(result?.data) ? result.data.length : selected.size;
      notify(`Fee assigned to ${assignedCount} student${assignedCount === 1 ? "" : "s"}.`);
      selected.clear();
      renderStudentOptions();
    } catch (error) {
      errorBox.textContent = error.message;
      errorBox.hidden = false;
    } finally {
      save.disabled = false;
    }
  });
  search.addEventListener("input", renderStudentOptions);
  classFilter.addEventListener("change", loadClassStudents);
  form.querySelector("[data-fee-select-visible]")?.addEventListener("click", () => {
    studentOptions.querySelectorAll('input[type="checkbox"]').forEach((checkbox) => {
      checkbox.checked = true;
      selected.add(checkbox.value);
    });
    updateSelectionCount();
  });
  form.querySelector("[data-fee-clear-students]")?.addEventListener("click", () => {
    selected.clear();
    renderStudentOptions();
  });
  form.querySelector("[data-fee-cancel]")?.addEventListener("click", () => {
    window.location.assign("/fee/fee-structures");
  });
  page.querySelector("[data-module-refresh]")?.addEventListener("click", refreshAssignmentChoices);
  loadChoices().catch((error) => {
    loading.hidden = true;
    notify(error.message, true);
  });
})();
