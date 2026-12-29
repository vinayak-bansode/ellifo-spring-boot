(() => {
  const root = document.querySelector('[data-api-path]');
  if (!root) return;

  const tableBody = document.querySelector('[data-module-body]');
  const tableHead = document.querySelector('[data-module-head]');
  const tableWrap = document.querySelector('[data-module-table-wrap]');
  const loading = document.querySelector('[data-module-loading]');
  const empty = document.querySelector('[data-module-empty]');
  const feedback = document.querySelector('[data-module-feedback]');
  const search = document.querySelector('[data-module-search]');
  const dialog = document.querySelector('[data-module-dialog]');
  const form = document.querySelector('[data-module-form]');
  const driverInput = form?.elements.namedItem('driver_id');
  const driverSelect = document.createElement('select');
  if (driverInput) {
    driverSelect.name = 'driver_id';
    driverSelect.innerHTML = '<option value="">No driver assigned</option>';
    driverInput.replaceWith(driverSelect);
  }
  const records = [];
  let editingVehicleId = null;

  function message(value, isError = false) {
    feedback.textContent = value;
    feedback.classList.toggle('error', isError);
    feedback.hidden = false;
  }

  async function json(response) {
    const body = await response.json().catch(() => null);
    if (!response.ok || body?.success === false) throw new Error(body?.message || `Request failed (${response.status}).`);
    return body?.data ?? body;
  }

  function rowList(value) {
    if (Array.isArray(value)) return value;
    for (const property of ['items', 'content', 'records', 'rows']) if (Array.isArray(value?.[property])) return value[property];
    return [];
  }

  function renderVehicles() {
    const term = search.value.trim().toLowerCase();
    const visible = records.filter((vehicle) => [vehicle.vehicle_number, vehicle.name, vehicle.vehicle_type, vehicle.helper_name]
      .some((value) => String(value ?? '').toLowerCase().includes(term)));
    tableHead.innerHTML = '<tr><th>Vehicle number</th><th>Name</th><th>Type</th><th>Capacity</th><th>Driver</th><th>Active</th><th>Actions</th></tr>';
    tableBody.replaceChildren();
    visible.forEach((vehicle) => {
      const tr = document.createElement('tr');
      [vehicle.vehicle_number, vehicle.name, vehicle.vehicle_type, vehicle.capacity, vehicle.driver_name ?? vehicle.driver_id, vehicle.is_active ? 'Yes' : 'No']
        .forEach((value) => { const td = document.createElement('td'); td.textContent = value == null ? '—' : String(value); tr.append(td); });
      const actions = document.createElement('td'); const actionGroup = document.createElement('div'); actionGroup.className = 'module-row-actions'; actions.append(actionGroup);
      const edit = document.createElement('button'); edit.type = 'button'; edit.className = 'secondary-button'; edit.textContent = 'Edit';
      edit.addEventListener('click', () => openVehicleForm(vehicle));
      const remove = document.createElement('button'); remove.type = 'button'; remove.className = 'secondary-button danger'; remove.textContent = 'Delete';
      remove.addEventListener('click', async () => {
        if (!window.confirm(`Delete vehicle ${vehicle.vehicle_number ?? ''}?`)) return;
        remove.disabled = true;
        try { await json(await fetch(`/api/transport/vehicles/${encodeURIComponent(vehicle.id)}`, { method: 'DELETE', credentials: 'same-origin', headers: { Accept: 'application/json' } })); message('Vehicle deleted.'); await loadVehicles(); }
        catch (error) { message(error.message, true); }
        finally { remove.disabled = false; }
      });
      actionGroup.append(edit, remove); tr.append(actions); tableBody.append(tr);
    });
    tableWrap.hidden = visible.length === 0;
    empty.hidden = visible.length > 0;
    document.querySelector('[data-module-data-view]').hidden = false;
  }

  async function loadVehicles() {
    loading.hidden = false;
    try {
      const url = new URL('/api/transport/vehicles', window.location.origin);
      if (search.value.trim()) url.searchParams.set('search', search.value.trim());
      const result = await json(await fetch(url, { credentials: 'same-origin', headers: { Accept: 'application/json' } }));
      records.splice(0, records.length, ...rowList(result));
      renderVehicles();
    } catch (error) { message(error.message, true); empty.hidden = false; tableWrap.hidden = true; }
    finally { loading.hidden = true; }
  }

  async function loadDrivers() {
    try {
      const drivers = rowList(await json(await fetch('/api/transport/drivers', { credentials: 'same-origin', headers: { Accept: 'application/json' } })));
      driverSelect.replaceChildren(new Option('No driver assigned', ''));
      drivers.forEach((driver) => driverSelect.add(new Option(driver.name || `${driver.first_name || ''} ${driver.last_name || ''}`.trim() || `Driver ${driver.id}`, driver.id)));
    } catch (error) { message(`Could not load drivers: ${error.message}`, true); }
  }

  function openVehicleForm(vehicle = null) {
    editingVehicleId = vehicle?.id ?? null;
    form.reset();
    if (vehicle) {
      form.elements.namedItem('vehicle_number').value = vehicle.vehicle_number ?? '';
      form.elements.namedItem('name').value = vehicle.name ?? '';
      form.elements.namedItem('vehicle_type').value = vehicle.vehicle_type ?? '';
      form.elements.namedItem('capacity').value = vehicle.capacity ?? '';
      driverSelect.value = vehicle.driver_id == null ? '' : String(vehicle.driver_id);
      form.elements.namedItem('helper_name').value = vehicle.helper_name ?? '';
      form.elements.namedItem('helper_phone').value = vehicle.helper_phone ?? '';
      form.elements.namedItem('is_active').checked = Boolean(vehicle.is_active);
    }
    document.querySelector('[data-module-dialog-title]').textContent = vehicle ? 'Edit vehicle' : 'Add vehicle';
    dialog.showModal();
  }

  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    const save = form.querySelector('[data-module-dialog-save]'); save.disabled = true;
    try {
      const payload = Object.fromEntries(new FormData(form).entries());
      payload.capacity = payload.capacity ? Number(payload.capacity) : null;
      payload.driver_id = payload.driver_id ? Number(payload.driver_id) : null;
      payload.is_active = form.elements.namedItem('is_active').checked;
      const editing = editingVehicleId != null;
      await json(await fetch(editing ? `/api/transport/vehicles/${encodeURIComponent(editingVehicleId)}` : '/api/transport/vehicles', {
        method: editing ? 'PUT' : 'POST', credentials: 'same-origin',
        headers: { Accept: 'application/json', 'Content-Type': 'application/json' }, body: JSON.stringify(payload),
      }));
      dialog.close(); message(editing ? 'Vehicle updated.' : 'Vehicle created.'); await loadVehicles();
    } catch (error) { const target = document.querySelector('[data-module-dialog-error]'); target.textContent = error.message; target.hidden = false; }
    finally { save.disabled = false; }
  });

  const add = document.querySelector('[data-module-add]');
  add.hidden = false; add.textContent = 'Add vehicle'; add.addEventListener('click', () => openVehicleForm());
  document.querySelector('[data-module-refresh]')?.addEventListener('click', loadVehicles);
  search.addEventListener('input', renderVehicles);
  document.querySelector('[data-module-dialog-close]')?.addEventListener('click', () => dialog.close());
  document.querySelector('[data-module-dialog-cancel]')?.addEventListener('click', () => dialog.close());
  document.querySelector('[data-module-export]')?.addEventListener('click', () => window.print());
  loadDrivers();
  loadVehicles();
})();
