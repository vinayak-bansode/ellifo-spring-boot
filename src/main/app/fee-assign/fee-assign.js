(() => {
  const page = document.querySelector("[data-api-path]");
  if (!page) return;
  const head = page.querySelector("[data-module-head]"),
    body = page.querySelector("[data-module-body]");
  const loading = page.querySelector("[data-module-loading]"),
    wrap = page.querySelector("[data-module-table-wrap]");
  const empty = page.querySelector("[data-module-empty]"),
    feedback = page.querySelector("[data-module-feedback]");
  const dialog = document.querySelector("[data-module-dialog]"),
    form = dialog?.querySelector("[data-module-form]");
  if (!dialog || !form) return;
  const feeSelect = form.querySelector("[data-fee-structure]"),
    studentOptions = form.querySelector("[data-fee-student-options]");
  const search = form.querySelector("[data-fee-student-search]"),
    count = form.querySelector("[data-fee-selection-count]");
  const classFilter = form.querySelector("[data-fee-student-class]");
  let students = [],
    feeStructures = [],
    selected = new Set(),
    searchText = "";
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
    if (!response.ok || result?.success === false)
      throw new Error(
        result?.message || `Request failed (${response.status}).`,
      );
    return result?.data ?? result;
  }
  function notify(message, error = false) {
    feedback.textContent = message;
    feedback.classList.toggle("error", error);
    feedback.hidden = false;
  }
  function exportCsv() {
    const lines = [
      ["Student", "Student ID", "Fee", "Paid", "Balance", "Due date", "Status"],
      ...fees.map((fee) => [
        fee.student_name,
        fee.student_id,
        fee.fee_name,
        fee.paid_amount,
        fee.balance_amount,
        fee.due_date,
        fee.status,
      ]),
    ];
    const csv = lines
      .map((line) =>
        line
          .map((value) => `"${String(value ?? "").replaceAll('"', '""')}"`)
          .join(","),
      )
      .join("\r\n");
    const url = URL.createObjectURL(
      new Blob([csv], { type: "text/csv;charset=utf-8" }),
    );
    const link = document.createElement("a");
    link.href = url;
    link.download = "pending-fees.csv";
    link.click();
    URL.revokeObjectURL(url);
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
  }
  function renderStudentOptions() {
    const query = search.value.trim().toLowerCase();
    const matches = students.filter((student) => {
      const className =
        [student.class_name, student.section].filter(Boolean).join(" - ") ||
        "Class not assigned";
      return (
        (!classFilter.value || className === classFilter.value) &&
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
        )}</span><span class="fee-student-copy"><b>${escapeHtml(name)}</b><small>${escapeHtml(className)}${student.roll_number ? ` · Roll ${escapeHtml(student.roll_number)}` : ""}</small></span><span class="fee-student-check" aria-hidden="true">✓</span></label>`;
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
    const [structuresResult, studentsResult] = await Promise.allSettled([
      request("/api/fee/structure"),
      request("/api/students/list?page=1&limit=500"),
    ]);
    if (structuresResult.status === "fulfilled") {
      feeStructures = Array.isArray(structuresResult.value)
        ? structuresResult.value
        : [];
      feeStructures
        .filter((fee) => fee.is_active !== false)
        .forEach((fee) =>
          feeSelect.add(
            new Option(`${fee.fee_name} · ${money(fee.amount)}`, fee.id),
          ),
        );
    }
    if (studentsResult.status === "fulfilled")
      students = Array.isArray(studentsResult.value)
        ? studentsResult.value
        : Array.isArray(studentsResult.value?.content)
          ? studentsResult.value.content
          : [];
    else
      studentOptions.innerHTML = `<p class="fee-student-loading">${escapeHtml(studentsResult.reason?.message || "Could not load students.")}</p>`;
    [
      ...new Set(
        students
          .map((student) =>
            [student.class_name, student.section].filter(Boolean).join(" - "),
          )
          .filter(Boolean),
      ),
    ]
      .sort((a, b) => a.localeCompare(b))
      .forEach((className) =>
        classFilter.add(new Option(className, className)),
      );
    renderStudentOptions();
  }
  async function loadPendingFees() {
    loading.hidden = false;
    try {
      const result = await request("/api/fee/pending");
      const allRows = Array.isArray(result) ? result : [];
      const rows = allRows.filter((fee) =>
        [
          fee.student_name,
          fee.student_id,
          fee.fee_name,
          fee.status,
          fee.due_date,
        ]
          .join(" ")
          .toLowerCase()
          .includes(searchText),
      );
      head.innerHTML =
        "<tr><th>Student</th><th>Fee</th><th>Due date</th><th>Paid</th><th>Balance</th><th>Status</th></tr>";
      body.replaceChildren();
      rows.forEach((fee) => {
        const tr = document.createElement("tr");
        const name = document.createElement("td");
        name.innerHTML = `<strong class="fee-table-primary">${escapeHtml(fee.student_name || "Student")}</strong><small class="fee-table-secondary">ID ${escapeHtml(fee.student_id)}</small>`;
        const label = document.createElement("td");
        label.textContent = fee.fee_name || "Fee";
        const due = document.createElement("td");
        due.textContent = fee.due_date || "—";
        const paid = document.createElement("td");
        paid.textContent = money(fee.paid_amount);
        const balance = document.createElement("td");
        balance.className = "fee-table-balance";
        balance.textContent = money(fee.balance_amount ?? fee.pending_amount);
        const status = document.createElement("td");
        const badge = document.createElement("span");
        badge.className = `fee-status-pill ${String(fee.status || "pending").toLowerCase()}`;
        badge.textContent = String(fee.status || "pending").replaceAll(
          "_",
          " ",
        );
        status.append(badge);
        tr.append(name, label, due, paid, balance, status);
        tr.tabIndex = 0;
        tr.classList.add("fee-pending-row");
        tr.addEventListener("click", () => openCollection(fee));
        tr.addEventListener("keydown", (event) => {
          if (event.key === "Enter" || event.key === " ") {
            event.preventDefault();
            openCollection(fee);
          }
        });
        body.append(tr);
      });
      wrap.hidden = rows.length === 0;
      empty.hidden = rows.length > 0;
      page.querySelector("[data-module-data-view]").hidden = false;
      page.querySelector("[data-module-add]").textContent = "Assign fees";
      const emptyTitle = empty.querySelector("[data-module-empty-title]");
      const emptyCopy = empty.querySelector("[data-module-empty-copy]");
      if (emptyTitle)
        emptyTitle.textContent = searchText
          ? "No matching fee records"
          : "No pending fee records";
      if (emptyCopy)
        emptyCopy.textContent = searchText
          ? "Try another student, fee, or status."
          : "Newly assigned balances will appear here.";
    } catch (error) {
      notify(error.message, true);
      wrap.hidden = true;
      empty.hidden = false;
    } finally {
      loading.hidden = true;
    }
  }
  function openCollection(fee) {
    window.location.assign(
      `/fee/collection?student_fee_id=${encodeURIComponent(fee.id)}`,
    );
  }
  form.addEventListener("submit", async (event) => {
    event.preventDefault();
    const save = form.querySelector("[data-module-dialog-save]");
    save.disabled = true;
    try {
      if (!selected.size) throw new Error("Select at least one student.");
      const selectedFeeIds = Array.from(feeSelect.selectedOptions)
        .map((option) => Number(option.value))
        .filter(Number.isFinite);
      if (!selectedFeeIds.length) throw new Error("Choose at least one fee structure.");
      const values = Object.fromEntries(new FormData(form).entries());
      let assigned = 0;
      const failures = [];
      for (const feeStructureId of selectedFeeIds) {
        const payload = {
          fee_structure_id: feeStructureId,
          student_ids: [...selected].map(Number),
          start_date: values.start_date || null,
          due_date: values.due_date || null,
          installment_name: values.installment_name || null,
          remarks: values.remarks || null,
        };
        if (values.amount) payload.amount = Number(values.amount);
        if (values.custom_amount)
          payload.custom_amount = Number(values.custom_amount);
        try {
          await request("/api/fee/assign/bulk", {
            method: "POST",
            body: JSON.stringify(payload),
          });
          assigned += 1;
        } catch (error) {
          failures.push(error.message);
        }
      }
      if (failures.length)
        throw new Error(`${assigned} fee record(s) assigned; ${failures.length} failed. ${failures[0]}`);
      dialog.close();
      notify(`${assigned} fee record(s) assigned to ${selected.size} students.`);
      selected.clear();
      renderStudentOptions();
      await loadPendingFees();
    } catch (error) {
      const target = form.querySelector("[data-module-dialog-error]");
      target.textContent = error.message;
      target.hidden = false;
    } finally {
      save.disabled = false;
    }
  });
  const add = page.querySelector("[data-module-add]");
  add.hidden = false;
  add.textContent = "Assign fees";
  add.addEventListener("click", () => {
    form.reset();
    selected.clear();
    search.value = "";
    form.querySelector("[data-module-dialog-error]").hidden = true;
    renderStudentOptions();
    dialog.showModal();
  });
  search.addEventListener("input", renderStudentOptions);
  classFilter.addEventListener("change", renderStudentOptions);
  page
    .querySelector("[data-module-search]")
    ?.addEventListener("input", (event) => {
      searchText = event.target.value.trim().toLowerCase();
      loadPendingFees();
    });
  form
    .querySelector("[data-fee-select-visible]")
    .addEventListener("click", () => {
      studentOptions
        .querySelectorAll('input[type="checkbox"]')
        .forEach((checkbox) => {
          checkbox.checked = true;
          selected.add(checkbox.value);
        });
      updateSelectionCount();
    });
  form
    .querySelector("[data-fee-clear-students]")
    .addEventListener("click", () => {
      selected.clear();
      renderStudentOptions();
    });
  form.querySelector("[data-fee-select-all]")?.addEventListener("click", () => {
    Array.from(feeSelect.options).forEach((option) => { option.selected = true; });
  });
  form.querySelector("[data-fee-clear-selection]")?.addEventListener("click", () => {
    Array.from(feeSelect.options).forEach((option) => { option.selected = false; });
  });
  page
    .querySelector("[data-module-refresh]")
    ?.addEventListener("click", loadPendingFees);
  dialog
    .querySelector("[data-module-dialog-close]")
    ?.addEventListener("click", () => dialog.close());
  dialog
    .querySelector("[data-module-dialog-cancel]")
    ?.addEventListener("click", () => dialog.close());
  page
    .querySelector("[data-module-export]")
    ?.addEventListener("click", exportCsv);
  loadChoices().catch((error) => notify(error.message, true));
  loadPendingFees();
})();
