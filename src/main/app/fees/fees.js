(() => {
  const page = document.querySelector("[data-api-path]");
  const dashboard = page?.querySelector("[data-fee-dashboard]");
  if (!page || !dashboard) return;
  const feedback = page.querySelector("[data-module-feedback]");
  const loading = page.querySelector("[data-module-loading]");
  const formatMoney = (value) =>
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
  const request = async (path) => {
    const response = await fetch(path, {
      credentials: "same-origin",
      headers: { Accept: "application/json" },
    });
    const result = await response.json().catch(() => null);
    if (!response.ok || result?.success === false)
      throw new Error(
        result?.message || `Request failed (${response.status}).`,
      );
    return result?.data ?? result;
  };
  const setMessage = (message, error = false) => {
    feedback.textContent = message;
    feedback.classList.toggle("error", error);
    feedback.hidden = false;
  };
  function renderKpis(overview, collection, students) {
    const records = [
      {
        label: "Total billed",
        value: overview.total_billed,
        note: `${overview.total_records ?? 0} fee records`,
        tone: "blue",
        icon: "icon-document-text-copy",
      },
      {
        label: "Collected",
        value: overview.total_collected,
        note: `Today ${formatMoney(collection.today?.total)}`,
        tone: "teal",
        icon: "icon-wallet-3-copy",
      },
      {
        label: "Outstanding",
        value: overview.total_balance,
        note: `${students.total_with_fees ?? 0} students with fees`,
        tone: "violet",
        icon: "icon-chart-2-copy",
      },
      {
        label: "Overdue",
        value: overview.total_overdue,
        note: "Past due and unpaid",
        tone: "rose",
        icon: "icon-clock-copy",
      },
    ];
    dashboard.querySelector("[data-fee-kpis]").innerHTML = records
      .map(
        (item) =>
          `<article class="fee-kpi-card ${item.tone}"><span class="fee-kpi-icon"><i class="iconsax ${item.icon}" aria-hidden="true"></i></span><span class="fee-kpi-label">${item.label}</span><strong>${formatMoney(item.value)}</strong><small>${item.note}</small></article>`,
      )
      .join("");
  }
  function renderBreakdown(target, rows, getLabel, getAmount, getCount) {
    if (!Array.isArray(rows) || rows.length === 0) {
      target.innerHTML =
        '<p class="fee-breakdown-empty">No collection data yet.</p>';
      return;
    }
    const max = Math.max(...rows.map((row) => Number(getAmount(row)) || 0), 1);
    target.innerHTML = rows
      .map((row) => {
        const amount = Number(getAmount(row)) || 0;
        const percent = Math.round((amount / max) * 100);
        return `<div class="fee-breakdown-row"><div class="fee-breakdown-heading"><span>${escapeHtml(String(getLabel(row) || "").replaceAll("_", " "))}</span><b>${formatMoney(amount)}</b></div><div class="fee-breakdown-track"><span style="width:${percent}%"></span></div><small>${Number(getCount(row)) || 0} records</small></div>`;
      })
      .join("");
  }
  function renderPending(rows) {
    const target = dashboard.querySelector("[data-fee-pending]");
    const empty = dashboard.querySelector("[data-fee-pending-empty]");
    const visible = (Array.isArray(rows) ? rows : []).slice(0, 8);
    empty.hidden = visible.length > 0;
    target.innerHTML = visible
      .map(
        (row) =>
          `<tr><td><strong>${escapeHtml(row.student_name || "Student")}</strong><small>Student fee #${escapeHtml(row.id)}</small></td><td>${escapeHtml(row.fee_name || "Fee")}</td><td>${escapeHtml(row.due_date || "—")}</td><td><span class="fee-status-pill ${String(row.status || "pending").toLowerCase()}">${escapeHtml(String(row.status || "pending").replaceAll("_", " "))}</span></td><td class="fee-balance">${formatMoney(row.balance_amount ?? row.balance ?? row.pending_amount)}</td><td><a class="fee-row-link" href="/fee/collection" aria-label="Open collection for ${escapeHtml(row.student_name || "student")}">Collect</a></td></tr>`,
      )
      .join("");
  }
  async function loadDashboard() {
    loading.hidden = false;
    try {
      const [stats, pending] = await Promise.all([
        request("/api/fee/stats"),
        request("/api/fee/pending"),
      ]);
      const overview = stats?.overview || {};
      const collection = stats?.collection || {};
      const students = stats?.students || {};
      renderKpis(overview, collection, students);
      const rate = Math.max(
        0,
        Math.min(100, Number(overview.collection_rate) || 0),
      );
      dashboard.querySelector("[data-fee-rate]").textContent =
        `${rate.toFixed(1)}%`;
      dashboard.querySelector("[data-fee-progress]").style.width = `${rate}%`;
      dashboard.querySelector("[data-fee-collected]").textContent = formatMoney(
        overview.total_collected,
      );
      dashboard.querySelector("[data-fee-billed]").textContent = formatMoney(
        overview.total_billed,
      );
      renderBreakdown(
        dashboard.querySelector("[data-fee-modes]"),
        collection.by_payment_mode,
        (row) => row.payment_mode,
        (row) => row.total,
        (row) => row.count,
      );
      renderBreakdown(
        dashboard.querySelector("[data-fee-statuses]"),
        stats.by_status,
        (row) => row.status,
        (row) => row.total_amount,
        (row) => row.count,
      );
      renderPending(pending);
      dashboard.hidden = false;
      const dataView = page.querySelector("[data-module-data-view]");
      if (dataView) dataView.hidden = true;
      const emptyView = page.querySelector("[data-module-empty]");
      if (emptyView) emptyView.hidden = true;
    } catch (error) {
      setMessage(error.message, true);
    } finally {
      loading.hidden = true;
    }
  }
  dashboard
    .querySelector("[data-fee-refresh]")
    .addEventListener("click", loadDashboard);
  loadDashboard();
})();
