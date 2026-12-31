/* Small shared building blocks for the administration screens. */
(() => {
  const el = (tag, text, className) => {
    const node = document.createElement(tag);
    if (text != null) node.textContent = text;
    if (className) node.className = className;
    return node;
  };
  async function request(path, options = {}) {
    const response = await fetch("/api" + path, {
      credentials: "same-origin",
      ...options,
      headers: {
        Accept: "application/json",
        ...(options.body && !(options.body instanceof FormData)
          ? { "Content-Type": "application/json" }
          : {}),
        ...options.headers,
      },
    });
    const result = await response.json().catch(() => null);
    if (!response.ok || result?.success === false)
      throw new Error(result?.message || `Request failed (${response.status})`);
    return result && Object.hasOwn(result, "data") ? result.data : result;
  }
  function workspace(title, subtitle) {
    const root = document.querySelector("[data-api-path]");
    if (!root) return null;
    const panel = root.querySelector(".module-panel");
    panel.replaceChildren();
    panel.classList.add("admin-workspace");
    const heading = el("header", null, "admin-heading");
    const copy = el("div");
    copy.append(el("h2", title), el("p", subtitle));
    heading.append(copy);
    const message = el("div", null, "module-feedback");
    message.hidden = true;
    message.setAttribute("role", "status");
    const content = el("div", null, "admin-content");
    panel.append(heading, message, content);
    const notify = (text, error = false) => {
      if (window.showToast) {
        window.showToast(text, error ? "error" : "success");
      } else {
        message.textContent = text;
        message.classList.toggle("error", error);
        message.hidden = false;
      }
    };
    return { root, panel, heading, content, notify };
  }
  const button = (text, callback, primary = false) => {
    const node = el(
      "button",
      text,
      primary ? "btn primary-button" : "btn secondary-button",
    );
    node.type = "button";
    node.addEventListener("click", async () => {
      node.disabled = true;
      try {
        await callback();
      } finally {
        node.disabled = node.dataset.lockDisabled === "true";
      }
    });
    return node;
  };
  function field(label, name, value = "", type = "text", required = false) {
    const host = el("label", null, "admin-field");
    host.append(el("span", label));
    const input = el(type === "textarea" ? "textarea" : "input");
    input.name = name;
    if (type !== "textarea") input.type = type;
    if (type === "checkbox") input.checked = Boolean(value);
    else input.value = value ?? "";
    input.required = required;
    host.append(input);
    return host;
  }
  function select(label, rows, value = "") {
    const host = el("label", null, "admin-field");
    host.append(el("span", label));
    const input = el("select");
    for (const [id, title] of rows) {
      const option = el("option", title);
      option.value = id;
      input.append(option);
    }
    input.value = String(value);
    host.append(input);
    return { host, input };
  }
  function table(headers, rows) {
    const wrap = el("div", null, "admin-table-wrap");
    const table = el("table", null, "module-table");
    const head = el("thead");
    const tr = el("tr");
    headers.forEach((text) => tr.append(el("th", text)));
    head.append(tr);
    const body = el("tbody");
    rows.forEach((cells) => {
      const row = el("tr");
      cells.forEach((value) => {
        const td = el("td");
        if (value instanceof Node) td.append(value);
        else td.textContent = value ?? "—";
        row.append(td);
      });
      body.append(row);
    });
    table.append(head, body);
    wrap.append(table);
    return wrap;
  }
  function dialog(title, content, onSave) {
    const modal = el("dialog", null, "module-dialog admin-dialog");
    const form = el("form");
    const header = el("header");
    header.append(
      el("h2", title),
      button("Close", () => modal.close()),
    );
    const error = el("p", null, "module-feedback error");
    error.hidden = true;
    error.setAttribute("role", "alert");
    const footer = el("footer");
    footer.append(button("Cancel", () => modal.close()));
    const save = el("button", "Save", "btn primary-button");
    save.type = "submit";
    footer.append(save);
    form.append(header, content, error, footer);
    modal.append(form);
    document.body.append(modal);
    form.addEventListener("submit", async (event) => {
      event.preventDefault();
      if (!form.reportValidity()) return;
      save.disabled = true;
      error.hidden = true;
      try {
        await onSave(form);
        modal.close();
      } catch (e) {
        error.textContent = e.message;
        error.hidden = false;
      } finally {
        save.disabled = false;
      }
    });
    modal.addEventListener("close", () => modal.remove());
    modal.showModal();
    return modal;
  }
  function details(title, data) {
    const modal = el("dialog", null, "module-dialog admin-dialog");
    const header = el("header");
    header.append(
      el("h2", title),
      button("Close", () => modal.close()),
    );
    const body = el("div", null, "admin-detail");
    function render(value) {
      if (Array.isArray(value)) {
        const list = el("ul");
        value.forEach((item) => {
          const li = el("li");
          li.append(render(item));
          list.append(li);
        });
        return list;
      }
      if (value && typeof value === "object") {
        const list = el("dl");
        Object.entries(value).forEach(([key, item]) => {
          list.append(el("dt", key.replaceAll("_", " ")));
          const dd = el("dd");
          dd.append(render(item));
          list.append(dd);
        });
        return list;
      }
      return el("span", String(value ?? "—"));
    }
    body.append(render(data));
    modal.append(header, body);
    document.body.append(modal);
    modal.addEventListener("close", () => modal.remove());
    modal.showModal();
  }
  const permissionButton = (permission, ...args) =>
    window.EllifoPermissions.guard(button(...args), permission);
  window.EllifoAdmin = {
    el,
    request,
    workspace,
    button,
    permissionButton,
    field,
    select,
    table,
    dialog,
    details,
  };
})();
