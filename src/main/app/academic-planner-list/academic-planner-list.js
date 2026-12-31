(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;

  const head = page.querySelector('[data-module-head]');
  const body = page.querySelector('[data-module-body]');
  const loading = page.querySelector('[data-module-loading]');
  const empty = page.querySelector('[data-module-empty]');
  const wrap = page.querySelector('[data-module-table-wrap]');
  const feedback = page.querySelector('[data-module-feedback]');
  const dialog = document.querySelector('[data-module-dialog]');
  const form = document.querySelector('[data-module-form]');

  let events = [];
  let editingEventId = null;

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

  async function request(url, options = {}) {
    const response = await fetch(url, {
      credentials: 'same-origin',
      headers: { Accept: 'application/json', ...(options.body ? { 'Content-Type': 'application/json' } : {}) },
      ...options
    });
    const result = await response.json().catch(() => null);
    if (!response.ok || result?.success === false) {
      throw new Error(result?.message || `Request failed (${response.status}).`);
    }
    return result?.data ?? result;
  }

  function notify(text, error = false) {
    if (window.showToast) {
      window.showToast(text, error ? 'error' : 'success');
      return;
    }
    if (!feedback) return;
    feedback.textContent = text;
    feedback.classList.toggle('error', error);
    feedback.hidden = false;
  }

  function editEvent(row = null) {
    editingEventId = row?.id ?? null;
    if (form) {
      form.reset();
      if (row) {
        for (const [key, value] of Object.entries(row)) {
          const input = form.elements.namedItem(key);
          if (input && typeof value !== 'object' && input.type !== 'checkbox') input.value = value ?? '';
          if (input?.type === 'checkbox') input.checked = Boolean(value);
        }
      }
    }
    const dialogTitle = document.querySelector('[data-module-dialog-title]');
    if (dialogTitle) dialogTitle.textContent = row ? 'Edit event' : 'Add event';
    if (dialog && typeof dialog.showModal === 'function') dialog.showModal();
  }

  function renderEvents() {
    if (head) head.innerHTML = '<tr><th>Title</th><th>Type</th><th>Start Date</th><th>End Date</th><th>Location</th><th>Status</th><th>Actions</th></tr>';
    if (body) {
      body.replaceChildren();
      events.forEach((event) => {
        const tr = document.createElement('tr');

        const fields = [
          { val: event.title },
          { val: event.type },
          { val: formatDate(event.start_date) },
          { val: formatDate(event.end_date) },
          { val: event.location },
          { val: event.status, isStatus: true }
        ];

        fields.forEach((col) => {
          const td = document.createElement('td');
          if (col.isStatus && col.val) {
            const badge = document.createElement('span');
            badge.className = `status-badge status-${String(col.val).toLowerCase()}`;
            badge.textContent = col.val;
            td.appendChild(badge);
          } else {
            td.textContent = col.val ?? '—';
          }
          tr.append(td);
        });

        const actions = document.createElement('td');
        actions.className = 'row-actions';

        const edit = document.createElement('button'); window.EllifoPermissions.guard(edit, 'EDIT_EVENT');
        edit.type = 'button';
        edit.className = 'icon-button action-btn';
        edit.title = 'Edit event';
        edit.setAttribute('aria-label', 'Edit event');
        edit.innerHTML = '<i class="iconsax icon-edit-copy" aria-hidden="true"></i>';
        edit.addEventListener('click', () => editEvent(event));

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
            notify('Event deleted.');
            await loadEvents();
          } catch (error) {
            notify(error.message, true);
          } finally {
            remove.disabled = false;
          }
        });

        actions.append(edit, remove);
        tr.append(actions);
        body.append(tr);
      });
    }
    const hasRows = events.length > 0;
    if (wrap) wrap.hidden = !hasRows;
    if (empty) empty.hidden = hasRows;
    const dataView = page.querySelector('[data-module-data-view]');
    if (dataView) dataView.hidden = false;
  }

  async function loadEvents() {
    if (loading) loading.hidden = false;
    try {
      const result = await request('/api/academic-planner/list?type=All&page=1&limit=500');
      const data = result?.data ?? result;
      events = Array.isArray(data) ? data : Array.isArray(data?.content) ? data.content : [];
      renderEvents();
    } catch (error) {
      notify(error.message, true);
      if (wrap) wrap.hidden = true;
      if (empty) empty.hidden = false;
    } finally {
      if (loading) loading.hidden = true;
    }
  }

  form?.addEventListener('submit', async (event) => {
    event.preventDefault();
    const save = form.querySelector('[data-module-dialog-save]');
    if (save) save.disabled = true;
    try {
      const values = Object.fromEntries(new FormData(form).entries());
      values.is_recurring = form.elements.namedItem('is_recurring')?.checked ?? false;
      try {
        values.recurrence_rule = values.recurrence_rule ? JSON.parse(values.recurrence_rule) : null;
        values.target_audience = values.target_audience ? JSON.parse(values.target_audience) : [];
      } catch {
        throw new Error('Recurrence and audience fields must contain valid JSON.');
      }
      const editing = editingEventId != null;
      await request(editing ? `/api/academic-planner/${encodeURIComponent(editingEventId)}` : '/api/academic-planner/create', {
        method: editing ? 'PUT' : 'POST',
        body: JSON.stringify(values)
      });
      if (dialog && typeof dialog.close === 'function') dialog.close();
      notify(editing ? 'Event updated.' : 'Event created.');
      await loadEvents();
    } catch (error) {
      const target = form.querySelector('[data-module-dialog-error]');
      if (target) {
        target.textContent = error.message;
        target.hidden = false;
      }
    } finally {
      if (save) save.disabled = false;
    }
  });

  const add = page.querySelector('[data-module-add]');
  if (add) {
    add.hidden = false;
    add.textContent = 'Add event';
    add.addEventListener('click', () => editEvent());
  }

  page.querySelector('[data-module-refresh]')?.addEventListener('click', loadEvents);
  document.querySelector('[data-module-dialog-close]')?.addEventListener('click', () => dialog?.close());
  document.querySelector('[data-module-dialog-cancel]')?.addEventListener('click', () => dialog?.close());

  loadEvents();
})();
