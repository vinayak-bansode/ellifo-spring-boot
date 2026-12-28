(() => {
  const leaveRows = [...document.querySelectorAll("[data-leave-id]")];
  const searchInput = document.querySelector("[data-leave-search]");
  const statusPills = [...document.querySelectorAll("[data-status-filter]")];
  const visibleCount = document.querySelector("[data-visible-count]");
  const requestLabel = document.querySelector("[data-request-label]");
  const noResults = document.querySelector("[data-leave-no-results]");
  let activeStatus = "ALL";

  function showToast(message, type = "success") {
    let toastContainer = document.querySelector("[data-toast-container]");
    if (!toastContainer) {
      toastContainer = document.createElement("div");
      toastContainer.dataset.toastContainer = "true";
      toastContainer.style.cssText =
        "position:fixed;top:20px;right:20px;z-index:9999;display:flex;flex-direction:column;gap:8px;max-width:380px;pointer-events:none;";
      document.body.appendChild(toastContainer);
    }
    const toast = document.createElement("div");
    toast.className = `page-alert ${type}`;
    toast.style.cssText =
      "pointer-events:auto;box-shadow:0 10px 25px rgba(0,0,0,0.12);margin:0;font-weight:600;font-size:12px;padding:12px 16px;border-radius:10px;transition:all 0.3s ease;";
    toast.textContent = message;
    toastContainer.appendChild(toast);
    setTimeout(() => {
      toast.style.opacity = "0";
      setTimeout(() => toast.remove(), 300);
    }, 4000);
  }

  function filterLeaves() {
    const query = (searchInput?.value || "").trim().toLowerCase();
    let visible = 0;
    leaveRows.forEach((row) => {
      const text = row.textContent.toLowerCase();
      const status = (row.dataset.status || "").toUpperCase();
      const matchesQuery = !query || text.includes(query);
      const matchesStatus = activeStatus === "ALL" || status === activeStatus;
      row.hidden = !(matchesQuery && matchesStatus);
      if (!row.hidden) visible += 1;
    });
    if (visibleCount) visibleCount.textContent = String(visible);
    if (requestLabel)
      requestLabel.textContent = visible === 1 ? "request" : "requests";
    if (noResults) noResults.hidden = visible > 0 || leaveRows.length === 0;
  }

  searchInput?.addEventListener("input", filterLeaves);
  statusPills.forEach((pill) => {
    pill.addEventListener("click", () => {
      activeStatus = pill.dataset.statusFilter || "ALL";
      statusPills.forEach((p) => {
        const selected = p === pill;
        p.classList.toggle("active", selected);
        p.setAttribute("aria-pressed", String(selected));
      });
      filterLeaves();
    });
  });
  filterLeaves();

  // Apply Leave Modal
  const applyDialog = document.querySelector("[data-apply-leave-dialog]");
  const applyForm = document.querySelector("[data-apply-leave-form]");

  document.querySelectorAll("[data-open-apply-leave]").forEach((btn) => {
    btn.addEventListener("click", () => {
      applyForm?.reset();
      const count = document.querySelector("[data-reason-count]");
      if (count) count.textContent = "0";
      const duration = document.querySelector("[data-leave-duration]");
      if (duration)
        duration.lastElementChild.textContent =
          "Choose dates to see the request duration.";
      applyDialog?.showModal();
    });
  });
  document
    .querySelector("[data-close-apply-leave]")
    ?.addEventListener("click", () => applyDialog?.close());

  const startDateInput = applyForm?.elements.startDate;
  const endDateInput = applyForm?.elements.endDate;
  const reasonInput = applyForm?.elements.reason;
  const durationNote = document.querySelector("[data-leave-duration]");
  const reasonCount = document.querySelector("[data-reason-count]");
  const updateLeaveDuration = () => {
    if (startDateInput?.value) endDateInput.min = startDateInput.value;
    const start = startDateInput?.value
      ? new Date(`${startDateInput.value}T00:00:00`)
      : null;
    const end = endDateInput?.value
      ? new Date(`${endDateInput.value}T00:00:00`)
      : null;
    if (!start || !end || end < start) {
      if (durationNote)
        durationNote.lastElementChild.textContent =
          "Choose valid dates to see the request duration.";
      return;
    }
    const days = Math.round((end - start) / 86400000) + 1;
    if (durationNote)
      durationNote.lastElementChild.textContent = `${days} calendar day${days === 1 ? "" : "s"} requested`;
  };
  startDateInput?.addEventListener("change", updateLeaveDuration);
  endDateInput?.addEventListener("change", updateLeaveDuration);
  reasonInput?.addEventListener("input", () => {
    if (reasonCount) reasonCount.textContent = String(reasonInput.value.length);
  });

  applyForm?.addEventListener("submit", async (e) => {
    e.preventDefault();
    if (endDateInput.value < startDateInput.value) {
      showToast(
        "The last day must be the same as or later than the first day.",
        "error",
      );
      return;
    }
    const submitBtn = applyForm.querySelector('button[type="submit"]');
    const originalText = submitBtn.textContent;
    submitBtn.disabled = true;
    submitBtn.textContent = "Submitting...";

    const body = {
      startDate: applyForm.elements.startDate.value,
      endDate: applyForm.elements.endDate.value,
      leaveType: applyForm.elements.leaveType.value,
      reason: applyForm.elements.reason.value.trim(),
    };

    try {
      const response = await fetch("/teacher-leaves", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(body),
      });
      const data = await response.json().catch(() => ({}));
      if (response.ok && data.success !== false) {
        showToast("Leave request submitted successfully!", "success");
        applyDialog?.close();
        window.location.reload();
      } else {
        showToast(
          data.message || "Could not submit leave application.",
          "error",
        );
      }
    } catch (_) {
      showToast("Network error.", "error");
    } finally {
      submitBtn.disabled = false;
      submitBtn.textContent = originalText;
    }
  });

  // Approve / Reject Leave Actions
  document.querySelectorAll("[data-approve-leave]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const id = btn.dataset.id;
      try {
        const response = await fetch(`/teacher-leaves/${id}/status`, {
          method: "PUT",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ status: "APPROVED" }),
        });
        if (response.ok) {
          showToast("Leave approved!", "success");
          window.location.reload();
        } else {
          showToast("Could not approve leave.", "error");
        }
      } catch (_) {
        showToast("Network error.", "error");
      }
    });
  });

  document.querySelectorAll("[data-reject-leave]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const id = btn.dataset.id;
      try {
        const response = await fetch(`/teacher-leaves/${id}/status`, {
          method: "PUT",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ status: "REJECTED" }),
        });
        if (response.ok) {
          showToast("Leave rejected.", "error");
          window.location.reload();
        } else {
          showToast("Could not reject leave.", "error");
        }
      } catch (_) {
        showToast("Network error.", "error");
      }
    });
  });

  document
    .querySelector("[data-refresh-leaves]")
    ?.addEventListener("click", () => window.location.reload());
})();
