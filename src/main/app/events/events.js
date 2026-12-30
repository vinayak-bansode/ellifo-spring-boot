(() => {
  const page = document.querySelector('[data-page-path="/events"]') || document.querySelector('[data-api-path]');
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
  const typeFilter = $('[data-event-type-filter]') || $('[data-module-type]');
  const pageSize = $('[data-module-page-size]') || $('[data-module-limit]');
  const pagination = $('[data-module-pagination]');
  const pageSummary = $('[data-module-page-summary]') || $('[data-module-range]');
  const pageLabel = $('[data-module-page-label]') || $('[data-module-count]');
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
    if (feedback) {
      feedback.textContent = message;
      feedback.classList.toggle('error', isError);
      feedback.hidden = false;
    }
  }

  function formatDate(value) {
    if (!value) return '—';
    const str = String(value).trim();
    const isoDateMatch = str.match(/^(\d{4})-(\d{2})-(\d{2})/);
    if (isoDateMatch) {
      const year = isoDateMatch[1];
      const monthIdx = parseInt(isoDateMatch[2], 10) - 1;
      const day = parseInt(isoDateMatch[3], 10);
      const months = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
      if (monthIdx >= 0 && monthIdx < 12) {
        return `${day} ${months[monthIdx]} ${year}`;
      }
    }
    const date = new Date(value);
    return Number.isNaN(date.valueOf())
      ? str
      : new Intl.DateTimeFormat('en-GB', { day: '2-digit', month: 'short', year: 'numeric' }).format(date);
  }

  function visibleEvents() {
    const query = search ? search.value.trim().toLocaleLowerCase() : '';
    const filterVal = typeFilter ? typeFilter.value : 'all';
    return events.filter((event) => {
      if (filterVal && filterVal !== 'all' && String(event.type).toLowerCase() !== filterVal.toLowerCase()) return false;
      return [event.title, event.type, event.body, event.location, event.status]
        .some((value) => String(value ?? '').toLocaleLowerCase().includes(query));
    });
  }

  function render() {
    const filtered = visibleEvents();
    const perPage = Math.max(1, Number(pageSize?.value) || 10);
    const pageCount = Math.max(1, Math.ceil(filtered.length / perPage));
    currentPage = Math.min(currentPage, pageCount);
    const start = (currentPage - 1) * perPage;
    const currentRows = filtered.slice(start, start + perPage);
    if (head) head.innerHTML = '<tr><th>Title</th><th>Type</th><th>Start Date</th><th>End Date</th><th>Location</th><th>Status</th><th>Actions</th></tr>';
    if (body) {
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
        [event.type, formatDate(event.start_date), formatDate(event.end_date), event.location, event.status]
          .forEach((value, index) => {
            const cell = document.createElement('td');
            if (index === 4 && value) {
              const badge = document.createElement('span');
              badge.className = `status-badge status-${String(value).toLowerCase()}`;
              badge.textContent = value;
              cell.appendChild(badge);
            } else {
              cell.textContent = value || '—';
            }
            if (index === 0) cell.className = `events-type ${String(event.type || '').toLowerCase()}`;
            row.append(cell);
          });
        const actionsCell = document.createElement('td');
        actionsCell.className = 'events-actions-cell row-actions';
        const edit = document.createElement('a'); window.EllifoPermissions.guard(edit, 'EDIT_EVENT');
        edit.className = 'icon-button action-btn';
        edit.href = `/events/${encodeURIComponent(event.id)}/edit`;
        edit.title = 'Edit event';
        edit.setAttribute('aria-label', 'Edit event');
        edit.innerHTML = '<i class="iconsax icon-edit-copy" aria-hidden="true"></i>';

        const remove = document.createElement('button'); window.EllifoPermissions.guard(remove, 'DELETE_EVENT');
        remove.type = 'button';
        remove.className = 'icon-button action-btn danger-action-btn';
        remove.title = 'Delete event';
        remove.setAttribute('aria-label', 'Delete event');
        remove.innerHTML = '<i class="iconsax icon-trash-copy" aria-hidden="true"></i>';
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
        actionsCell.append(edit, remove);
        row.append(actionsCell);
        body.append(row);
      });
    }
    const hasRows = currentRows.length > 0;
    if (wrap) wrap.hidden = !hasRows;
    if (empty) {
      empty.hidden = filtered.length > 0;
      const emptyTitle = empty.querySelector('[data-module-empty-title]');
      if (emptyTitle) emptyTitle.textContent = events.length ? 'No events match your search' : 'No events or announcements yet';
      const emptyCopy = empty.querySelector('[data-module-empty-copy]');
      if (emptyCopy) emptyCopy.textContent = events.length ? 'Try a different search term.' : 'Create an event or announcement to publish to the calendar.';
    }
    if (pagination) pagination.hidden = filtered.length === 0;
    if (pageSummary) pageSummary.textContent = filtered.length ? `Showing ${start + 1}–${Math.min(start + perPage, filtered.length)} of ${filtered.length} items` : 'No events match your search';
    if (pageLabel) pageLabel.textContent = `Page ${currentPage} of ${pageCount}`;
    if (previous) previous.disabled = currentPage <= 1;
    if (next) next.disabled = currentPage >= pageCount;
    if (dataView) dataView.hidden = false;
  }

  async function load() {
    if (loading) loading.hidden = false;
    if (feedback) feedback.hidden = true;
    try {
      const result = await request(page.dataset.apiPath || '/api/academic-planner/list?type=All&page=1&limit=500');
      events = rowsFrom(result).filter((event) => ['event', 'announcement'].includes(String(event.type || '').toLowerCase()));
      currentPage = 1;
      render();
    } catch (error) {
      notify(error.message, true);
      if (wrap) wrap.hidden = true;
      if (empty) {
        empty.hidden = false;
        const emptyTitle = empty.querySelector('[data-module-empty-title]');
        if (emptyTitle) emptyTitle.textContent = 'Could not load events';
        const emptyCopy = empty.querySelector('[data-module-empty-copy]');
        if (emptyCopy) emptyCopy.textContent = error.message;
      }
      if (dataView) dataView.hidden = false;
    } finally {
      if (loading) loading.hidden = true;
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

  document.addEventListener('click', (event) => {
    const addBtn = event.target.closest('[data-module-add]');
    if (addBtn) {
      event.preventDefault();
      window.location.assign('/events/new');
    }
  });

  document.querySelector('[data-module-refresh]')?.addEventListener('click', load);
  search?.addEventListener('input', () => { currentPage = 1; render(); });
  typeFilter?.addEventListener('change', () => { currentPage = 1; render(); });
  pageSize?.addEventListener('change', () => { currentPage = 1; render(); });
  previous?.addEventListener('click', () => { currentPage = Math.max(1, currentPage - 1); render(); });
  next?.addEventListener('click', () => { currentPage += 1; render(); });
  $('[data-module-export]')?.addEventListener('click', exportEvents);
  load();
})();
