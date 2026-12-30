(() => {
  let detailMap = null;
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const loading = page.querySelector('[data-module-loading]');
  const empty = page.querySelector('[data-module-empty]');
  const wrap = page.querySelector('[data-module-table-wrap]');
  const feedback = page.querySelector('[data-module-feedback]');
  const view = page.querySelector('[data-module-data-view]');
  let refreshTimer = null;

  const el = (tag, text, className) => {
    const node = document.createElement(tag);
    if (text != null) node.textContent = String(text);
    if (className) node.className = className;
    return node;
  };
  const label = (value) => String(value ?? '').replaceAll('_', ' ').toLowerCase().replace(/\b\w/g, (c) => c.toUpperCase());
  const dateTime = (value) => value ? new Date(value).toLocaleString() : '\u2014';
  const button = (text, action, className = 'btn btn-outline-secondary secondary-button') => {
    const item = el('button', text, className);
    item.type = 'button';
    item.addEventListener('click', action);
    return item;
  };
  async function api(path, options = {}) {
    const response = await fetch(`/api/transport${path}`, {
      credentials: 'same-origin',
      headers: { Accept: 'application/json', ...(options.body ? { 'Content-Type': 'application/json' } : {}) },
      ...options,
    });
    const result = await response.json().catch(() => null);
    if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`);
    return result?.data ?? result;
  }
  async function act(path, options, message) {
    if (feedback) { feedback.hidden = true; feedback.classList.remove('error'); }
    try {
      await api(path, options);
      if (window.showToast) window.showToast(message);
      await loadTrip();
    } catch (error) {
      if (window.showToast) window.showToast(error.message, 'error');
      else { feedback.textContent = error.message; feedback.classList.add('error'); feedback.hidden = false; }
    }
  }
  function render(trip) {
    detailMap?.destroy();
    view.replaceChildren();

    const card = el('section', null, 'transport-trip-overview');
    const title = el('div', null, 'transport-trip-title');
    title.append(el('h2', `${trip.route_name || trip.route?.name || 'Transport trip'} \u2014 ${label(trip.trip_type)}`));
    const badge = el('span', label(trip.status), `transport-status status-${String(trip.status || '').toLowerCase()}`);
    title.append(badge);
    card.append(title);
    const facts = el('div', null, 'transport-trip-facts');
    [
      ['Date', trip.trip_date || '\u2014'], ['Started', dateTime(trip.started_at)], ['Ended', dateTime(trip.ended_at)],
      ['Vehicle', trip.vehicle?.vehicle_number || trip.vehicle?.name || '\u2014'],
      ['Driver', [trip.driver?.first_name, trip.driver?.last_name].filter(Boolean).join(' ') || trip.driver?.name || '\u2014'],
      ['Distance', trip.distance_travelled_m ? `${(Number(trip.distance_travelled_m) / 1000).toFixed(1)} km` : '\u2014'],
      ['Progress', `${trip.stops_done ?? trip.progress?.done ?? 0} / ${trip.stops_total ?? trip.progress?.total ?? trip.stops?.length ?? 0} stops`],
      ['GPS', trip.current_latitude != null && trip.current_longitude != null ? `${trip.current_latitude}, ${trip.current_longitude}` : 'No location reported'],
    ].forEach(([name, value]) => { const fact = el('div', null, 'transport-trip-fact'); fact.append(el('span', name), el('strong', value)); facts.append(fact); });
    card.append(facts);
    if (trip.status === 'IN_PROGRESS') {
      const actions = el('div', null, 'transport-trip-actions');
      actions.append(button('End trip', () => act(`/trips/${trip.id}/end`, { method: 'POST' }, 'Trip ended successfully.'), 'btn btn-primary primary-button'));
      actions.append(button('Cancel trip', () => {
        if (window.confirm('Cancel this trip?')) return act(`/trips/${trip.id}/cancel`, { method: 'POST' }, 'Trip cancelled.');
      }));
      card.append(actions);
    }
    view.append(card);
    const mapHost = el('section', null, 'transport-trip-section'); view.append(mapHost);
    detailMap = window.EllifoTransport?.map(mapHost); detailMap?.draw({ stops: [...(trip.stops?.length ? trip.stops : trip.route?.stops || [])].sort((a,b)=>Number(a.sequence||0)-Number(b.sequence||0)), path: trip.path_geometry || trip.route?.path_geometry || [], trail: trip.trail || [], buses: [trip] });

    const routeStops = trip.route?.stops || [];
    const stopById = new Map(routeStops.map((stop) => [Number(stop.id), stop]));
    const stops = [...(trip.stops || [])].sort((a, b) => Number(a.sequence || 0) - Number(b.sequence || 0));
    const stopSection = el('section', null, 'transport-trip-section');
    stopSection.append(el('h3', `Stops (${stops.length})`));
    if (!stops.length) stopSection.append(el('p', 'No stops were recorded for this trip.', 'transport-muted'));
    stops.forEach((tripStop, index) => {
      const stop = stopById.get(Number(tripStop.stop_id)) || {};
      const item = el('article', null, 'transport-stop-item');
      const info = el('div', null, 'transport-stop-info');
      info.append(el('span', `Stop ${index + 1}`, 'transport-stop-sequence'));
      info.append(el('strong', tripStop.name || stop.name || `Stop #${tripStop.stop_id}`));
      info.append(el('small', [stop.landmark, `${stop.latitude ?? ''}${stop.latitude != null ? ', ' : ''}${stop.longitude ?? ''}`].filter(Boolean).join(' \u2014 ')));
      item.append(info);
      const state = el('div', null, 'transport-stop-state');
      state.append(el('span', label(tripStop.status), `transport-status status-${String(tripStop.status || '').toLowerCase()}`));
      if (tripStop.arrived_at) state.append(el('small', `Arrived ${dateTime(tripStop.arrived_at)}`));
      if (tripStop.departed_at) state.append(el('small', `Departed ${dateTime(tripStop.departed_at)}`));
      if (trip.status === 'IN_PROGRESS') {
        const controls = el('div', null, 'transport-inline-actions');
        [['Arrive', 'arrive'], ['Depart', 'depart'], ['Skip', 'skip'], ['Reset', 'reset']].forEach(([text, action]) => {
          controls.append(button(text, () => act(`/trips/${trip.id}/stops/${tripStop.stop_id}/${action}`, { method: 'POST' }, `${stop.name || 'Stop'} updated.`)));
        });
        state.append(controls);
      }
      item.append(state); stopSection.append(item);
    });
    view.append(stopSection);

    const students = trip.students || [];
    const studentSection = el('section', null, 'transport-trip-section');
    studentSection.append(el('h3', `Students (${students.length})`));
    const studentTable = el('table', null, 'module-table transport-trip-students');
    const thead = el('thead'), trh = el('tr');
    ['Student', 'Stop', 'Status', 'Boarded', 'Dropped'].forEach((text) => trh.append(el('th', text)));
    thead.append(trh); const tbody = el('tbody');
    students.forEach((student) => {
      const row = el('tr');
      const fullName = student.name || [student.first_name, student.last_name].filter(Boolean).join(' ') || `Student #${student.student_id}`;
      const nameCell = el('td'); nameCell.append(el('strong', fullName), el('small', [student.class_name, student.section, student.roll_number && `Roll ${student.roll_number}`].filter(Boolean).join(' \u2014 '), 'transport-student-meta'));
      row.append(nameCell, el('td', student.stop_name || stopById.get(Number(student.stop_id))?.name || '\u2014'));
      const statusCell = el('td'); statusCell.append(el('span', label(student.status), `transport-status status-${String(student.status || '').toLowerCase()}`));
      if (trip.status === 'IN_PROGRESS') {
        const actions = el('div', null, 'transport-inline-actions');
        [['Board', 'BOARDED'], ['Drop', 'DROPPED'], ['Absent', 'ABSENT']].forEach(([text, status]) => actions.append(button(text, () => act(`/trips/${trip.id}/students/${student.student_id}`, { method: 'POST', body: JSON.stringify({ status }) }, `${fullName} status updated.`))));
        statusCell.append(actions);
      }
      row.append(statusCell, el('td', dateTime(student.boarded_at)), el('td', dateTime(student.dropped_at)));
      tbody.append(row);
    });
    studentTable.append(thead, tbody); studentSection.append(studentTable); view.append(studentSection);
    wrap.hidden = true;
    empty.hidden = true;
    view.hidden = false;
    window.clearInterval(refreshTimer);
    if (trip.status === 'IN_PROGRESS') refreshTimer = window.setInterval(() => { if (!document.hidden) loadTrip(); }, 10000);
  }
  async function loadTrip() {
    loading.hidden = false;
    feedback.hidden = true;
    const id = page.dataset.recordId;
    try {
      if (!id) throw new Error('A trip ID is required to show trip details.');
      const trip = await api(`/trips/${encodeURIComponent(id)}?trail=true`);
      render(trip);
    } catch (error) {
      feedback.textContent = error.message;
      feedback.classList.add('error');
      feedback.hidden = false;
      view.hidden = true;
      empty.hidden = false;
      page.querySelector('[data-module-empty-title]').textContent = 'Trip could not be loaded';
      page.querySelector('[data-module-empty-copy]').textContent = error.message;
    } finally { loading.hidden = true; }
  }
  page.querySelector('[data-module-refresh]')?.addEventListener('click', loadTrip);
  window.addEventListener('pagehide', () => window.clearInterval(refreshTimer), { once: true });
  loadTrip();
})();
