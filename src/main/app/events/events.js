(() => {
  const page = document.querySelector('[data-page-path="/events"]');
  if (!page) return;
  const $ = (selector) => page.querySelector(selector);
  const head = $('[data-module-head]');
  const body = $('[data-module-body]');
  const loading = $('[data-module-loading]');
  const empty = $('[data-module-empty]');
  const wrap = $('[data-module-table-wrap]');
  const feedback = $('[data-module-feedback]');
  const dataView = $('[data-module-data-view]');
  const search = $('[data-module-search]');
  const typeFilter = $('[data-event-type-filter]');
  const pageSize = $('[data-module-page-size]');
  const pagination = $('[data-module-pagination]');
  const pageSummary = $('[data-module-page-summary]');
  const pageLabel = $('[data-module-page-label]');
  const previous = $('[data-module-previous]');
  const next = $('[data-module-next]');
  let events = [];
  let currentPage = 1;

  async function request(url, options = {}) {
    const endpoint = url.startsWith('/api/') ? url : `/api${url.startsWith('/') ? url : `/${url}`}`;
    const response = await fetch(endpoint, {
      credentials: 'same-origin',
      headers: { Accept: 'application/json', ...(options.body ? { 'Content-Type': 'application/json' } : {}) },
      ...options,
    });
    const payload = await response.json().catch(() => null);
    if (!response.ok || payload?.success === false) throw new Error(payload?.message || `Request failed (${response.status}).`);
    return payload?.data ?? payload;
  }

  function rowsFrom(value) {
    if (Array.isArray(value)) return value;
    if (!value || typeof value !== 'object') return [];
    for (const key of ['data', 'items', 'content', 'results', 'records', 'rows']) {
      const rows = rowsFrom(value[key]);
      if (rows.length) return rows;
    }
    return [];
  }

  function notify(message, isError = false) {
    if (typeof window.showToast === 'function') {
      window.showToast(message, isError ? 'error' : 'success');
      return;
    }
    feedback.textContent = message;
    feedback.classList.toggle('error', isError);
    feedback.hidden = false;
  }

  function dateLabel(value) {
    if (!value) return '—';
    const date = new Date(value);
    return Number.isNaN(date.valueOf())
      ? String(value)
      : new Intl.DateTimeFormat(undefined, { month: 'short', day: 'numeric', year: 'numeric' }).format(date);
  }

  function visibleEvents() {
    const query = search.value.trim().toLocaleLowerCase();
    return events.filter((event) => {
      if (typeFilter.value !== 'all' && event.type !== typeFilter.value) return false;
      return [event.title, event.type, event.body, event.location, event.status]
        .some((value) => String(value ?? '').toLocaleLowerCase().includes(query));
    });
  }

  function render() {
    const filtered = visibleEvents();
    const perPage = Math.max(1, Number(pageSize.value) || 10);
    const pageCount = Math.max(1, Math.ceil(filtered.length / perPage));
    currentPage = Math.min(currentPage, pageCount);
    const start = (currentPage - 1) * perPage;
    const currentRows = filtered.slice(start, start + perPage);
    head.innerHTML = '<tr><th>Title</th><th>Type</th><th>Start</th><th>End</th><th>Location</th><th>Status</th><th>Actions</th></tr>';
    body.replaceChildren();
    currentRows.forEach((event) => {
      const row = document.createElement('tr');
      const titleCell = document.createElement('td');
      titleCell.className = 'events-title-cell';
      const title = document.createElement('a');
      title.className = 'events-title-link';
      title.href = `/events/${encodeURIComponent(event.id)}`;
      title.textContent = event.title || 'Untitled';
      titleCell.append(title);
      if (event.body) {
        const details = document.createElement('small');
        details.textContent = new DOMParser().parseFromString(String(event.body), 'text/html').body.textContent.trim();
        titleCell.append(details);
      }
      row.append(titleCell);
      [event.type, dateLabel(event.start_date), dateLabel(event.end_date), event.location, event.status]
        .forEach((value, index) => {
          const cell = document.createElement('td');
          cell.textContent = value || '—';
          if (index === 0) cell.className = `events-type ${String(event.type || '').toLowerCase()}`;
          if (index === 4) cell.className = `events-status ${String(event.status || '').toLowerCase()}`;
          row.append(cell);
        });
      const actionsCell = document.createElement('td');
      actionsCell.className = 'events-actions-cell';
      const actions = document.createElement('div');
      actions.className = 'events-row-actions';
      const edit = document.createElement('a');
      edit.className = 'events-action';
      edit.href = `/events/${encodeURIComponent(event.id)}/edit`;
      edit.textContent = 'Edit';
      const remove = document.createElement('button');
      remove.type = 'button';
      remove.className = 'events-action danger';
      remove.textContent = 'Delete';
      remove.addEventListener('click', async () => {
        if (!window.confirm(`Delete “${event.title}”?`)) return;
        remove.disabled = true;
        try {
          await request(`/api/academic-planner/delete?ids=${encodeURIComponent(event.id)}`, { method: 'DELETE' });
          notify('Event or announcement deleted.');
          await load();
        } catch (error) {
          notify(error.message, true);
        } finally {
          remove.disabled = false;
        }
      });
      actions.append(edit, remove);
      actionsCell.append(actions);
      row.append(actionsCell);
      body.append(row);
    });
    const hasRows = currentRows.length > 0;
    wrap.hidden = !hasRows;
    empty.hidden = filtered.length > 0;
    empty.querySelector('[data-module-empty-title]').textContent = events.length
      ? 'No events match your search'
      : 'No events or announcements yet';
    empty.querySelector('[data-module-empty-copy]').textContent = events.length
      ? 'Try a different search term.'
      : 'Add an event or announcement to share it with your school.';
    pagination.hidden = filtered.length === 0;
    pageSummary.textContent = filtered.length
      ? `Showing ${start + 1}–${Math.min(start + perPage, filtered.length)} of ${filtered.length} items`
      : 'No events match your search';
    pageLabel.textContent = `Page ${currentPage} of ${pageCount}`;
    previous.disabled = currentPage <= 1;
    next.disabled = currentPage >= pageCount;
    dataView.hidden = false;
  }

  async function load() {
    loading.hidden = false;
    feedback.hidden = true;
    try {
      const result = await request(page.dataset.apiPath || '/api/academic-planner/list?type=All&page=1&limit=500');
      events = rowsFrom(result).filter((event) => ['event', 'announcement'].includes(String(event.type || '').toLowerCase()));
      currentPage = 1;
      render();
    } catch (error) {
      notify(error.message, true);
      wrap.hidden = true;
      empty.hidden = false;
      empty.querySelector('[data-module-empty-title]').textContent = 'Could not load events';
      empty.querySelector('[data-module-empty-copy]').textContent = error.message;
      dataView.hidden = false;
    } finally {
      loading.hidden = true;
    }
  }

  function exportEvents() {
    const columns = ['Title', 'Type', 'Details', 'Start date', 'End date', 'Location', 'Status'];
    const quote = (value) => `"${String(value ?? '').replaceAll('"', '""')}"`;
    const rows = [columns, ...visibleEvents().map((event) => [
      event.title, event.type, event.body, event.start_date, event.end_date, event.location, event.status,
    ])];
    const url = URL.createObjectURL(new Blob([`\ufeff${rows.map((row) => row.map(quote).join(',')).join('\r\n')}`], { type: 'text/csv;charset=utf-8' }));
    const link = document.createElement('a');
    link.href = url;
    link.download = 'events-and-announcements.csv';
    link.click();
    URL.revokeObjectURL(url);
  }

  $('[data-module-add]').addEventListener('click', () => window.location.assign('/events/new'));
  document.querySelector('[data-module-refresh]')?.addEventListener('click', load);
  search.addEventListener('input', () => { currentPage = 1; render(); });
  typeFilter.addEventListener('change', () => { currentPage = 1; render(); });
  pageSize.addEventListener('change', () => { currentPage = 1; render(); });
  previous.addEventListener('click', () => { currentPage = Math.max(1, currentPage - 1); render(); });
  next.addEventListener('click', () => { currentPage += 1; render(); });
  $('[data-module-export]').addEventListener('click', exportEvents);
  load();
})();
