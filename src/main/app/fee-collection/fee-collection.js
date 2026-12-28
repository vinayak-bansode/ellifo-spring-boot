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
    const rows = fees.filter((fee) =>
      (viewMode !== "outstanding" || Number(fee.balance_amount ?? fee.pending_amount) > 0) &&
      (!selectedStudentId || String(fee.student_id) === String(selectedStudentId)) &&
      [fee.student_name, fee.student_id, fee.fee_name, fee.status, fee.due_date]
        .join(" ")
        .toLowerCase()
        .includes(searchText),
    );
    if (viewMode === "history") {
      renderStudentHistory();
      return;
    }
    head.innerHTML =
      "<tr><th>Student</th><th>Fee item</th><th>Due date</th><th>Paid</th><th>Outstanding</th><th>Status</th><th>Actions</th></tr>";
    body.replaceChildren();
    rows.forEach((fee) => {
      const tr = document.createElement("tr");
      const student = document.createElement("td");
      student.innerHTML = `<strong class="fee-table-primary">${escapeHtml(fee.student_name || "Student")}</strong><small class="fee-table-secondary">Student ID ${escapeHtml(fee.student_id)}</small>`;
      const item = document.createElement("td");
      item.innerHTML = `<strong class="fee-table-primary">${escapeHtml(fee.fee_name || "Fee")}</strong>${fee.installment_name ? `<small class="fee-table-secondary">${escapeHtml(fee.installment_name)}</small>` : ""}`;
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
      badge.textContent = String(fee.status || "pending").replaceAll("_", " ");
      status.append(badge);
      const actions = document.createElement("td");
      actions.className = "fee-collection-actions";
      if (Number(fee.balance_amount ?? fee.pending_amount) > 0) {
        const collect = document.createElement("button");
        collect.type = "button";
        collect.className = "fee-row-action primary";
        collect.textContent = "Collect";
        collect.addEventListener("click", () => openPayment(fee));
        actions.append(collect);
      }
      const history = document.createElement("button");
      history.type = "button";
      history.className = "fee-row-action";
      history.textContent = "History";
      history.addEventListener("click", () => showHistory(fee));
      actions.append(history);
      tr.append(student, item, due, paid, balance, status, actions);
      body.append(tr);
    });
    wrap.hidden = rows.length === 0;
    empty.hidden = rows.length > 0;
    page.querySelector("[data-module-data-view]").hidden = false;
    const title = empty.querySelector("[data-module-empty-title]");
    const copy = empty.querySelector("[data-module-empty-copy]");
    if (title)
      title.textContent = searchText
        ? "No matching fee records"
        : viewMode === "records" && !selectedStudentId
          ? "Choose a student"
          : "No pending fee records";
    if (copy)
      copy.textContent = searchText
        ? "Try another student, fee, or status."
        : viewMode === "records" && !selectedStudentId
          ? "Select a student to review their assigned fee records and balances."
          : "All outstanding fees have been collected.";
  }
  async function renderStudentHistory() {
    if (!selectedStudentId) {
      head.innerHTML = "";
      body.replaceChildren();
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
        receipt.innerHTML = payment.receipt_pdf_url ? `<a class="fee-row-action" href="${escapeHtml(payment.receipt_pdf_url)}" target="_blank" rel="noopener">Receipt</a>` : escapeHtml(payment.receipt_number || "—");
        tr.append(date, item, amount, mode, receipt); body.append(tr);
      });
      wrap.hidden = visiblePayments.length === 0;
      empty.hidden = visiblePayments.length > 0;
      if (!visiblePayments.length) {
        empty.querySelector("[data-module-empty-title]").textContent = "No payments recorded";
        empty.querySelector("[data-module-empty-copy]").textContent = paymentRows.length ? "No payments match this search." : "Payments for this student will appear here.";
      }
    } catch (error) { notify(error.message, true); }
  }
  async function loadStudentRecords() {
    if (!selectedStudentId) { fees = []; render(); return; }
    try {
      const rows = await request(`/api/fee/student/${encodeURIComponent(selectedStudentId)}`);
      fees = Array.isArray(rows) ? rows : [];
      render();
    } catch (error) { notify(error.message, true); }
  }
  async function loadStudents() {
    if (!studentSelect) return;
    try {
      const result = await request("/api/students/list?page=1&limit=500");
      const students = Array.isArray(result) ? result : (result?.content || []);
      students.forEach((student) => {
        const name = [student.first_name, student.middle_name, student.last_name].filter(Boolean).join(" ") || `Student ${student.id}`;
        studentSelect.add(new Option(`${name}${student.class_name ? ` · ${student.class_name}${student.section ? ` - ${student.section}` : ""}` : ""}`, student.id));
      });
    } catch (error) { notify(`Could not load students: ${error.message}`, true); }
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
      content.innerHTML = `<div class="fee-history-summary"><span>Fee total <b>${money(fee.total_amount)}</b></span><span>Paid so far <b>${money(fee.paid_amount)}</b></span><span>Remaining <b>${money(fee.balance_amount)}</b></span></div><div class="fee-payment-history">${payments.map((payment) => `<article class="fee-payment-item"><span class="fee-payment-icon">₹</span><div class="fee-payment-copy"><b>${money(payment.amount)}</b><small>${escapeHtml(payment.payment_date)} · ${escapeHtml(String(payment.payment_mode || "").replaceAll("_", " "))}</small><small>${escapeHtml(payment.receipt_number || payment.transaction_reference || "Receipt pending")}</small></div>${payment.receipt_pdf_url ? `<a class="fee-row-action" href="${escapeHtml(payment.receipt_pdf_url)}" target="_blank" rel="noopener">Receipt</a>` : ""}<button class="fee-row-action" type="button" data-payment-edit="${escapeHtml(payment.id)}">Edit</button><button class="fee-row-action danger" type="button" data-payment-delete="${escapeHtml(payment.id)}">Delete</button></article>`).join("")}</div>`;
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
            await loadPendingFees();
          } catch (error) {
            notify(error.message, true);
          }
        }),
      );
    } catch (error) {
      content.innerHTML = `<p class="fee-history-error">${escapeHtml(error.message)}</p>`;
    }
  }
  async function loadPendingFees() {
    loading.hidden = false;
    try {
      const rows = await request("/api/fee/pending");
      fees = Array.isArray(rows) ? rows : [];
      render();
    } catch (error) {
      notify(error.message, true);
      wrap.hidden = true;
      empty.hidden = false;
    } finally {
      loading.hidden = true;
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
  add.textContent = "Record payment";
  add.addEventListener("click", () => openPayment({}));
  page
    .querySelector("[data-module-search]")
    ?.addEventListener("input", (event) => {
      searchText = event.target.value.trim().toLowerCase();
      render();
    });
  studentSelect?.addEventListener("change", async () => {
    selectedStudentId = studentSelect.value;
    if (viewMode === "outstanding") render();
    else await loadStudentRecords();
  });
  page.querySelectorAll("[data-fee-view]").forEach((button) => button.addEventListener("click", async () => {
    viewMode = button.dataset.feeView;
    page.querySelectorAll("[data-fee-view]").forEach((tab) => tab.classList.toggle("is-active", tab === button));
    if (viewMode === "outstanding") await loadPendingFees();
    else await loadStudentRecords();
  }));
  page
    .querySelector("[data-module-refresh]")
    ?.addEventListener("click", () => viewMode === "outstanding" ? loadPendingFees() : loadStudentRecords());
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
  loadPendingFees().then(() => {
    const feeId = new URLSearchParams(window.location.search).get(
      "student_fee_id",
    );
    const fee = fees.find((row) => String(row.id) === feeId);
    if (fee) openPayment(fee);
  });
})();
