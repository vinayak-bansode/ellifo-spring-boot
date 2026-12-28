(() => {
  const page = document.querySelector("[data-api-path]");
  if (!page) return;
  const head = page.querySelector("[data-module-head]"),
    body = page.querySelector("[data-module-body]");
  const loading = page.querySelector("[data-module-loading]"),
    empty = page.querySelector("[data-module-empty]");
  const wrap = page.querySelector("[data-module-table-wrap]"),
    feedback = page.querySelector("[data-module-feedback]");
  async function loadFeeSummary() {
    loading.hidden = false;
    try {
      const response = await fetch("/api/fee/summary", {
        credentials: "same-origin",
        headers: { Accept: "application/json" },
      });
      const result = await response.json().catch(() => null);
      if (!response.ok || result?.success === false)
        throw new Error(
          result?.message || `Request failed (${response.status}).`,
        );
      const summary = result?.data ?? {};
      head.innerHTML = "<tr><th>Measure</th><th>Value</th></tr>";
      body.replaceChildren();
      Object.entries(summary).forEach(([key, value]) => {
        const tr = document.createElement("tr");
        const label = document.createElement("td");
        label.textContent = key
          .replace(/([A-Z])/g, " $1")
          .replace(/[_-]+/g, " ");
        const amount = document.createElement("td");
        amount.textContent =
          value == null
            ? "—"
            : typeof value === "object"
              ? JSON.stringify(value)
              : String(value);
        tr.append(label, amount);
        body.append(tr);
      });
      wrap.hidden = Object.keys(summary).length === 0;
      empty.hidden = Object.keys(summary).length > 0;
      page.querySelector("[data-module-data-view]").hidden = false;
    } catch (error) {
      feedback.textContent = error.message;
      feedback.classList.add("error");
      feedback.hidden = false;
      wrap.hidden = true;
      empty.hidden = false;
    } finally {
      loading.hidden = true;
    }
  }
  page
    .querySelector("[data-module-refresh]")
    ?.addEventListener("click", loadFeeSummary);
  loadFeeSummary();
})();
