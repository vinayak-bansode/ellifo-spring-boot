(() => {
  const page = document.querySelector("[data-api-path]");
  if (!page) return;
  const body = page.querySelector("[data-module-body]");
  const head = page.querySelector("[data-module-head]");
  const wrap = page.querySelector("[data-module-table-wrap]");
  const loading = page.querySelector("[data-module-loading]");
  const empty = page.querySelector("[data-module-empty]");
  const feedback = page.querySelector("[data-module-feedback]");
  const dialog = document.querySelector("[data-module-dialog]");
  const form = dialog?.querySelector("[data-module-form]");
  if (!dialog || !form) return;
  const ruleSelect = form.elements.namedItem('rule');
  const customRuleField = form.querySelector('[data-fee-custom-rule]');
  const customRule = form.elements.namedItem('rule_custom');
  function syncRuleField() {
    const custom = ruleSelect.value === '__custom__';
    customRuleField.hidden = !custom;
    customRule.required = custom;
  }
  function setRule(value = '') {
    const known = [...ruleSelect.options].some(option => option.value === value && value !== '__custom__');
    ruleSelect.value = known ? value : '__custom__';
    customRule.value = known ? '' : value;
    syncRuleField();
    ruleSelect.dispatchEvent(new Event('ellifo:sync'));
  }
  ruleSelect.addEventListener('change', syncRuleField);
  let feeStructures = [];
  let editingFeeStructureId = null;
  let searchText = "";
  let currentPage = 1;
  const pageSizeSelect = page.querySelector("[data-module-page-size]");
  const pagination = page.querySelector("[data-module-pagination]");
  const pageSummary = page.querySelector("[data-module-page-summary]");
  const pageLabel = page.querySelector("[data-module-page-label]");
  const previousButton = page.querySelector("[data-module-previous]");
  const nextButton = page.querySelector("[data-module-next]");
  const moreMenu = page.querySelector("[data-fee-more]");

  async function responseData(response) {
    const result = await response.json().catch(() => null);
    if (!response.ok || result?.success === false)
      throw new Error(
        result?.message || `Request failed (${response.status}).`,
      );
    return result?.data ?? result;
  }

  function showMessage(value, isError = false) {
    feedback.textContent = value;
    feedback.classList.toggle("error", isError);
    feedback.hidden = false;
  }

  async function copyStructure(fee, name = `Copy of ${fee.fee_name}`) {
    return responseData(
      await fetch("/api/fee/structure", {
        method: "POST",
        credentials: "same-origin",
        headers: {
          Accept: "application/json",
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          fee_name: name,
          amount: Number(fee.amount) || 0,
          rule: fee.rule || "",
          is_active: fee.is_active !== false,
        }),
      }),
    );
  }

  function renderFeeStructures() {
    head.innerHTML =
      "<tr><th>Fee name</th><th>Amount</th><th>Rule</th><th>Status</th><th>Actions</th></tr>";
    body.replaceChildren();
    const visibleFees = feeStructures.filter((fee) =>
      [fee.fee_name, fee.rule, fee.is_active ? "active" : "inactive"]
        .join(" ")
        .toLowerCase()
        .includes(searchText),
    );
    const pageSize = Math.max(1, Number(pageSizeSelect?.value) || 10);
    const totalPages = Math.max(1, Math.ceil(visibleFees.length / pageSize));
    currentPage = Math.min(currentPage, totalPages);
    const firstIndex = (currentPage - 1) * pageSize;
    visibleFees.slice(firstIndex, firstIndex + pageSize).forEach((fee) => {
      const tr = document.createElement("tr");
      [
        fee.fee_name,
        fee.amount,
        fee.rule,
        fee.is_active ? "Active" : "—",
      ].forEach((value) => {
        const td = document.createElement("td");
        td.textContent = value == null || value === "" ? "—" : String(value);
        tr.append(td);
      });
      const actions = document.createElement("td");
      actions.className = "fee-row-action-cell";
      const actionGroup = document.createElement("div");
      actionGroup.className = "fee-row-actions";
      const edit = document.createElement("button"); window.EllifoPermissions.guard(edit, 'EDIT_FEE');
      edit.type = "button";
      edit.className = "secondary-button";
      edit.textContent = "Edit";
      edit.addEventListener("click", () => {
        editingFeeStructureId = fee.id;
        form.reset();
        form.elements.namedItem("fee_name").value = fee.fee_name ?? "";
        form.elements.namedItem("amount").value = fee.amount ?? "";
        setRule(fee.rule ?? "");
        form.elements.namedItem("is_active").checked = Boolean(fee.is_active);
        dialog.querySelector("[data-module-dialog-title]").textContent =
          "Edit fee structure";
        dialog.showModal();
      });
      const copy = document.createElement("button"); window.EllifoPermissions.guard(copy, "CREATE_FEE");
      copy.type = "button";
      copy.className = "secondary-button";
      copy.textContent = "Copy";
      copy.setAttribute("aria-label", `Copy ${fee.fee_name}`);
      copy.addEventListener("click", async () => {
        copy.disabled = true;
        try {
          await copyStructure(fee);
          showMessage(`Copied “${fee.fee_name}”.`);
          await loadFeeStructures();
        } catch (error) {
          showMessage(error.message, true);
        } finally {
          copy.disabled = false;
        }
      });
      const remove = document.createElement("button"); window.EllifoPermissions.guard(remove, 'DELETE_FEE');
      remove.type = "button";
      remove.className = "secondary-button danger";
      remove.textContent = "Delete";
      remove.addEventListener("click", async () => {
        if (!window.confirm(`Delete fee structure “${fee.fee_name}”?`)) return;
        remove.disabled = true;
        try {
          await responseData(
            await fetch(`/api/fee/structure/${encodeURIComponent(fee.id)}`, {
              method: "DELETE",
              credentials: "same-origin",
              headers: { Accept: "application/json" },
            }),
          );
          showMessage("Fee structure deleted.");
          await loadFeeStructures();
        } catch (error) {
          showMessage(error.message, true);
        } finally {
          remove.disabled = false;
        }
      });
      actionGroup.append(edit, copy, remove);
      actions.append(actionGroup);
      tr.append(actions);
      body.append(tr);
    });
    const hasRows = visibleFees.length > 0;
    wrap.hidden = !hasRows;
    empty.hidden = hasRows;
    const emptyTitle = empty.querySelector("[data-module-empty-title]");
    const emptyCopy = empty.querySelector("[data-module-empty-copy]");
    if (emptyTitle)
      emptyTitle.textContent = searchText
        ? "No matching fee structures"
        : "No fee structures yet";
    if (emptyCopy)
      emptyCopy.textContent = searchText
        ? "Try another fee name or billing rule."
        : "Create a fee structure to start assigning charges to students.";
    page.querySelector("[data-module-data-view]").hidden = false;
    if (pagination) {
      pagination.hidden = visibleFees.length === 0;
      const start = visibleFees.length ? firstIndex + 1 : 0;
      const end = Math.min(firstIndex + pageSize, visibleFees.length);
      if (pageSummary) pageSummary.textContent = `Showing ${start}–${end} of ${visibleFees.length} fee structures`;
      if (pageLabel) pageLabel.textContent = `Page ${currentPage} of ${totalPages}`;
      if (previousButton) previousButton.disabled = currentPage <= 1;
      if (nextButton) nextButton.disabled = currentPage >= totalPages;
    }
  }

  async function loadFeeStructures() {
    loading.hidden = false;
    try {
      const result = await responseData(
        await fetch("/api/fee/structure", {
          credentials: "same-origin",
          headers: { Accept: "application/json" },
        }),
      );
      feeStructures = Array.isArray(result) ? result : [];
      renderFeeStructures();
    } catch (error) {
      showMessage(error.message, true);
      wrap.hidden = true;
      empty.hidden = false;
    } finally {
      loading.hidden = true;
    }
  }

  form.addEventListener("submit", async (event) => {
    event.preventDefault();
    if (!form.reportValidity()) return;
    const save = form.querySelector("[data-module-dialog-save]");
    save.disabled = true;
    try {
      const payload = Object.fromEntries(new FormData(form).entries());
      payload.rule = ruleSelect.value === '__custom__' ? customRule.value.trim() : ruleSelect.value;
      delete payload.rule_custom;
      payload.amount = Number(payload.amount);
      payload.is_active = form.elements.namedItem("is_active").checked;
      const editing = editingFeeStructureId != null;
      await responseData(
        await fetch(
          editing
            ? `/api/fee/structure/${encodeURIComponent(editingFeeStructureId)}`
            : "/api/fee/structure",
          {
            method: editing ? "PUT" : "POST",
            credentials: "same-origin",
            headers: {
              Accept: "application/json",
              "Content-Type": "application/json",
            },
            body: JSON.stringify(payload),
          },
        ),
      );
      dialog.close();
      showMessage(
        editing ? "Fee structure updated." : "Fee structure created.",
      );
      await loadFeeStructures();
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
  add.textContent = "Add fee structure";
  add.addEventListener("click", () => {
    editingFeeStructureId = null;
    form.reset();
    setRule();
    dialog.querySelector("[data-module-dialog-title]").textContent =
      "Add fee structure";
    dialog.showModal();
  });
  page
    .querySelector("[data-module-refresh]")
    ?.addEventListener("click", loadFeeStructures);
  dialog
    .querySelector("[data-module-dialog-close]")
    ?.addEventListener("click", () => dialog.close());
  dialog
    .querySelector("[data-module-dialog-cancel]")
    ?.addEventListener("click", () => dialog.close());
  page
    .querySelector("[data-module-search]")
    ?.addEventListener("input", (event) => {
      searchText = event.target.value.trim().toLowerCase();
      currentPage = 1;
      renderFeeStructures();
    });
  pageSizeSelect?.addEventListener("change", () => {
    currentPage = 1;
    renderFeeStructures();
  });
  previousButton?.addEventListener("click", () => {
    currentPage = Math.max(1, currentPage - 1);
    renderFeeStructures();
  });
  nextButton?.addEventListener("click", () => {
    currentPage += 1;
    renderFeeStructures();
  });
  moreMenu?.querySelectorAll(".fee-structure-menu button").forEach((button) =>
    button.addEventListener("click", () => {
      if (button.matches("[data-fee-import-button]")) return;
      moreMenu.open = false;
    }),
  );
  document.addEventListener("click", (event) => {
    if (moreMenu?.open && !moreMenu.contains(event.target)) moreMenu.open = false;
  });
  page.querySelector("[data-fee-template]")?.addEventListener("click", () => {
    window.location.href = "/api/fee/template";
  });
  const importButton = page.querySelector("[data-fee-import-button]");
  const importInput = page.querySelector("[data-fee-import]");
  importButton?.addEventListener("click", () => importInput?.click());
  importInput?.addEventListener("change", async () => {
    const file = importInput.files?.[0];
    if (!file) return;
    const data = new FormData();
    data.append("file", file);
    importButton.disabled = true;
    try {
      await responseData(
        await fetch("/api/fee/import", {
          method: "POST",
          credentials: "same-origin",
          headers: { Accept: "application/json" },
          body: data,
        }),
      );
      showMessage(`${file.name} imported successfully.`);
      if (moreMenu) moreMenu.open = false;
      await loadFeeStructures();
    } catch (error) {
      showMessage(error.message, true);
    } finally {
      importButton.disabled = false;
      importInput.value = "";
    }
  });
  page.querySelector("[data-module-export]")?.addEventListener("click", () => {
    window.location.href = "/api/fee/export";
  });
  page.querySelector("[data-fee-copy-all]")?.addEventListener("click", async (event) => {
    const button = event.currentTarget;
    const sourceStructures = feeStructures.filter((fee) => !String(fee.fee_name || "").startsWith("Copy of "));
    if (!sourceStructures.length) {
      showMessage("There are no fee structures to copy.");
      return;
    }
    if (!window.confirm(`Copy all ${sourceStructures.length} original fee structures?`)) return;
    button.disabled = true;
    let copied = 0;
    try {
      for (const fee of sourceStructures) {
        await copyStructure(fee);
        copied += 1;
      }
      showMessage(`${copied} fee structures copied.`);
      await loadFeeStructures();
    } catch (error) {
      showMessage(`${copied} copied. ${error.message}`, true);
      await loadFeeStructures();
    } finally {
      button.disabled = false;
    }
  });
  loadFeeStructures();
})();
