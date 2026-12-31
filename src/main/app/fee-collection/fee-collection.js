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
  const detailsDialog = document.querySelector("[data-module-details-dialog]");
  if (!dialog || !form || !detailsDialog) return;
  let fees = [],
    searchText = "",
    viewMode = "outstanding",
    selectedStudentId = "";
  const studentSelect = page.querySelector("[data-fee-collection-student]");
  const studentClassFilter = page.querySelector("[data-fee-class-filter]");
  const academicYearFilter = page.querySelector("[data-fee-year-filter]");
  const cards = page.querySelector("[data-fee-cards]");
  let students = [];
  let allStudents = [];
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
  function receiptPdfLink(payment) {
    const label = `Open PDF receipt${payment.receipt_number ? ` ${payment.receipt_number}` : ''}`;
    return `<a class="fee-row-action fee-receipt-pdf" href="${escapeHtml(payment.receipt_pdf_url)}" target="_blank" rel="noopener" aria-label="${escapeHtml(label)}" title="${escapeHtml(label)}"><svg viewBox="0 0 24 28" fill="none" aria-hidden="true" focusable="false"><path d="M5 2h10l5 5v19H5V2Z" stroke="currentColor" stroke-width="1.5" stroke-linejoin="round"/><path d="M15 2v6h5" stroke="currentColor" stroke-width="1.5" stroke-linejoin="round"/><text x="12" y="20" text-anchor="middle" fill="currentColor" font-family="Arial,sans-serif" font-size="7" font-weight="700">PDF</text></svg></a>`;
  }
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
    if (window.showToast) {
      window.showToast(message, error ? "error" : "success");
    } else {
      feedback.textContent = message;
      feedback.classList.toggle("error", error);
      feedback.hidden = false;
    }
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
  function openPayment(fee) {
    form.reset();
    form.elements.namedItem("student_fee_id").value = fee.id ?? "";
    form.elements.namedItem("amount").value =
      fee.balance_amount ?? fee.balance ?? fee.pending_amount ?? "";
    form.elements.namedItem("payment_date").value =
      new Date().toLocaleDateString("en-CA");
    form.querySelector("[data-module-dialog-error]").hidden = true;
    dialog.showModal();
  }
  function render() {
    const selectedClass = studentClassFilter?.value || "";
    const classStudents = new Set(
      students.filter((student) => !selectedClass || student.class_name === selectedClass).map((student) => String(student.id)),
    );
    const yearMatches = (fee) => {
      const selectedYear = academicYearFilter?.value;
      if (!selectedYear) return true;
      const explicitYear = String(fee.academic_year_id ?? fee.academicYearId ?? fee.academic_year ?? fee.session ?? "");
      if (explicitYear) return explicitYear === selectedYear;
      const date = String(fee.due_date || fee.start_date || "");
      if (!/^\d{4}-\d{2}/.test(date)) return true;
      const [year, month] = date.slice(0, 7).split("-").map(Number);
      const [startYear, endYear] = selectedYear.split("-").map(Number);
      return (year === startYear && month >= 4) || (year === endYear && month < 4);
    };
    const allRows = fees.filter((fee) =>
      (!selectedStudentId || String(fee.student_id) === String(selectedStudentId)) &&
      (!selectedClass || classStudents.has(String(fee.student_id))) &&
      yearMatches(fee),
    );
    const rows = allRows.filter((fee) =>
      (viewMode !== "outstanding" || Number(fee.balance_amount ?? fee.pending_amount) > 0) &&
      [fee.student_name, fee.student_id, fee.fee_name, fee.status, fee.due_date].join(" ").toLowerCase().includes(searchText),
    );
    renderSummary(allRows);
    renderSelectedStudent();
    page.querySelector('[data-fee-tab-count="outstanding"]').textContent = allRows.filter((fee) => Number(fee.balance_amount ?? fee.pending_amount) > 0).length;
    page.querySelector('[data-fee-tab-count="records"]').textContent = allRows.length;
    if (viewMode === "history") {
      cards.hidden = true;
      renderStudentHistory();
      return;
    }
    cards.hidden = false;
    wrap.hidden = true;
    head.innerHTML = "<tr><th>Student</th><th>Fee item</th><th>Due date</th><th>Paid</th><th>Outstanding</th><th>Status</th><th>Actions</th></tr>";
    body.replaceChildren();
    cards.replaceChildren();
    rows.forEach((fee) => {
      const card = document.createElement("article");
      card.className = "fee-balance-card";
      const status = String(fee.status || "pending").replaceAll("_", " ");
      const balanceValue = Number(fee.balance_amount ?? fee.pending_amount) || 0;
      const totalValue = Number(fee.total_amount ?? fee.amount) || balanceValue + (Number(fee.paid_amount) || 0);
      card.innerHTML = `<header class="fee-balance-heading"><div><h3>${escapeHtml(fee.fee_name || "Fee")}</h3><p>${escapeHtml(fee.academic_year || fee.session || "Fee record")}${fee.installment_name ? ` · ${escapeHtml(fee.installment_name)}` : ""}</p></div><span class="fee-status-pill ${escapeHtml(String(fee.status || "pending").toLowerCase())}">${escapeHtml(status)}</span></header><div class="fee-balance-metrics"><div class="total"><span>Total</span><strong>${money(totalValue)}</strong></div><div class="paid"><span>Paid</span><strong>${money(fee.paid_amount)}</strong></div><div class="balance"><span>Balance</span><strong>${money(balanceValue)}</strong></div></div><div class="fee-balance-due">Due: ${escapeHtml(fee.due_date || "Not set")}</div><div class="fee-balance-actions"></div>`;
      const actions = card.querySelector(".fee-balance-actions");
      if (balanceValue > 0) {
        const collect = document.createElement("button"); window.EllifoPermissions.guard(collect, "COLLECT_FEE");
        collect.type = "button";
        collect.className = "fee-row-action primary";
        collect.textContent = "Collect remaining";
        collect.addEventListener("click", () => openPayment(fee));
        actions.append(collect);
      }
      const history = document.createElement("button");
      history.type = "button";
      history.className = "fee-row-action";
      history.textContent = "Payment history";
      history.addEventListener("click", () => showHistory(fee));
      actions.append(history);
      cards.append(card);
    });
    empty.hidden = rows.length > 0;
    page.querySelector("[data-module-data-view]").hidden = false;
    const title = empty.querySelector("[data-module-empty-title]");
    const copy = empty.querySelector("[data-module-empty-copy]");
    if (title) title.textContent = searchText ? "No matching fee records" : !selectedStudentId ? "Choose a student" : "No fee records found";
    if (copy) copy.textContent = searchText ? "Try another student, fee, or status." : !selectedStudentId ? "Select a student to review their assigned fees, balances, and payment history." : "Fee records for these filters will appear here.";
  }
  function renderSummary(rows) {
    const billed = rows.reduce((sum, fee) => sum + (Number(fee.total_amount ?? fee.amount) || (Number(fee.paid_amount) || 0) + (Number(fee.balance_amount ?? fee.pending_amount) || 0)), 0);
    const paid = rows.reduce((sum, fee) => sum + (Number(fee.paid_amount) || 0), 0);
    const pending = rows.reduce((sum, fee) => sum + (Number(fee.balance_amount ?? fee.pending_amount) || 0), 0);
    page.querySelector("[data-fee-total-billed]").textContent = money(billed);
    page.querySelector("[data-fee-total-paid]").textContent = money(paid);
    page.querySelector("[data-fee-total-pending]").textContent = money(pending);
  }
  function renderSelectedStudent() {
    const target = page.querySelector("[data-fee-selected-student]");
    const student = students.find((row) => String(row.id) === String(selectedStudentId));
    if (!target || !student) {
      if (target) target.hidden = true;
      return;
    }
    const name = [student.first_name, student.middle_name, student.last_name].filter(Boolean).join(" ") || `Student ${student.id}`;
    const initials = name.trim().split(/\s+/).slice(0, 2).map((part) => part[0]).join("").toUpperCase();
    target.innerHTML = `<div class="fee-selected-student-heading"><span>${escapeHtml(initials)}</span><div><strong>${escapeHtml(name)}</strong><small>Roll: ${escapeHtml(student.roll_number || "—")}</small></div></div><p><i class="iconsax icon-book-copy" aria-hidden="true"></i> ${escapeHtml([student.class_name, student.section].filter(Boolean).join(" ") || "Class not assigned")}</p><p><i class="iconsax icon-tag-copy" aria-hidden="true"></i> Adm: ${escapeHtml(student.admission_number || student.admission_no || "—")}</p>`;
    target.hidden = false;
  }  async function renderStudentHistory() {
    if (!selectedStudentId) {
      head.innerHTML = "";
      body.replaceChildren();
      cards.hidden = true;
      wrap.hidden = true;
      empty.hidden = false;
      empty.querySelector("[data-module-empty-title]").textContent = "Choose a student";
      empty.querySelector("[data-module-empty-copy]").textContent = "Select a student to review their payment history.";
      return;
    }
    try {
      const payments = await request(`/api/fee/student-payment-history/${encodeURIComponent(selectedStudentId)}`);
      const paymentRows = Array.isArray(payments) ? payments : [];
      const feeById = new Map(fees.map((fee) => [String(fee.id), fee]));
      head.innerHTML = "<tr><th>Payment date</th><th>Fee item</th><th>Amount</th><th>Payment mode</th><th>Receipt</th></tr>";
      body.replaceChildren();
      const visiblePayments = paymentRows.filter((payment) => [payment.payment_date, payment.receipt_number, payment.transaction_reference].join(" ").toLowerCase().includes(searchText));
      visiblePayments.forEach((payment) => {
        const fee = feeById.get(String(payment.student_fee_id));
        const tr = document.createElement("tr");
        const date = document.createElement("td"); date.textContent = payment.payment_date || "—";
        const item = document.createElement("td"); item.textContent = fee?.fee_name || "Fee payment";
        const amount = document.createElement("td"); amount.textContent = money(payment.amount);
        const mode = document.createElement("td"); mode.textContent = String(payment.payment_mode || "—").replaceAll("_", " ");
        const receipt = document.createElement("td");
        receipt.innerHTML = payment.receipt_pdf_url ? receiptPdfLink(payment) : escapeHtml(payment.receipt_number || "—");
        tr.append(date, item, amount, mode, receipt); body.append(tr);
      });
      wrap.hidden = visiblePayments.length === 0;
      cards.hidden = true;
      empty.hidden = visiblePayments.length > 0;
      if (!visiblePayments.length) {
        empty.querySelector("[data-module-empty-title]").textContent = "No payments recorded";
        empty.querySelector("[data-module-empty-copy]").textContent = paymentRows.length ? "No payments match this search." : "Payments for this student will appear here.";
      }
    } catch (error) { notify(error.message, true); }
  }
  async function loadStudentRecords() {
    if (!selectedStudentId) { fees = []; render(); return; }
    loading.hidden = false;
    try {
      const rows = await request(`/api/fee/student/${encodeURIComponent(selectedStudentId)}`);
      fees = Array.isArray(rows) ? rows : [];
      render();
    } catch (error) { fees = []; render(); notify(error.message, true); }
    finally { loading.hidden = true; }
  }
  async function loadStudents() {
    if (!studentSelect) return;
    try {
      const result = await request("/api/students/list?page=1&limit=500");
      allStudents = Array.isArray(result) ? result : (result?.content || []);
      const years = await request("/api/academic-years/list").catch(() => []);
      if (academicYearFilter && Array.isArray(years) && years.length) {
        academicYearFilter.replaceChildren(new Option("All academic years", ""));
        years.forEach((year) => academicYearFilter.add(new Option(year.name || year.year_name || `Academic year ${year.id}`, year.id)));
      }
      [...new Set(allStudents.map((student) => student.class_name).filter(Boolean))].sort((a, b) => a.localeCompare(b)).forEach((className) => studentClassFilter.add(new Option(className, className)));
      await refreshStudentOptions(false);
      const params = new URLSearchParams(window.location.search);
      let requestedStudentId = params.get("student_id") || params.get("studentId") || "";
      const requestedFeeId = params.get("student_fee_id") || "";
      if (!requestedStudentId && requestedFeeId) {
        const assignedFee = await request(`/api/fee/student-fee/${encodeURIComponent(requestedFeeId)}`);
        requestedStudentId = assignedFee?.student_id ?? assignedFee?.studentId ?? "";
      }
      if (requestedStudentId && students.some((student) => String(student.id) === String(requestedStudentId))) {
        studentSelect.value = String(requestedStudentId);
        selectedStudentId = String(requestedStudentId);
        await loadStudentRecords();
        const requestedFee = fees.find((fee) => String(fee.id) === requestedFeeId);
        if (requestedFee) openPayment(requestedFee);
      } else {
        render();
      }
    } catch (error) { notify(`Could not load students: ${error.message}`, true); }
    finally { loading.hidden = true; }
  }
  async function refreshStudentOptions(loadSelectedRecords = true) {
    const selectedYear = academicYearFilter?.value || "";
    const selectedClass = studentClassFilter?.value || "";
    let options = allStudents;
    if (selectedYear) {
      const params = new URLSearchParams({ academic_year_id: selectedYear });
      if (selectedClass) params.set("class_name", selectedClass);
      options = await request(`/api/fee/collection/students?${params.toString()}`);
      options = Array.isArray(options) ? options : [];
    } else if (selectedClass) {
      options = allStudents.filter((student) => student.class_name === selectedClass);
    }
    students = options;
    const previous = String(selectedStudentId || studentSelect.value || "");
    studentSelect.replaceChildren(new Option("Select a student", ""));
    students.forEach((student) => {
      const name = [student.first_name, student.middle_name, student.last_name].filter(Boolean).join(" ") || `Student ${student.id}`;
      studentSelect.add(new Option(`${name}${student.class_name ? ` · ${student.class_name}${student.section ? ` - ${student.section}` : ""}` : ""}`, student.id));
    });
    if (previous && students.some((student) => String(student.id) === previous)) {
      studentSelect.value = previous;
      selectedStudentId = previous;
      if (loadSelectedRecords) await loadStudentRecords();
    } else {
      studentSelect.value = "";
      selectedStudentId = "";
      await loadStudentRecords();
    }
  }
  async function showHistory(fee) {
    const title = detailsDialog.querySelector("[data-module-details-title]");
    const content = detailsDialog.querySelector("[data-module-details-body]");
    title.textContent = `${fee.student_name || "Student"} · ${fee.fee_name || "Fee"} payment history`;
    content.innerHTML =
      '<p class="fee-history-loading">Loading payment history…</p>';
    detailsDialog.showModal();
    try {
      const payments = await request(
        `/api/fee/payment-history/${encodeURIComponent(fee.id)}`,
      );
      if (!Array.isArray(payments) || !payments.length) {
        content.innerHTML =
          '<p class="fee-history-loading">No payments have been recorded for this fee.</p>';
        return;
      }
      content.innerHTML = `<div class="fee-history-summary"><span>Fee total <b>${money(fee.total_amount)}</b></span><span>Paid so far <b>${money(fee.paid_amount)}</b></span><span>Remaining <b>${money(fee.balance_amount)}</b></span></div><div class="fee-payment-history">${payments.map((payment) => `<article class="fee-payment-item"><span class="fee-payment-icon">₹</span><div class="fee-payment-copy"><b>${money(payment.amount)}</b><small>${escapeHtml(payment.payment_date)} · ${escapeHtml(String(payment.payment_mode || "").replaceAll("_", " "))}</small><small>${escapeHtml(payment.receipt_number || payment.transaction_reference || "Receipt pending")}</small></div>${payment.receipt_pdf_url ? receiptPdfLink(payment) : ""}<button data-permission="EDIT_FEE" class="fee-row-action" type="button" data-payment-edit="${escapeHtml(payment.id)}">Edit</button><button data-permission="DELETE_FEE" class="fee-row-action danger" type="button" data-payment-delete="${escapeHtml(payment.id)}">Delete</button></article>`).join("")}</div>`;
      content.querySelectorAll("[data-payment-edit]").forEach((button) =>
        button.addEventListener("click", async () => {
          const payment = payments.find(
            (row) => String(row.id) === button.dataset.paymentEdit,
          );
          if (!payment) return;
          const notes = window.prompt("Payment notes", payment.notes || "");
          if (notes === null) return;
          const reference = window.prompt(
            "Transaction reference",
            payment.transaction_reference || "",
          );
          if (reference === null) return;
          try {
            await request(
              `/api/fee/payment/${encodeURIComponent(payment.id)}`,
              {
                method: "PUT",
                body: JSON.stringify({
                  notes,
                  transaction_reference: reference,
                }),
              },
            );
            notify("Payment details updated.");
            await showHistory(fee);
          } catch (error) {
            notify(error.message, true);
          }
        }),
      );
      content.querySelectorAll("[data-payment-delete]").forEach((button) =>
        button.addEventListener("click", async () => {
          if (
            !window.confirm(
              "Delete this payment and restore its amount to the outstanding balance?",
            )
          )
            return;
          try {
            await request(
              `/api/fee/payment/${encodeURIComponent(button.dataset.paymentDelete)}`,
              { method: "DELETE" },
            );
            notify("Payment deleted and balance restored.");
            detailsDialog.close();
            await loadStudentRecords();
          } catch (error) {
            notify(error.message, true);
          }
        }),
      );
    } catch (error) {
      content.innerHTML = `<p class="fee-history-error">${escapeHtml(error.message)}</p>`;
    }
  }
  form.addEventListener("submit", async (event) => {
    event.preventDefault();
    const save = form.querySelector("[data-module-dialog-save]");
    save.disabled = true;
    try {
      const payload = Object.fromEntries(new FormData(form).entries());
      payload.student_fee_id = Number(payload.student_fee_id);
      payload.amount = Number(payload.amount);
      const payment = await request("/api/fee/payment", {
        method: "POST",
        body: JSON.stringify(payload),
      });
      dialog.close();
      notify(
        `Payment recorded.${payment?.receipt_number ? ` Receipt ${payment.receipt_number}.` : ""}`,
      );
      await loadStudentRecords();
    } catch (error) {
      const target = form.querySelector("[data-module-dialog-error]");
      target.textContent = error.message;
      target.hidden = false;
    } finally {
      save.disabled = false;
    }
  });
  page
    .querySelector("[data-module-search]")
    ?.addEventListener("input", (event) => {
      searchText = event.target.value.trim().toLowerCase();
      render();
    });
  studentSelect?.addEventListener("change", async () => {
    selectedStudentId = studentSelect.value;
    await loadStudentRecords();
  });
  studentClassFilter?.addEventListener("change", () => refreshStudentOptions());
  academicYearFilter?.addEventListener("change", () => refreshStudentOptions());
  page.querySelectorAll("[data-fee-view]").forEach((button) => button.addEventListener("click", async () => {
    viewMode = button.dataset.feeView;
    page.querySelectorAll("[data-fee-view]").forEach((tab) => tab.classList.toggle("is-active", tab === button));
    await loadStudentRecords();
  }));
  page
    .querySelector("[data-module-refresh]")
    ?.addEventListener("click", loadStudentRecords);
  dialog
    .querySelector("[data-module-dialog-close]")
    ?.addEventListener("click", () => dialog.close());
  dialog
    .querySelector("[data-module-dialog-cancel]")
    ?.addEventListener("click", () => dialog.close());
  detailsDialog
    .querySelector("[data-module-details-close]")
    ?.addEventListener("click", () => detailsDialog.close());
  detailsDialog
    .querySelector("[data-module-details-dismiss]")
    ?.addEventListener("click", () => detailsDialog.close());
  page
    .querySelector("[data-module-export]")
    ?.addEventListener("click", exportCsv);
  loadStudents();
})();
