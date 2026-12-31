(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const originalDialog = document.querySelector('[data-module-dialog]');
  const form = originalDialog?.querySelector('[data-module-form]');
  const view = page.querySelector('[data-module-data-view]');
  const loading = page.querySelector('[data-module-loading]');
  const feedback = page.querySelector('[data-module-feedback]');
  if (!form || !view) return;

  view.replaceChildren(form);
  view.hidden = false;
  form.removeAttribute('method');
  form.querySelector(':scope > header')?.remove();
  originalDialog.remove();
  document.querySelector('[data-module-details-dialog]')?.remove();
  page.querySelector('[data-module-table-wrap]')?.remove();
  page.querySelector('[data-module-pagination]')?.remove();
  page.querySelector('.module-toolbar')?.remove();
  const title = document.createElement('h2');
  title.className = 'transport-form-title';
  title.textContent = page.dataset.recordId ? 'Edit transport route' : 'Create transport route';
  form.prepend(title);
  const fields = form.querySelector('[data-module-dialog-fields]');
  fields.classList.add('transport-route-fields');
  const vehicleInput = form.elements.namedItem('vehicle_id');
  const driverInput = form.elements.namedItem('driver_id');
  const replaceWithSelect = (input, labelText, name) => {
    const select = document.createElement('select');
    select.name = name;
    select.innerHTML = `<option value="">No ${labelText.toLowerCase()}</option>`;
    input.closest('label')?.querySelector('span')?.replaceChildren(document.createTextNode(labelText));
    input.replaceWith(select);
    return select;
  };
  const vehicleSelect = replaceWithSelect(vehicleInput, 'vehicle', 'vehicle_id');
  const driverSelect = replaceWithSelect(driverInput, 'driver', 'driver_id');
  const oldStopField = form.elements.namedItem('stops');
  const stopField = document.createElement('input'); stopField.type = 'hidden'; stopField.name = 'stops'; stopField.value = '[]';
  const oldStopLabel = oldStopField.closest('label'); oldStopLabel.replaceWith(stopField);
  const stopEditor = document.createElement('section');
  stopEditor.className = 'transport-route-stop-editor';
  stopEditor.innerHTML = '<div class="transport-route-stop-heading"><div><h3>Route stops</h3><p>Add stops in travel order. Coordinates are required for tracking.</p></div><button type="button" class="btn btn-outline-secondary secondary-button" data-add-stop>Add stop</button></div><div data-stop-list></div>';
  stopField.insertAdjacentElement('afterend', stopEditor);
  const stopList = stopEditor.querySelector('[data-stop-list]');
  let stopRows = [], previewPath = [], previewMetrics = null, pathRevision = 0;
  const mapSection = document.createElement('section'); mapSection.className = 'transport-route-map-section';
  mapSection.innerHTML = '<h3>Route map</h3><p>Search for a place or click the map to add a stop, then arrange stops in pickup order.</p><div class="transport-map-tools"><input type="search" data-place-search placeholder="Search for a stop or landmark…" aria-label="Search for a stop or landmark"><button type="button" class="btn secondary-button" data-place-find>Search places</button><button type="button" class="btn secondary-button" data-preview-path>Preview road route</button></div><div class="transport-place-results" data-place-results></div><p class="transport-route-map-summary" data-route-preview role="status"></p>';
  stopEditor.before(mapSection);
  const routeMap = window.EllifoTransport?.map(mapSection, { onClick: point => addStop({ name: `Stop ${stopRows.length + 1}`, latitude: point.lat, longitude: point.lng, radius_m: 100 }) });
  const previewSummary = mapSection.querySelector('[data-route-preview]');
  function addStop(stop) {
    const rows = [...stopRows]; const index = rows.length && rows.at(-1).is_school ? rows.length - 1 : rows.length;
    rows.splice(index, 0, stop); drawStops(rows);
  }
  const placeSearch = mapSection.querySelector('[data-place-search]');
  let searchRevision = 0; const searchSession = Date.now().toString(36);
  async function findPlaces() {
    const results = mapSection.querySelector('[data-place-results]'); const q = placeSearch.value.trim(); const revision = ++searchRevision;
    results.replaceChildren(); if (q.length < 2) return;
    try {
      const found = await request(`/api/transport/geocode?${new URLSearchParams({ q, session: searchSession })}`);
      if (revision !== searchRevision) return;
      if (!found.length) results.textContent = 'No matching places found.';
      found.forEach(place => {
        const button = document.createElement('button'); button.type = 'button'; button.textContent = place.display_name || place.name || 'Add place';
        button.addEventListener('click', async () => {
          button.disabled = true;
          try {
            const point = place.latitude != null && place.longitude != null ? place : await request(`/api/transport/place-details?${new URLSearchParams({ place_id: place.place_id, session: searchSession })}`);
            if (point.latitude == null || point.longitude == null) throw new Error('This place has no coordinates. Choose another result.');
            addStop({ name: point.name || place.name || place.display_name || `Stop ${stopRows.length + 1}`, landmark: point.display_name || place.display_name, latitude: point.latitude, longitude: point.longitude, radius_m: 100 });
            results.replaceChildren(); placeSearch.value = ''; routeMap?.draw({ stops: stopRows }, true);
          } catch(error) { notify(error.message, true); } finally { button.disabled = false; }
        }); results.append(button);
      });
    } catch(error) { if (revision === searchRevision) results.textContent = error.message; }
  }
  mapSection.querySelector('[data-place-find]').addEventListener('click', findPlaces);
  placeSearch.addEventListener('keydown', event => { if (event.key === 'Enter') { event.preventDefault(); findPlaces(); } });
  mapSection.querySelector('[data-preview-path]').addEventListener('click', async event => {
    syncStops(); const revision = pathRevision;
    if (stopRows.length < 2 || stopRows.some(stop => stop.latitude === '' || stop.longitude === '' || !Number.isFinite(Number(stop.latitude)) || !Number.isFinite(Number(stop.longitude)))) { previewSummary.textContent = 'Add at least two stops with valid coordinates to preview the road route.'; return; }
    const button = event.currentTarget; button.disabled = true; previewSummary.textContent = 'Loading road route…';
    try {
      const preview = await request('/api/transport/routes/preview-path', { method: 'POST', body: JSON.stringify({ points: stopRows.map(stop => ({ latitude: Number(stop.latitude), longitude: Number(stop.longitude) })) }) });
      if (revision !== pathRevision) return;
      previewPath = preview.geometry || []; previewMetrics = preview; previewSummary.textContent = `${(Number(preview.distance_m || 0) / 1000).toFixed(1)} km · ${Math.round(Number(preview.duration_s || 0) / 60)} min`;
      routeMap?.draw({ stops: stopRows, path: previewPath }, true);
    } catch(error) { previewSummary.textContent = error.message; } finally { button.disabled = false; }
  });
  function syncStops() {
    stopRows = [...stopList.querySelectorAll('[data-stop-row]')].map((row, index) => ({
      id: row.dataset.stopId ? Number(row.dataset.stopId) : null,
      name: row.querySelector('[name="stop_name"]').value.trim(),
      landmark: row.querySelector('[name="landmark"]').value.trim() || null,
      latitude: row.querySelector('[name="latitude"]').value,
      longitude: row.querySelector('[name="longitude"]').value,
      sequence: index + 1,
      is_school: row.querySelector('[name="is_school"]').checked,
      pickup_time: row.querySelector('[name="pickup_time"]').value || null,
      drop_time: row.querySelector('[name="drop_time"]').value || null,
      radius_m: Number(row.querySelector('[name="radius_m"]').value) || 100,
    }));
    const serialized = JSON.stringify(stopRows);
    if (stopField.value !== serialized) { pathRevision++; previewPath = []; previewMetrics = null; previewSummary.textContent = ''; }
    stopField.value = serialized; routeMap?.draw({ stops: stopRows, path: previewPath });
  }
  function renumberStops() {
    const rows = [...stopList.querySelectorAll('[data-stop-row]')];
    rows.forEach((row, index) => {
      row.querySelector('.transport-route-stop-top strong').textContent = `Stop ${index + 1}`;
      row.querySelector('[data-move="up"]').disabled = index === 0;
      row.querySelector('[data-move="down"]').disabled = index === rows.length - 1;
    });
  }
  function drawStops(stops = []) {
    stopList.replaceChildren();
    stops.forEach((stop, index) => {
      const row = document.createElement('article');
      row.className = 'transport-route-stop-row';
      row.dataset.stopRow = '';
      if (stop.id) row.dataset.stopId = String(stop.id);
      row.innerHTML = `<div class="transport-route-stop-top"><strong>Stop ${index + 1}</strong><div><button type="button" data-move="up" aria-label="Move stop up">Up</button><button type="button" data-move="down" aria-label="Move stop down">Down</button><button type="button" data-remove-stop>Remove</button></div></div>
        <div class="transport-route-stop-grid"><label>Stop name<input name="stop_name" required maxlength="150"></label><label>Landmark<input name="landmark" maxlength="255"></label>
        <label>Latitude<input name="latitude" type="number" step="any" min="-90" max="90" required></label><label>Longitude<input name="longitude" type="number" step="any" min="-180" max="180" required></label>
        <label>Pickup time<input name="pickup_time" type="time"></label><label>Drop time<input name="drop_time" type="time"></label><label>GPS radius (m)<input name="radius_m" type="number" min="10" max="1000" value="100"></label><label class="transport-school-stop"><input name="is_school" type="checkbox"> School / destination stop</label></div>`;
      const values = { stop_name: stop.name || '', landmark: stop.landmark || '', latitude: stop.latitude ?? '', longitude: stop.longitude ?? '', pickup_time: stop.pickup_time || '', drop_time: stop.drop_time || '', radius_m: stop.radius_m || 100 };
      Object.entries(values).forEach(([name, value]) => { row.querySelector(`[name="${name}"]`).value = value; });
      row.querySelector('[name="is_school"]').checked = Boolean(stop.is_school);
      row.addEventListener('input', syncStops);
      row.querySelector('[name="is_school"]').addEventListener('change', event => { if (event.target.checked) stopList.querySelectorAll('[name="is_school"]').forEach(input => { if (input !== event.target) input.checked = false; }); syncStops(); });
      row.querySelector('[data-remove-stop]').addEventListener('click', () => { row.remove(); renumberStops(); syncStops(); });
      row.querySelectorAll('[data-move]').forEach((move) => move.addEventListener('click', () => {
        if (move.dataset.move === 'up' && row.previousElementSibling) stopList.insertBefore(row, row.previousElementSibling);
        if (move.dataset.move === 'down' && row.nextElementSibling) stopList.insertBefore(row.nextElementSibling, row);
        renumberStops(); syncStops();
      }));
      stopList.append(row);
    });
    renumberStops();
    syncStops();
  }
  stopEditor.querySelector('[data-add-stop]').addEventListener('click', () => addStop({ radius_m: 100 }));
  const errorBox = form.querySelector('[data-module-dialog-error]');
  const saveButton = form.querySelector('[data-module-dialog-save]');
  const cancelButton = form.querySelector('[data-module-dialog-cancel]');
  const routeId = Number(page.dataset.recordId) || null;
  let loadedRoute = null;
  const request = async (url, options = {}) => {
    const response = await fetch(url, { credentials: 'same-origin', headers: { Accept: 'application/json', ...(options.body ? { 'Content-Type': 'application/json' } : {}) }, ...options });
    const result = await response.json().catch(() => null);
    if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`);
    return result?.data ?? result;
  };
  const notify = (message, error = false) => {
    feedback.textContent = message;
    feedback.classList.toggle('error', error);
    feedback.hidden = false;
  };
  async function initialize() {
    loading.hidden = false; saveButton.disabled = true;
    try {
      vehicleSelect.replaceChildren(new Option('No vehicle', '')); driverSelect.replaceChildren(new Option('No driver', ''));
      const [vehicles, drivers, route] = await Promise.all([
        request('/api/transport/vehicles'),
        request('/api/transport/drivers'),
        routeId ? request(`/api/transport/routes/${encodeURIComponent(routeId)}`) : Promise.resolve(null),
      ]);
      (Array.isArray(vehicles) ? vehicles : []).forEach((vehicle) => vehicleSelect.add(new Option(`${vehicle.vehicle_number || vehicle.name || `Vehicle ${vehicle.id}`}${vehicle.is_active ? '' : ' (inactive)'}`, vehicle.id)));
      (Array.isArray(drivers) ? drivers : []).forEach((driver) => driverSelect.add(new Option(driver.name || `${driver.first_name || ''} ${driver.last_name || ''}`.trim() || `Driver ${driver.id}`, driver.id)));
      if (route) {
        loadedRoute = route;
        for (const key of ['name', 'code', 'description']) form.elements.namedItem(key).value = route[key] || '';
        vehicleSelect.value = route.vehicle_id == null ? '' : String(route.vehicle_id);
        if (route.driver_id != null && ![...driverSelect.options].some(option=>option.value===String(route.driver_id))) driverSelect.add(new Option(`Current driver #${route.driver_id} (unavailable)`, route.driver_id));
        driverSelect.value = route.driver_id == null ? '' : String(route.driver_id);
        form.elements.namedItem('is_active').checked = route.is_active !== false;
        drawStops(route.stops || []);
        previewPath = route.path_geometry || []; previewMetrics = route; routeMap?.draw({ stops: stopRows, path: previewPath }, true);
      } else {
        form.elements.namedItem('is_active').checked = true;
        drawStops([]);
      }
      view.hidden = false; saveButton.disabled = routeId ? page.dataset.transportEdit === 'false' : page.dataset.transportAdd === 'false';
    } catch (error) {
      notify(error.message, true);
    } finally {
      loading.hidden = true;
    }
  }
  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    errorBox.hidden = true;
    syncStops();
    if (!form.reportValidity()) return;
    saveButton.disabled = true;
    try {
      const values = Object.fromEntries(new FormData(form).entries());
      let stops;
      try { stops = JSON.parse(values.stops || '[]'); } catch { throw new Error('Stops must be a valid JSON array.'); }
      if (!Array.isArray(stops)) throw new Error('Stops must be a JSON array.');
      if (stops.some((stop) => !stop || !String(stop.name || '').trim() || String(stop.latitude).trim() === '' || !Number.isFinite(Number(stop.latitude)) || String(stop.longitude).trim() === '' || !Number.isFinite(Number(stop.longitude)) || Number(stop.latitude) < -90 || Number(stop.latitude) > 90 || Number(stop.longitude) < -180 || Number(stop.longitude) > 180)) {
        throw new Error('Every stop needs a name, latitude, and longitude.');
      }
      const payload = {
        name: String(values.name || '').trim(),
        code: String(values.code || '').trim() || null,
        description: String(values.description || '').trim() || null,
        vehicle_id: vehicleSelect.value ? Number(vehicleSelect.value) : null,
        driver_id: driverSelect.value ? Number(driverSelect.value) : null,
        is_active: form.elements.namedItem('is_active').checked,
        path_geometry: previewPath.length ? previewPath : stops.map(stop => [Number(stop.latitude), Number(stop.longitude)]),
        distance_m: previewMetrics?.distance_m ?? null, duration_s: previewMetrics?.duration_s ?? null,
        stops: stops.map((stop, index) => ({ ...stop, sequence: Number(stop.sequence) || index + 1, latitude: Number(stop.latitude), longitude: Number(stop.longitude), radius_m: Number(stop.radius_m) || 100 })),
      };
      if (!payload.name) throw new Error('Enter a route name.');
      if (!payload.stops.length) throw new Error('Add at least one route stop.');
      const saved = await request(routeId ? `/api/transport/routes/${encodeURIComponent(routeId)}` : '/api/transport/routes', { method: routeId ? 'PUT' : 'POST', body: JSON.stringify(payload) });
      const id = saved?.id || routeId;
      notify(routeId ? 'Route updated.' : 'Route created.');
      if (id) window.location.assign(`/transport/routes/detail?id=${encodeURIComponent(id)}`);
      else window.location.assign('/transport/routes');
    } catch (error) {
      errorBox.textContent = error.message;
      errorBox.hidden = false;
    } finally {
      saveButton.disabled = false;
    }
  });
  cancelButton?.addEventListener('click', () => window.location.assign(routeId ? `/transport/routes/detail?id=${routeId}` : '/transport/routes'));
  page.querySelector('[data-module-refresh]')?.addEventListener('click', initialize);
  initialize();
})();
