(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const head = page.querySelector('[data-module-head]'), body = page.querySelector('[data-module-body]');
  const loading = page.querySelector('[data-module-loading]'), empty = page.querySelector('[data-module-empty]');
  const wrap = page.querySelector('[data-module-table-wrap]'), feedback = page.querySelector('[data-module-feedback]');
  const dialog = document.querySelector('[data-module-dialog]'), form = dialog?.querySelector('[data-module-form]');
  const filters = page.querySelector('[data-module-filters]');
  const routeInput = form?.elements.namedItem('route_id');
  const stopInput = form?.elements.namedItem('stop_id');
  const idsInput = form?.elements.namedItem('student_ids');
  if (!form || !routeInput || !stopInput || !idsInput) return;
  let routes = [], students = [], assignments = [], pageNumber = 1, total = 0;
  let routeFilter = '', stopFilter = '', searchText = '', studentSearch = '', unassignedOnly = false;
  let stopRevision = 0, studentRevision = 0, assignmentRevision = 0;
  let limit = Number(page.querySelector('[data-module-page-size]')?.value) || 20;
  const request = async (url, options = {}) => {
    const response = await fetch(url, { credentials: 'same-origin', headers: { Accept: 'application/json', ...(options.body ? { 'Content-Type': 'application/json' } : {}) }, ...options });
    const result = await response.json().catch(() => null);
    if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`);
    return result?.data ?? result;
  };
  const notify = (message, error = false) => { feedback.textContent = message; feedback.classList.toggle('error', error); feedback.hidden = false; };
  const rowsFrom = (data) => Array.isArray(data) ? data : data?.items || data?.content || [];
  const select = (input, label) => {
    const element = document.createElement('select');
    element.name = input.name; element.required = true;
    input.closest('label')?.querySelector('span')?.replaceChildren(document.createTextNode(input.name === 'route_id' ? 'Route' : 'Stop'));
    input.replaceWith(element);
    element.add(new Option(label, ''));
    return element;
  };
  const routeSelect = select(routeInput, 'Select route');
  const stopSelect = select(stopInput, 'Select stop');
  const tripSelect = form.elements.namedItem('trip_type');
  tripSelect.innerHTML = '<option value="BOTH">Pickup &amp; drop</option><option value="PICKUP">Pickup only</option><option value="DROP">Drop only</option>';
  const studentPicker = document.createElement('section');
  studentPicker.className = 'transport-assignment-student-picker';
  studentPicker.innerHTML = '<label class="transport-assignment-search"><span>Find students</span><input type="search" placeholder="Name, admission number, or class" /></label><label class="transport-unassigned-filter"><input type="checkbox" /> Only students not assigned to a bus</label><div class="transport-assignment-student-list"></div><div class="transport-assignment-selected">0 selected</div>';
  idsInput.closest('label')?.replaceWith(studentPicker);
  const studentSearchInput = studentPicker.querySelector('input[type="search"]');
  const unassignedInput = studentPicker.querySelector('input[type="checkbox"]');
  const studentList = studentPicker.querySelector('.transport-assignment-student-list');
  const chosenCount = studentPicker.querySelector('.transport-assignment-selected');
  const chosen = new Set();
  const pagination = page.querySelector('[data-module-pagination]');
  const pageSize = page.querySelector('[data-module-page-size]');
  const pageLabel = page.querySelector('[data-module-page-label]');
  const pageSummary = page.querySelector('[data-module-page-summary]');
  const prev = page.querySelector('[data-module-previous]'), next = page.querySelector('[data-module-next]');
  function fillRouteSelect() {
    for (const r of routes) routeSelect.add(new Option(r.name || `Route ${r.id}`, r.id));
  }
  async function fillStops(routeId, selected = '') {
    const revision = ++stopRevision; stopSelect.disabled = true;
    stopSelect.replaceChildren(new Option('Select stop', ''));
    if (!routeId) return;
    const route = await request(`/api/transport/routes/${encodeURIComponent(routeId)}`);
    if (revision !== stopRevision) return;
    stopSelect.disabled = false;
    (route.stops || []).filter((stop) => !stop.is_school).forEach((stop) => stopSelect.add(new Option(stop.name, stop.id)));
    if (selected) stopSelect.value = String(selected);
  }
  async function searchStudents() {
    const revision = ++studentRevision;
    studentList.innerHTML = '<p class="transport-assignment-loading">Loading students…</p>';
    try {
      const params = new URLSearchParams({ limit: '50' });
      if (studentSearch.trim()) params.set('search', studentSearch.trim());
      if (unassignedOnly) params.set('unassigned', 'true');
      const rows = rowsFrom(await request(`/api/transport/students?${params}`));
      if (revision !== studentRevision) return; students = rows;
      studentList.replaceChildren();
      if (!students.length) { studentList.innerHTML = '<p class="transport-assignment-loading">No students match these filters.</p>'; return; }
      students.forEach((student) => {
        const id = String(student.id ?? student.student_id);
        const label = document.createElement('label');
        label.className = 'transport-assignment-student';
        const checkbox = document.createElement('input'); checkbox.type = 'checkbox'; checkbox.value = id; checkbox.checked = chosen.has(id);
        checkbox.addEventListener('change', () => { checkbox.checked ? chosen.add(id) : chosen.delete(id); chosenCount.textContent = `${chosen.size} selected`; });
        const name = document.createElement('span');
        const primary = document.createElement('b'); primary.textContent = student.name || student.student_name || [student.first_name, student.last_name].filter(Boolean).join(' ') || `Student ${id}`;
        const secondary = document.createElement('small'); secondary.textContent = [student.class_name, student.section, student.admission_number ? `Adm. ${student.admission_number}` : '', student.assignment?.route_name ? `Currently ${student.assignment.route_name}` : ''].filter(Boolean).join(' · ');
        name.append(primary, secondary);
        label.append(checkbox, name); studentList.append(label);
      });
    } catch (error) { studentList.replaceChildren(); const message = document.createElement('p'); message.className = 'transport-assignment-loading'; message.textContent = error.message; studentList.append(message); }
  }
  function render() {
    head.innerHTML = '<tr><th>Student</th><th>Route</th><th>Stop</th><th>Pickup / drop</th><th>Actions</th></tr>';
    body.replaceChildren();
    assignments.forEach((a) => {
      const tr = document.createElement('tr');
      [a.student_name || a.student_id, a.route_name || a.route?.name || a.route_id, a.stop_name || a.stop?.name || a.stop_id, a.trip_type].forEach((value) => { const td = document.createElement('td'); td.textContent = value ?? '—'; tr.append(td); });
      const action = document.createElement('td');
      const remove = document.createElement('button'); window.EllifoPermissions.guard(remove, 'DELETE_TRANSPORT'); remove.type = 'button'; remove.className = 'secondary-button danger'; remove.textContent = 'Remove';
      remove.addEventListener('click', async () => { if (!window.confirm(`Remove ${a.student_name || 'this student'} from the bus?`)) return; remove.disabled = true; try { await request(`/api/transport/assignments/${encodeURIComponent(a.id)}`, { method: 'DELETE' }); notify('Transport assignment removed.'); await loadAssignments(); } catch (error) { notify(error.message, true); } finally { remove.disabled = false; } });
      if (page.dataset.transportEdit !== 'false' || page.dataset.transportDelete !== 'false') action.append(remove); tr.append(action); body.append(tr);
    });
    const totalPages = Math.max(1, Math.ceil(total / limit));
    pageLabel.textContent = `Page ${pageNumber} of ${totalPages}`;
    pageSummary.textContent = `${total} assigned students`;
    prev.disabled = pageNumber <= 1; next.disabled = pageNumber >= totalPages;
    pagination.hidden = total <= limit;
    const hasRows = assignments.length > 0; wrap.hidden = !hasRows; empty.hidden = hasRows;
    page.querySelector('[data-module-data-view]').hidden = false;
  }
  async function loadAssignments() {
    const revision = ++assignmentRevision; loading.hidden = false;
    try {
      const params = new URLSearchParams({ page: String(pageNumber), limit: String(limit) });
      if (routeFilter) params.set('route_id', routeFilter);
      if (stopFilter) params.set('stop_id', stopFilter);
      if (searchText.trim()) params.set('search', searchText.trim());
      const response = await fetch(`/api/transport/assignments?${params}`, { credentials: 'same-origin', headers: { Accept: 'application/json' } });
      const envelope = await response.json().catch(() => null);
      if (!response.ok || envelope?.success === false) throw new Error(envelope?.message || `Request failed (${response.status}).`);
      if (revision !== assignmentRevision) return;
      assignments = rowsFrom(envelope?.data ?? envelope);
      total = Number(envelope?.pagination?.total ?? envelope?.total ?? assignments.length);
      render();
    } catch (error) { notify(error.message, true); wrap.hidden = true; empty.hidden = false; }
    finally { loading.hidden = true; }
  }
  async function loadChoices() {
    routes = rowsFrom(await request('/api/transport/routes'));
    fillRouteSelect();
    const routeFilterSelect = document.createElement('select'); routeFilterSelect.innerHTML = '<option value="">All routes</option>';
    routes.forEach((route) => routeFilterSelect.add(new Option(route.name || `Route ${route.id}`, route.id)));
    const stopFilterSelect = document.createElement('select'); stopFilterSelect.innerHTML = '<option value="">All stops</option>';
    filters.append(routeFilterSelect, stopFilterSelect);
    routeFilterSelect.addEventListener('change', async () => { routeFilter = routeFilterSelect.value; stopFilter = ''; stopFilterSelect.replaceChildren(new Option('All stops', '')); if (routeFilter) { const route = await request(`/api/transport/routes/${encodeURIComponent(routeFilter)}`); (route.stops || []).filter((stop) => !stop.is_school).forEach((stop) => stopFilterSelect.add(new Option(stop.name, stop.id))); } pageNumber = 1; await loadAssignments(); });
    stopFilterSelect.addEventListener('change', () => { stopFilter = stopFilterSelect.value; pageNumber = 1; loadAssignments(); });
    const requestedRoute = new URLSearchParams(window.location.search).get('route_id');
    if (requestedRoute && routes.some((route) => String(route.id) === requestedRoute)) {
      routeFilterSelect.value = requestedRoute;
      routeFilter = requestedRoute;
      const route = await request(`/api/transport/routes/${encodeURIComponent(requestedRoute)}`);
      (route.stops || []).filter((stop) => !stop.is_school).forEach((stop) => stopFilterSelect.add(new Option(stop.name, stop.id)));
      await fillStops(requestedRoute, route.stops?.find((stop) => !stop.is_school)?.id);
    }
    await loadAssignments();
  }
  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    const save = form.querySelector('[data-module-dialog-save]'), errorBox = form.querySelector('[data-module-dialog-error]');
    errorBox.hidden = true; save.disabled = true;
    try {
      const studentIds = [...chosen].map(Number);
      if (!studentIds.length) throw new Error('Select at least one student.');
      if (!routeSelect.value) throw new Error('Select a route.');
      if (!stopSelect.value) throw new Error('Select a stop.');
      await request('/api/transport/assignments', { method: 'POST', body: JSON.stringify({ student_ids: studentIds, route_id: Number(routeSelect.value), stop_id: Number(stopSelect.value), trip_type: tripSelect.value }) });
      dialog.close(); chosen.clear(); chosenCount.textContent = '0 selected'; pageNumber = 1; notify('Students assigned to the route.'); await loadAssignments();
    } catch (error) { errorBox.textContent = error.message; errorBox.hidden = false; }
    finally { save.disabled = false; }
  });
  const add = page.querySelector('[data-module-add]'); add.hidden = page.dataset.transportAdd === 'false' && page.dataset.transportEdit === 'false'; add.textContent = 'Assign students';
  add.addEventListener('click', async () => { form.reset(); chosen.clear(); chosenCount.textContent = '0 selected'; studentSearch = ''; studentSearchInput.value = ''; unassignedOnly = false; unassignedInput.checked = false; form.querySelector('[data-module-dialog-error]').hidden = true; const requestedRoute = new URLSearchParams(window.location.search).get('route_id'); if (requestedRoute) { routeSelect.value = requestedRoute; await fillStops(requestedRoute); } else stopSelect.replaceChildren(new Option('Select stop', '')); dialog.showModal(); await searchStudents(); });
  routeSelect.addEventListener('change', () => fillStops(routeSelect.value).catch(error => notify(error.message, true)));
  let studentSearchTimer;
  studentSearchInput.addEventListener('input', () => { studentSearch = studentSearchInput.value; clearTimeout(studentSearchTimer); studentSearchTimer = setTimeout(searchStudents, 250); });
  unassignedInput.addEventListener('change', () => { unassignedOnly = unassignedInput.checked; searchStudents(); });
  form.querySelector('[data-module-dialog-close]')?.addEventListener('click', () => dialog.close());
  form.querySelector('[data-module-dialog-cancel]')?.addEventListener('click', () => dialog.close());
  page.querySelector('[data-module-refresh]')?.addEventListener('click', loadAssignments);
  page.querySelector('[data-module-search]')?.addEventListener('input', (event) => { searchText = event.target.value; pageNumber = 1; loadAssignments(); });
  pageSize?.addEventListener('change', () => { limit = Number(pageSize.value) || 20; pageNumber = 1; loadAssignments(); });
  prev.addEventListener('click', () => { pageNumber = Math.max(1, pageNumber - 1); loadAssignments(); });
  next.addEventListener('click', () => { pageNumber += 1; loadAssignments(); });

  loadChoices().catch((error) => {
    loading.hidden = true;
    notify(error.message, true);
    empty.hidden = false;
  });
})();
