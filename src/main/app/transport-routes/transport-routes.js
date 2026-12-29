(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const head = page.querySelector('[data-module-head]'), body = page.querySelector('[data-module-body]');
  const loading = page.querySelector('[data-module-loading]'), empty = page.querySelector('[data-module-empty]');
  const wrap = page.querySelector('[data-module-table-wrap]'), feedback = page.querySelector('[data-module-feedback]');
  const dialog = document.querySelector('[data-module-dialog]'), form = dialog?.querySelector('[data-module-form]');
  let routes = [], editingRouteId = null;
  async function request(url, options = {}) { const response = await fetch(url, { credentials: 'same-origin', headers: { Accept: 'application/json', ...(options.body ? { 'Content-Type': 'application/json' } : {}) }, ...options }); const result = await response.json().catch(() => null); if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`); return result?.data ?? result; }
  function notify(text, error = false) { feedback.textContent = text; feedback.classList.toggle('error', error); feedback.hidden = false; }
  function editRoute(route) {
    const url = route?.id ? `/transport/routes/form?id=${encodeURIComponent(route.id)}` : '/transport/routes/form';
    window.location.assign(url);
  }  function renderRoutes() {
    head.innerHTML = '<tr><th>Route</th><th>Code</th><th>Vehicle</th><th>Driver</th><th>Stops</th><th>Status</th><th>Actions</th></tr>'; body.replaceChildren();
    routes.forEach((route) => { const tr = document.createElement('tr'); [route.name, route.code, route.vehicle_name ?? route.vehicle_id, route.driver_name ?? route.driver_id, Array.isArray(route.stops) ? route.stops.length : '—', route.is_active ? 'Active' : 'Inactive'].forEach((value) => { const td = document.createElement('td'); td.textContent = value == null || value === '' ? '—' : String(value); tr.append(td); }); const actions = document.createElement('td'); const actionGroup = document.createElement('div'); actionGroup.className = 'module-row-actions'; actions.append(actionGroup);
      const detail = document.createElement('a'); detail.className = 'secondary-button'; detail.href = `/transport/routes/detail?id=${encodeURIComponent(route.id)}`; detail.textContent = 'View'; const edit = document.createElement('button'); edit.type = 'button'; edit.className = 'secondary-button'; edit.textContent = 'Edit'; edit.addEventListener('click', () => editRoute(route));
      const remove = document.createElement('button'); remove.type = 'button'; remove.className = 'secondary-button danger'; remove.textContent = 'Delete'; remove.addEventListener('click', async () => { if (!window.confirm(`Delete route “${route.name}”?`)) return; remove.disabled = true; try { await request(`/api/transport/routes/${encodeURIComponent(route.id)}`, { method: 'DELETE' }); notify('Route deleted.'); await loadRoutes(); } catch (error) { notify(error.message, true); } finally { remove.disabled = false; } });
      actionGroup.append(detail, edit, remove); tr.append(actions); body.append(tr);
    });
    const hasRows = routes.length > 0; wrap.hidden = !hasRows; empty.hidden = hasRows; page.querySelector('[data-module-data-view]').hidden = false;
  }
  async function loadRoutes() { loading.hidden = false; try { const data = await request('/api/transport/routes'); routes = Array.isArray(data) ? data : []; renderRoutes(); } catch (error) { notify(error.message, true); wrap.hidden = true; empty.hidden = false; } finally { loading.hidden = true; } }
  form?.addEventListener('submit', async (event) => { event.preventDefault(); const save = form.querySelector('[data-module-dialog-save]'); if (!save) return; save.disabled = true; try { const values = Object.fromEntries(new FormData(form).entries()); let stops; try { stops = JSON.parse(values.stops || '[]'); } catch { throw new Error('Stops must be valid JSON.'); } const payload = { ...values, vehicle_id: values.vehicle_id ? Number(values.vehicle_id) : null, driver_id: values.driver_id ? Number(values.driver_id) : null, is_active: form.elements.namedItem('is_active').checked, stops }; const editing = editingRouteId != null; await request(editing ? `/api/transport/routes/${encodeURIComponent(editingRouteId)}` : '/api/transport/routes', { method: editing ? 'PUT' : 'POST', body: JSON.stringify(payload) }); dialog?.close(); notify(editing ? 'Route updated.' : 'Route created.'); await loadRoutes(); } catch (error) { const target = form.querySelector('[data-module-dialog-error]'); if (target) { target.textContent = error.message; target.hidden = false; } } finally { save.disabled = false; } });
  const add = page.querySelector('[data-module-add]'); if (add) { add.hidden = false; add.textContent = 'Add route'; add.addEventListener('click', () => editRoute()); }
  page.querySelector('[data-module-refresh]')?.addEventListener('click', loadRoutes); dialog?.querySelector('[data-module-dialog-close]')?.addEventListener('click', () => dialog.close()); dialog?.querySelector('[data-module-dialog-cancel]')?.addEventListener('click', () => dialog.close()); loadRoutes();
})();
