(() => {
  const root = document.querySelector('[data-api-path]');
  if (!root) return;
  const loading = root.querySelector('[data-module-loading]');
  const empty = root.querySelector('[data-module-empty]');
  const emptyTitle = root.querySelector('[data-module-empty-title]');
  const emptyCopy = root.querySelector('[data-module-empty-copy]');
  const wrap = root.querySelector('[data-module-table-wrap]');
  const head = root.querySelector('[data-module-head]');
  const body = root.querySelector('[data-module-body]');
  const feedback = root.querySelector('[data-module-feedback]');

  const readable = (key) => key.replace(/([a-z])([A-Z])/g, '$1 $2').replace(/[_-]+/g, ' ').replace(/^./, (c) => c.toUpperCase());
  const format = (value) => {
    if (value == null || value === '') return '—';
    if (typeof value === 'object') return Array.isArray(value) ? `${value.length} items` : Object.keys(value).length ? '[Details]' : '—';
    if (typeof value === 'boolean') return value ? 'Yes' : 'No';
    return String(value);
  };
  const findRows = (value) => {
    if (Array.isArray(value)) return value;
    if (!value || typeof value !== 'object') return [];
    for (const key of ['data', 'items', 'content', 'results', 'records', 'rows']) {
      if (Array.isArray(value[key])) return value[key];
      if (value[key] && typeof value[key] === 'object') {
        const found = findRows(value[key]);
        if (found.length) return found;
      }
    }
    for (const child of Object.values(value)) {
      if (Array.isArray(child) && child.every((item) => item && typeof item === 'object')) return child;
    }
    return Object.keys(value).length ? [value] : [];
  };
  const showEmpty = (title, copy) => {
    emptyTitle.textContent = title;
    emptyCopy.textContent = copy;
    empty.hidden = false;
    wrap.hidden = true;
  };
  const render = (records) => {
    const rows = records.filter((item) => item && typeof item === 'object' && !Array.isArray(item));
    if (!rows.length) {
      showEmpty('No records yet', 'There are no records to show for the current account.');
      return;
    }
    const preferred = ['id', 'name', 'title', 'code', 'status', 'date', 'createdAt', 'created_at'];
    const keys = [...new Set(rows.flatMap(Object.keys))];
    keys.sort((a, b) => {
      const ai = preferred.indexOf(a), bi = preferred.indexOf(b);
      return (ai < 0 ? 100 : ai) - (bi < 0 ? 100 : bi);
    });
    const columns = keys.slice(0, 8);
    if (!columns.length) {
      showEmpty('Records loaded', 'The service returned records without displayable fields.');
      return;
    }
    head.replaceChildren();
    body.replaceChildren();
    const tr = document.createElement('tr');
    for (const key of columns) {
      const th = document.createElement('th');
      th.scope = 'col';
      th.textContent = readable(key);
      tr.append(th);
    }
    head.append(tr);
    for (const record of rows) {
      const row = document.createElement('tr');
      for (const key of columns) {
        const td = document.createElement('td');
        td.textContent = format(record[key]);
        row.append(td);
      }
      body.append(row);
    }
    empty.hidden = true;
    wrap.hidden = false;
  };
  const load = async () => {
    loading.hidden = false;
    empty.hidden = true;
    wrap.hidden = true;
    feedback.hidden = true;
    try {
      const response = await fetch(`/api${root.dataset.apiPath}`, { headers: { Accept: 'application/json' } });
      const payload = await response.json().catch(() => ({}));
      if (!response.ok || payload.success === false) throw new Error(payload.message || `Could not load records (${response.status}).`);
      const data = payload.data ?? payload;
      render(findRows(data));
    } catch (error) {
      showEmpty('Could not load this page', error.message || 'The data service is unavailable. Try again.');
      feedback.textContent = error.message || 'Request failed';
      feedback.hidden = false;
    } finally {
      loading.hidden = true;
    }
  };
  root.querySelector('[data-module-refresh]')?.addEventListener('click', load);
  load();
})();
