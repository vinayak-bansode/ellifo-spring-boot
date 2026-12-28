(() => {
  const page = document.querySelector("[data-api-path]");
  if (!page) return;
  const head = page.querySelector("[data-module-head]"),
    body = page.querySelector("[data-module-body]");
  const loading = page.querySelector("[data-module-loading]"),
    empty = page.querySelector("[data-module-empty]");
  const wrap = page.querySelector("[data-module-table-wrap]"),
    feedback = page.querySelector("[data-module-feedback]");
  const dialog = page.querySelector("[data-module-dialog]"),
    form = page.querySelector("[data-module-form]");
  let configs = [],
    editingConfigId = null;
  async function json(response) {
    const data = await response.json().catch(() => null);
    if (!response.ok || data?.success === false)
      throw new Error(data?.message || `Request failed (${response.status}).`);
    return data?.data ?? data;
  }
  function notify(text, error = false) {
    feedback.textContent = text;
    feedback.classList.toggle("error", error);
    feedback.hidden = false;
  }
  function renderConfigs() {
    head.innerHTML =
      "<tr><th>Type</th><th>Description</th><th>Status</th><th>Actions</th></tr>";
    body.replaceChildren();
    configs.forEach((item) => {
      const tr = document.createElement("tr");
      [
        item.config_type,
        item.description,
        item.is_active ? "Active" : "Inactive",
      ].forEach((value) => {
        const td = document.createElement("td");
        td.textContent = value == null ? "—" : String(value);
        tr.append(td);
      });
      const actions = document.createElement("td");
      const edit = document.createElement("button");
      edit.type = "button";
      edit.className = "secondary-button";
      edit.textContent = "Edit";
      edit.addEventListener("click", () => {
        editingConfigId = item.id;
        form.reset();
        form.elements.namedItem("config_type").value = item.config_type ?? "";
        form.elements.namedItem("config_data").value = JSON.stringify(
          item.config_data ?? {},
          null,
          2,
        );
        form.elements.namedItem("description").value = item.description ?? "";
        form.elements.namedItem("is_active").checked = Boolean(item.is_active);
        page.querySelector("[data-module-dialog-title]").textContent =
          "Edit configuration";
        dialog.showModal();
      });
      const toggle = document.createElement("button");
      toggle.type = "button";
      toggle.className = "secondary-button";
      toggle.textContent = item.is_active ? "Deactivate" : "Activate";
      toggle.addEventListener("click", async () => {
        toggle.disabled = true;
        try {
          await json(
            await fetch(
              `/api/configs/${encodeURIComponent(item.id)}/${item.is_active ? "deactivate" : "activate"}`,
              {
                method: "PATCH",
                credentials: "same-origin",
                headers: { Accept: "application/json" },
              },
            ),
          );
          notify(
            item.is_active
              ? "Configuration deactivated."
              : "Configuration activated.",
          );
          await loadConfigs();
        } catch (error) {
          notify(error.message, true);
        } finally {
          toggle.disabled = false;
        }
      });
      const remove = document.createElement("button");
      remove.type = "button";
      remove.className = "secondary-button danger";
      remove.textContent = "Delete";
      remove.addEventListener("click", async () => {
        if (!window.confirm(`Delete configuration ${item.config_type}?`))
          return;
        remove.disabled = true;
        try {
          await json(
            await fetch(`/api/configs/${encodeURIComponent(item.id)}`, {
              method: "DELETE",
              credentials: "same-origin",
              headers: { Accept: "application/json" },
            }),
          );
          notify("Configuration deleted.");
          await loadConfigs();
        } catch (error) {
          notify(error.message, true);
        } finally {
          remove.disabled = false;
        }
      });
      actions.append(edit, toggle, remove);
      tr.append(actions);
      body.append(tr);
    });
    const hasRows = configs.length > 0;
    wrap.hidden = !hasRows;
    empty.hidden = hasRows;
    page.querySelector("[data-module-data-view]").hidden = false;
  }
  async function loadConfigs() {
    loading.hidden = false;
    try {
      const rows = await json(
        await fetch("/api/configs/list", {
          credentials: "same-origin",
          headers: { Accept: "application/json" },
        }),
      );
      configs = Array.isArray(rows) ? rows : [];
      renderConfigs();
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
      const values = Object.fromEntries(new FormData(form).entries());
      let configData;
      try {
        configData = JSON.parse(values.config_data);
      } catch {
        throw new Error("Configuration data must be valid JSON.");
      }
      const payload = {
        config_type: values.config_type,
        config_data: configData,
        description: values.description,
        is_active: form.elements.namedItem("is_active").checked,
        ...(editingConfigId == null ? {} : { id: editingConfigId }),
      };
      const editing = editingConfigId != null;
      await json(
        await fetch(
          editing
            ? `/api/configs/${encodeURIComponent(editingConfigId)}`
            : "/api/configs/create",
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
      notify(editing ? "Configuration updated." : "Configuration created.");
      await loadConfigs();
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
  add.textContent = "Add configuration";
  add.addEventListener("click", () => {
    editingConfigId = null;
    form.reset();
    form.elements.namedItem("config_data").value = "{}";
    page.querySelector("[data-module-dialog-title]").textContent =
      "Add configuration";
    dialog.showModal();
  });
  page
    .querySelector("[data-module-refresh]")
    ?.addEventListener("click", loadConfigs);
  page
    .querySelector("[data-module-dialog-close]")
    ?.addEventListener("click", () => dialog.close());
  page
    .querySelector("[data-module-dialog-cancel]")
    ?.addEventListener("click", () => dialog.close());
  loadConfigs();
})();
