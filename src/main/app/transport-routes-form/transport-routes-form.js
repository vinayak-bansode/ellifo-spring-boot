(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const originalDialog = page.querySelector('[data-module-dialog]');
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
  page.querySelector('[data-module-details-dialog]')?.remove();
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
    input.replaceWith(select);
    return select;
  };
  const vehicleSelect = replaceWithSelect(vehicleInput, 'vehicle', 'vehicle_id');
  const driverSelect = replaceWithSelect(driverInput, 'driver', 'driver_id');
  const stopField = form.elements.namedItem('stops');
  stopField.value = '[]';
  stopField.type = 'hidden';
  const stopEditor = document.createElement('section');
  stopEditor.className = 'transport-route-stop-editor';
  stopEditor.innerHTML = '<div class="transport-route-stop-heading"><div><h3>Route stops</h3><p>Add stops in travel order. Coordinates are required for tracking.</p></div><button type="button" class="btn btn-outline-secondary secondary-button" data-add-stop>Add stop</button></div><div data-stop-list></div>';
  stopField.insertAdjacentElement('afterend', stopEditor);
  const stopList = stopEditor.querySelector('[data-stop-list]');
  let stopRows = [];
  function syncStops() {
    stopRows = [...stopList.querySelectorAll('[data-stop-row]')].map((row, index) => ({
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
    stopField.value = JSON.stringify(stopRows);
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
      row.innerHTML = `<div class="transport-route-stop-top"><strong>Stop ${index + 1}</strong><div><button type="button" data-move="up" aria-label="Move stop up">Up</button><button type="button" data-move="down" aria-label="Move stop down">Down</button><button type="button" data-remove-stop>Remove</button></div></div>
        <div class="transport-route-stop-grid"><label>Stop name<input name="stop_name" required maxlength="150"></label><label>Landmark<input name="landmark" maxlength="255"></label>
        <label>Latitude<input name="latitude" type="number" step="any" min="-90" max="90" required></label><label>Longitude<input name="longitude" type="number" step="any" min="-180" max="180" required></label>
        <label>Pickup time<input name="pickup_time" type="time"></label><label>Drop time<input name="drop_time" type="time"></label><label>GPS radius (m)<input name="radius_m" type="number" min="10" max="1000" value="100"></label><label class="transport-school-stop"><input name="is_school" type="checkbox"> School / destination stop</label></div>`;
      const values = { stop_name: stop.name || '', landmark: stop.landmark || '', latitude: stop.latitude ?? '', longitude: stop.longitude ?? '', pickup_time: stop.pickup_time || '', drop_time: stop.drop_time || '', radius_m: stop.radius_m || 100 };
      Object.entries(values).forEach(([name, value]) => { row.querySelector(`[name="${name}"]`).value = value; });
      row.querySelector('[name="is_school"]').checked = Boolean(stop.is_school);
      row.addEventListener('input', syncStops);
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
  stopEditor.querySelector('[data-add-stop]').addEventListener('click', () => drawStops([...stopRows, { radius_m: 100 }]));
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
    loading.hidden = false;
    try {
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
        driverSelect.value = route.driver_id == null ? '' : String(route.driver_id);
        form.elements.namedItem('is_active').checked = route.is_active !== false;
        drawStops(route.stops || []);
      } else {
        form.elements.namedItem('is_active').checked = true;
        drawStops([]);
      }
      view.hidden = false;
    } catch (error) {
      notify(error.message, true);
    } finally {
      loading.hidden = true;
    }
  }
  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    errorBox.hidden = true;
    saveButton.disabled = true;
    try {
      const values = Object.fromEntries(new FormData(form).entries());
      let stops;
      try { stops = JSON.parse(values.stops || '[]'); } catch { throw new Error('Stops must be a valid JSON array.'); }
      if (!Array.isArray(stops)) throw new Error('Stops must be a JSON array.');
      if (stops.some((stop) => !stop || !String(stop.name || '').trim() || !Number.isFinite(Number(stop.latitude)) || !Number.isFinite(Number(stop.longitude)) || Number(stop.latitude) < -90 || Number(stop.latitude) > 90 || Number(stop.longitude) < -180 || Number(stop.longitude) > 180)) {
        throw new Error('Every stop needs a name, latitude, and longitude.');
      }
      const payload = {
        name: String(values.name || '').trim(),
        code: String(values.code || '').trim() || null,
        description: String(values.description || '').trim() || null,
        vehicle_id: vehicleSelect.value ? Number(vehicleSelect.value) : null,
        driver_id: driverSelect.value ? Number(driverSelect.value) : null,
        is_active: form.elements.namedItem('is_active').checked,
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
