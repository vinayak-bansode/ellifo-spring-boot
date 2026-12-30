(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const head = page.querySelector('[data-module-head]'), body = page.querySelector('[data-module-body]');
  const loading = page.querySelector('[data-module-loading]'), empty = page.querySelector('[data-module-empty]');
  const wrap = page.querySelector('[data-module-table-wrap]'), feedback = page.querySelector('[data-module-feedback]');
  const dialog = document.querySelector('[data-module-dialog]'), form = dialog?.querySelector('[data-module-form]');
  const add = page.querySelector('[data-module-add]'), filters = page.querySelector('[data-module-filters]');
  const routeInput = form?.elements.namedItem('route_id');
  const routeSelect = document.createElement('select');
  if (routeInput) { routeSelect.name = 'route_id'; routeSelect.required = true; routeSelect.innerHTML = '<option value="">Select route</option>'; routeInput.replaceWith(routeSelect); }
  let routes = [], trips = [], pageNumber = 1, limit = 20, total = 0, status = '', routeId = '', tripType = '', date = '', toDate = '';
  const request = async (url, options = {}) => {
    const response = await fetch(url, { credentials: 'same-origin', headers: { Accept: 'application/json', ...(options.body ? { 'Content-Type': 'application/json' } : {}) }, ...options });
    const result = await response.json().catch(() => null);
    if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`);
    return result?.data ?? result;
  };
  const notify = (message, error = false) => { feedback.textContent = message; feedback.classList.toggle('error', error); feedback.hidden = false; };
  function addFilter(label, options) { const select = document.createElement('select'); select.setAttribute('aria-label', label); select.innerHTML = `<option value="">${label}</option>`; options.forEach(([value, text]) => select.add(new Option(text, value))); filters.append(select); return select; }
  const dateInput = document.createElement('input'); dateInput.type = 'date'; dateInput.setAttribute('aria-label', 'Trips from date'); filters.append(dateInput);
  const toDateInput = document.createElement('input'); toDateInput.type = 'date'; toDateInput.setAttribute('aria-label', 'Trips to date'); filters.append(toDateInput);
  const statusSelect = addFilter('All statuses', [['IN_PROGRESS','In progress'],['COMPLETED','Completed'],['CANCELLED','Cancelled']]);
  const typeSelect = addFilter('All trip types', [['PICKUP','Pickup'],['DROP','Drop']]);
  const routeFilter = addFilter('All routes', []);
  async function loadTrips() {
    loading.hidden = false;
    try {
      const params = new URLSearchParams({ page: String(pageNumber), limit: String(limit) });
      if (date && toDate && toDate < date) throw new Error('End date must be on or after the start date.');
      if (date) params.set('from', date);
      if (toDate) params.set('to', toDate);
      if (status) params.set('status', status);
      if (tripType) params.set('trip_type', tripType);
      if (routeId) params.set('route_id', routeId);
      const response = await fetch(`/api/transport/trips?${params}`, { credentials: 'same-origin', headers: { Accept: 'application/json' } });
      const envelope = await response.json().catch(() => null);
      if (!response.ok || envelope?.success === false) throw new Error(envelope?.message || `Request failed (${response.status}).`);
      trips = Array.isArray(envelope?.data) ? envelope.data : [];
      total = Number(envelope?.pagination?.total ?? envelope?.total ?? trips.length);
      head.innerHTML = '<tr><th>Trip</th><th>Route</th><th>Type</th><th>Status</th><th>Started</th><th>Actions</th></tr>';
      body.replaceChildren();
      trips.forEach((trip) => {
        const tr = document.createElement('tr'); tr.dataset.search = [trip.route_name,trip.route_code,trip.trip_type,trip.status,trip.id].join(' ').toLowerCase();
        [trip.id, trip.route_name ?? trip.route_id, trip.trip_type, trip.status, trip.started_at ? new Date(trip.started_at).toLocaleString() : '—'].forEach((value) => { const td = document.createElement('td'); td.textContent = value == null ? '—' : String(value); tr.append(td); });
        const actions = document.createElement('td'); const actionGroup = document.createElement('div'); actionGroup.className = 'module-row-actions'; actions.append(actionGroup);
        const view = document.createElement('a'); view.className = 'secondary-button'; view.href = `/transport/trips/detail?id=${encodeURIComponent(trip.id)}`; view.textContent = 'View'; actionGroup.append(view);
        if (String(trip.status).toUpperCase() === 'IN_PROGRESS') {
          const end = document.createElement('button'); end.type = 'button'; end.className = 'secondary-button'; end.textContent = 'End';
          end.addEventListener('click', async () => { if (!window.confirm('End this trip?')) return; end.disabled = true; try { await request(`/api/transport/trips/${encodeURIComponent(trip.id)}/end`, { method: 'POST' }); notify('Trip ended.'); await loadTrips(); } catch (error) { notify(error.message, true); } finally { end.disabled = false; } }); actionGroup.append(end);
          const cancel = document.createElement('button'); cancel.type = 'button'; cancel.className = 'secondary-button danger'; cancel.textContent = 'Cancel';
          cancel.addEventListener('click', async () => { if (!window.confirm('Cancel this trip?')) return; cancel.disabled = true; try { await request(`/api/transport/trips/${encodeURIComponent(trip.id)}/cancel`, { method: 'POST' }); notify('Trip cancelled.'); await loadTrips(); } catch (error) { notify(error.message, true); } finally { cancel.disabled = false; } }); actionGroup.append(cancel);
        }
        tr.append(actions); body.append(tr);
      });
      const pages = Math.max(1, Math.ceil(total / limit));
      page.querySelector('[data-module-page-label]').textContent = `Page ${pageNumber} of ${pages}`;
      page.querySelector('[data-module-page-summary]').textContent = `${total} trips`;
      page.querySelector('[data-module-previous]').disabled = pageNumber <= 1;
      page.querySelector('[data-module-next]').disabled = pageNumber >= pages;
      page.querySelector('[data-module-pagination]').hidden = total <= limit;
      applySearch(); page.querySelector('[data-module-data-view]').hidden = false;
    } catch (error) { notify(error.message, true); wrap.hidden = true; empty.hidden = false; }
    finally { loading.hidden = true; }
  }
  function applySearch() { const query = page.querySelector('[data-module-search]').value.trim().toLowerCase(); let visible=0; [...body.rows].forEach(row=>{row.hidden=!row.dataset.search.includes(query);if(!row.hidden)visible++;});wrap.hidden=!visible;empty.hidden=visible>0; }
  page.querySelector('[data-module-search]').addEventListener('input',applySearch);
  async function init() {
    try {
      routes = await request('/api/transport/routes');
      routes = Array.isArray(routes) ? routes : [];
      routes.forEach((route) => { routeSelect.add(new Option(route.name || `Route ${route.id}`, route.id)); routeFilter.add(new Option(route.name || `Route ${route.id}`, route.id)); });
      await loadTrips();
    } catch (error) { notify(error.message, true); loading.hidden = true; }
  }
  form?.addEventListener('submit', async (event) => {
    event.preventDefault();
    const save = form.querySelector('[data-module-dialog-save]'); save.disabled = true;
    try {
      if (!routeSelect.value) throw new Error('Select a route.');
      await request('/api/transport/trips/start', { method: 'POST', body: JSON.stringify({ route_id: Number(routeSelect.value), trip_type: form.elements.namedItem('trip_type').value }) });
      dialog?.close(); notify('Trip started.'); pageNumber = 1; await loadTrips();
    } catch (error) { const target = form.querySelector('[data-module-dialog-error]'); target.textContent = error.message; target.hidden = false; }
    finally { save.disabled = false; }
  });
  if (add && form && dialog) { add.hidden = false; add.textContent = 'Start trip'; add.addEventListener('click', () => { form.reset(); routeSelect.value = ''; form.querySelector('[data-module-dialog-error]').hidden = true; dialog.showModal(); }); }
  statusSelect.addEventListener('change', () => { status = statusSelect.value; pageNumber = 1; loadTrips(); });
  typeSelect.addEventListener('change', () => { tripType = typeSelect.value; pageNumber = 1; loadTrips(); });
  routeFilter.addEventListener('change', () => { routeId = routeFilter.value; pageNumber = 1; loadTrips(); });
  toDateInput.addEventListener('change', () => {toDate=toDateInput.value;pageNumber=1;loadTrips();});
  dateInput.addEventListener('change', () => { date = dateInput.value; pageNumber = 1; loadTrips(); });
  page.querySelector('[data-module-page-size]')?.addEventListener('change', (event) => { limit = Number(event.target.value) || 20; pageNumber = 1; loadTrips(); });
  page.querySelector('[data-module-previous]')?.addEventListener('click', () => { pageNumber = Math.max(1, pageNumber - 1); loadTrips(); });
  page.querySelector('[data-module-next]')?.addEventListener('click', () => { pageNumber += 1; loadTrips(); });
  page.querySelector('[data-module-refresh]')?.addEventListener('click', loadTrips);
  dialog?.querySelector('[data-module-dialog-close]')?.addEventListener('click', () => dialog.close());
  dialog?.querySelector('[data-module-dialog-cancel]')?.addEventListener('click', () => dialog.close());
  init();
})();
