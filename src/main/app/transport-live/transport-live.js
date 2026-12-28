(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const head = page.querySelector('[data-module-head]'), body = page.querySelector('[data-module-body]');
  const loading = page.querySelector('[data-module-loading]'), empty = page.querySelector('[data-module-empty]');
  const wrap = page.querySelector('[data-module-table-wrap]'), feedback = page.querySelector('[data-module-feedback]');
  const dialog = page.querySelector('[data-module-dialog]'), form = page.querySelector('[data-module-form]');
  async function request(url, options = {}) { const response = await fetch(url, { credentials: 'same-origin', headers: { Accept: 'application/json', ...(options.body ? { 'Content-Type': 'application/json' } : {}) }, ...options }); const result = await response.json().catch(() => null); if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`); return result?.data ?? result; }
  function notify(value, error = false) { feedback.textContent = value; feedback.classList.toggle('error', error); feedback.hidden = false; }
  async function loadActiveTrips() {
    loading.hidden = false;
    try {
      const trips = await request('/api/transport/trips/active'); const rows = Array.isArray(trips) ? trips : [];
      head.innerHTML = '<tr><th>Trip</th><th>Route</th><th>Type</th><th>Status</th><th>Started</th><th>Actions</th></tr>'; body.replaceChildren();
      rows.forEach((trip) => { const tr = document.createElement('tr'); [trip.id, trip.route_name ?? trip.route_id, trip.trip_type, trip.status, trip.started_at].forEach((value) => { const td = document.createElement('td'); td.textContent = value == null ? '—' : String(value); tr.append(td); }); const actions = document.createElement('td');
        const end = document.createElement('button'); end.type = 'button'; end.className = 'secondary-button'; end.textContent = 'End trip'; end.addEventListener('click', async () => { if (!window.confirm('End this trip?')) return; end.disabled = true; try { await request(`/api/transport/trips/${encodeURIComponent(trip.id)}/end`, { method: 'POST' }); notify('Trip ended.'); await loadActiveTrips(); } catch (error) { notify(error.message, true); } finally { end.disabled = false; } });
        const cancel = document.createElement('button'); cancel.type = 'button'; cancel.className = 'secondary-button danger'; cancel.textContent = 'Cancel trip'; cancel.addEventListener('click', async () => { if (!window.confirm('Cancel this trip?')) return; cancel.disabled = true; try { await request(`/api/transport/trips/${encodeURIComponent(trip.id)}/cancel`, { method: 'POST' }); notify('Trip cancelled.'); await loadActiveTrips(); } catch (error) { notify(error.message, true); } finally { cancel.disabled = false; } });
        actions.append(end, cancel); tr.append(actions); body.append(tr); });
      wrap.hidden = rows.length === 0; empty.hidden = rows.length > 0; page.querySelector('[data-module-data-view]').hidden = false;
    } catch (error) { notify(error.message, true); wrap.hidden = true; empty.hidden = false; }
    finally { loading.hidden = true; }
  }
  form.addEventListener('submit', async (event) => { event.preventDefault(); const save = form.querySelector('[data-module-dialog-save]'); save.disabled = true; try { const values = Object.fromEntries(new FormData(form).entries()); values.route_id = Number(values.route_id); await request('/api/transport/trips/start', { method: 'POST', body: JSON.stringify(values) }); dialog.close(); notify('Trip started.'); await loadActiveTrips(); } catch (error) { const target = form.querySelector('[data-module-dialog-error]'); target.textContent = error.message; target.hidden = false; } finally { save.disabled = false; } });
  const add = page.querySelector('[data-module-add]'); add.hidden = false; add.textContent = 'Start trip'; add.addEventListener('click', () => { form.reset(); dialog.showModal(); });
  page.querySelector('[data-module-refresh]')?.addEventListener('click', loadActiveTrips); page.querySelector('[data-module-dialog-close]')?.addEventListener('click', () => dialog.close()); page.querySelector('[data-module-dialog-cancel]')?.addEventListener('click', () => dialog.close());
  loadActiveTrips();
})();
