(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const head = page.querySelector('[data-module-head]'), body = page.querySelector('[data-module-body]');
  const loading = page.querySelector('[data-module-loading]'), empty = page.querySelector('[data-module-empty]');
  const wrap = page.querySelector('[data-module-table-wrap]'), feedback = page.querySelector('[data-module-feedback]');
  const search = page.querySelector('[data-module-search]');
  const mapHost = document.createElement('section'); wrap.before(mapHost); const liveMap = window.EllifoTransport?.map(mapHost);
  let trips = [], updatedAt = null, timer = null;
  const notify = (text, error = false) => { feedback.textContent = text; feedback.classList.toggle('error', error); feedback.hidden = false; };
  async function load() {
    loading.hidden = false;
    try {
      const response = await fetch('/api/transport/trips/active', { credentials: 'same-origin', headers: { Accept: 'application/json' } });
      const envelope = await response.json().catch(() => null);
      if (!response.ok || envelope?.success === false) throw new Error(envelope?.message || `Request failed (${response.status}).`);
      trips = Array.isArray(envelope?.data) ? envelope.data : [];
      updatedAt = new Date();
      render();
    } catch (error) { notify(error.message, true); }
    finally { loading.hidden = true; }
  }
  function render() {
    const query = search.value.trim().toLowerCase();
    const rows = trips.filter((trip) => [trip.route_name, trip.vehicle?.vehicle_number, trip.driver?.name, trip.driver?.first_name, trip.driver?.last_name, trip.trip_type].join(' ').toLowerCase().includes(query));
    liveMap?.draw({ paths: rows.map(trip => trip.path_geometry || trip.route?.path_geometry || []), buses: rows });
    head.innerHTML = '<tr><th>Route / vehicle</th><th>Driver</th><th>Trip</th><th>Progress</th><th>Current location</th><th>Last update</th><th>Actions</th></tr>';
    body.replaceChildren();
    rows.forEach((trip) => {
      const tr = document.createElement('tr');
      const route = document.createElement('td');
      const routeName = document.createElement('strong'); routeName.textContent = trip.route_name || `Route ${trip.route_id}`;
      const vehicleName = document.createElement('small'); vehicleName.textContent = trip.vehicle?.vehicle_number || 'Vehicle not set';
      route.append(routeName, vehicleName);
      const driver = document.createElement('td'); driver.textContent = trip.driver?.name || trip.driver?.full_name || [trip.driver?.first_name, trip.driver?.last_name].filter(Boolean).join(' ') || 'Driver not set';
      const type = document.createElement('td'); type.textContent = `${trip.trip_type || 'Trip'} · ${trip.status || 'IN_PROGRESS'}`;
      const progress = document.createElement('td'); progress.textContent = `${trip.stops_done ?? trip.progress?.done ?? 0} / ${trip.stops_total ?? trip.progress?.total ?? trip.stops?.length ?? 0} stops`;
      const location = document.createElement('td');
      location.textContent = trip.current_latitude == null || trip.current_longitude == null ? 'Waiting for location' : `${Number(trip.current_latitude).toFixed(5)}, ${Number(trip.current_longitude).toFixed(5)}`;
      const update = document.createElement('td'); update.textContent = trip.last_location_at ? new Date(trip.last_location_at).toLocaleTimeString() : 'No location yet';
      const action = document.createElement('td'); const link = document.createElement('a'); link.className = 'secondary-button'; link.href = `/transport/trips/detail?id=${encodeURIComponent(trip.id)}`; link.textContent = 'View trip'; action.append(link);
      tr.append(route, driver, type, progress, location, update, action); body.append(tr);
    });
    wrap.hidden = rows.length === 0; empty.hidden = rows.length > 0;
    empty.querySelector('[data-module-empty-title]').textContent = trips.length ? 'No matching trips' : 'No buses are running';
    empty.querySelector('[data-module-empty-copy]').textContent = trips.length ? 'Adjust the search to find another active trip.' : 'Active trips started by drivers will appear here.';
    page.querySelector('[data-module-data-view]').hidden = false;
    const subtitle = page.querySelector('.module-panel-header p');
    if (subtitle) subtitle.textContent = `${trips.length} running${updatedAt ? ` · updated ${updatedAt.toLocaleTimeString()}` : ''}`;
  }
  search?.addEventListener('input', render);
  page.querySelector('[data-module-refresh]')?.addEventListener('click', load);
  load();
  timer = window.setInterval(() => { if (!document.hidden) load(); }, 15000);
  window.addEventListener('pagehide', () => window.clearInterval(timer), { once: true });
})();
