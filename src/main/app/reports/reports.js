(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const loading = page.querySelector('[data-module-loading]');
  const empty = page.querySelector('[data-module-empty]');
  const feedback = page.querySelector('[data-module-feedback]');
  const view = page.querySelector('[data-module-data-view]');
  let grouped = {};
  let categories = [];
  let activeCategory = '';

  const message = (text, error = false) => {
    feedback.textContent = text;
    feedback.classList.toggle('error', error);
    feedback.hidden = false;
  };
  async function request(url) {
    const response = await fetch(url, { credentials: 'same-origin', headers: { Accept: 'application/json' } });
    const result = await response.json().catch(() => null);
    if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`);
    return result?.data ?? result;
  }
  const rows = (value) => Array.isArray(value) ? value : [];
  const label = (key) => String(key || '').replaceAll('_', ' ').replace(/\b\w/g, (char) => char.toUpperCase());

  async function optionRows(endpoint) {
    try {
      const value = await request(endpoint);
      return rows(value?.content ?? value?.items ?? value);
    } catch { return []; }
  }
  async function createFilterDialog(report) {
    const filters = rows(report.filters);
    const dialog = document.createElement('dialog');
    dialog.className = 'module-dialog report-download-dialog';
    const form = document.createElement('form'); form.method = 'dialog';
    const header = document.createElement('header');
    const intro = document.createElement('div');
    intro.append(Object.assign(document.createElement('span'), { className: 'module-eyebrow', textContent: report.category || 'REPORT' }));
    intro.append(Object.assign(document.createElement('h2'), { textContent: report.name || report.title || report.key }));
    header.append(intro);
    const fields = document.createElement('div'); fields.className = 'module-dialog-fields report-filter-fields';
    const years = filters.some((item) => item.type === 'academic_year') ? await optionRows('/api/academic-years/list') : [];
    const standards = filters.some((item) => item.type === 'standard') ? await optionRows('/standards/list') : [];
    for (const filter of filters) {
      const field = document.createElement('label'); field.className = 'module-form-field';
      const title = document.createElement('span'); title.textContent = `${filter.label || label(filter.key)}${filter.required ? ' *' : ''}`;
      let control;
      if (filter.type === 'academic_year' || filter.type === 'standard') {
        control = document.createElement('select');
        control.name = filter.key; control.required = Boolean(filter.required);
        control.add(new Option(`Select ${filter.label || label(filter.key).toLowerCase()}`, ''));
        const items = filter.type === 'academic_year' ? years : standards;
        items.forEach((item) => control.add(new Option(
          filter.type === 'academic_year'
            ? (item.name || item.year_name || item.yearName || `Academic year ${item.id}`)
            : ([item.class_name || item.className || item.name, item.section, item.stream].filter(Boolean).join(" - ") || item.display_name || item.displayName || `Class ${item.id}`),
          item.id,
        )));
      } else if (filter.type === 'date') {
        control = document.createElement('input'); control.type = 'date'; control.name = filter.key; control.required = Boolean(filter.required);
      } else {
        control = document.createElement('input'); control.type = 'number'; control.name = filter.key; control.min = '1'; control.required = Boolean(filter.required);
      }
      field.append(title, control); fields.append(field);
    }
    const error = document.createElement('p'); error.className = 'module-dialog-error'; error.hidden = true;
    const actions = document.createElement('footer');
    const cancel = document.createElement('button'); cancel.type = 'button'; cancel.className = 'btn btn-outline-secondary secondary-button'; cancel.textContent = 'Cancel';
    const download = document.createElement('button'); download.type = 'submit'; download.className = 'btn btn-primary primary-button'; download.textContent = 'Download Excel';
    actions.append(cancel, download); form.append(header, fields, error, actions); dialog.append(form); document.body.append(dialog);
    cancel.addEventListener('click', () => dialog.close());
    dialog.addEventListener('close', () => dialog.remove());
    form.addEventListener('submit', async (event) => {
      event.preventDefault();
      if (!form.reportValidity()) return;
      const params = new URLSearchParams(new FormData(form));
      params.forEach((value, key) => { if (!value) params.delete(key); });
      download.disabled = true; error.hidden = true;
      try {
        const response = await fetch(`/api/reports/download/${encodeURIComponent(report.key)}?${params}`, { credentials: 'same-origin' });
        if (!response.ok) {
          const result = await response.json().catch(() => ({}));
          throw new Error(result.message || `Download failed (${response.status}).`);
        }
        const blob = await response.blob();
        const disposition = response.headers.get('content-disposition') || '';
        const filename = /filename="?([^";]+)"?/i.exec(disposition)?.[1] || `${report.key}.xlsx`;
        const objectUrl = URL.createObjectURL(blob);
        const anchor = document.createElement('a'); anchor.href = objectUrl; anchor.download = filename; anchor.click();
        setTimeout(() => URL.revokeObjectURL(objectUrl), 1000);
        dialog.close();
      } catch (cause) { error.textContent = cause.message; error.hidden = false; }
      finally { download.disabled = false; }
    });
    dialog.showModal();
  }
  function render() {
    view.replaceChildren();
    const toolbar = document.createElement('div'); toolbar.className = 'reports-page-heading';
    const title = document.createElement('div');
    title.append(Object.assign(document.createElement('h2'), { textContent: 'Excel reports' }));
    title.append(Object.assign(document.createElement('p'), { textContent: `${Object.values(grouped).reduce((sum, list) => sum + list.length, 0)} reports available. Choose a category and provide the report filters.` }));
    toolbar.append(title);
    const tabs = document.createElement('nav'); tabs.className = 'reports-category-tabs'; tabs.setAttribute('aria-label', 'Report categories');
    categories.forEach((category) => {
      const button = document.createElement('button'); button.type = 'button'; button.className = activeCategory === category ? 'active' : '';
      button.textContent = `${category} (${(grouped[category] || []).length})`;
      button.setAttribute('aria-pressed', String(activeCategory === category));
      button.addEventListener('click', () => { activeCategory = category; render(); });
      tabs.append(button);
    });
    const grid = document.createElement('div'); grid.className = 'reports-card-grid';
    (grouped[activeCategory] || []).forEach((report) => {
      const card = document.createElement('article'); card.className = 'reports-card';
      const icon = document.createElement('span'); icon.className = 'reports-card-icon'; icon.textContent = 'XLS';
      const copy = document.createElement('div'); copy.className = 'reports-card-copy';
      copy.append(Object.assign(document.createElement('h3'), { textContent: report.name || report.title || report.key }));
      copy.append(Object.assign(document.createElement('p'), { textContent: report.description || 'Download this report as an Excel workbook.' }));
      const meta = document.createElement('small'); meta.textContent = rows(report.filters).length ? `${rows(report.filters).length} report filter${rows(report.filters).length === 1 ? '' : 's'}` : 'No filters';
      copy.append(meta);
      const button = document.createElement('button'); button.type = 'button'; button.className = 'btn btn-primary primary-button'; button.textContent = 'Download Excel';
      button.addEventListener('click', () => createFilterDialog(report));
      card.append(icon, copy, button); grid.append(card);
    });
    view.append(toolbar, tabs, grid);
    view.hidden = false; empty.hidden = grid.children.length > 0;
  }
  async function loadReports() {
    loading.hidden = false; feedback.hidden = true;
    try {
      const result = await request('/api/reports/list');
      grouped = result?.grouped && typeof result.grouped === 'object' ? result.grouped : {};
      categories = Array.isArray(result?.categories) ? result.categories : Object.keys(grouped);
      if (!categories.includes(activeCategory)) activeCategory = categories[0] || '';
      render();
    } catch (error) { message(error.message, true); empty.hidden = false; }
    finally { loading.hidden = true; }
  }
  page.querySelector('[data-module-refresh]')?.addEventListener('click', loadReports);
  page.querySelector('[data-module-export]')?.remove();
  loadReports();
})();
