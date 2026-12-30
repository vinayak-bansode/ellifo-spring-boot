(() => {
  let detailMap = null;
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const loading = page.querySelector('[data-module-loading]'), empty = page.querySelector('[data-module-empty]');
  const view = page.querySelector('[data-module-data-view]'), feedback = page.querySelector('[data-module-feedback]');
  const oldToolbar = view.querySelector('.module-toolbar');
  oldToolbar?.remove();
  const oldTable = view.querySelector('.module-table-wrap');
  const oldPagination = view.querySelector('.module-pagination');
  oldTable?.remove(); oldPagination?.remove();
  const content = document.createElement('div'); content.className = 'transport-route-detail'; view.append(content);
  const id = page.dataset.recordId;
  const request = async (url) => { const response = await fetch(url, { credentials: 'same-origin', headers: { Accept: 'application/json' } }); const result = await response.json().catch(() => null); if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`); return result?.data ?? result; };
  const node = (tag, className, text) => { const el = document.createElement(tag); if (className) el.className = className; if (text != null) el.textContent = text; return el; };
  async function load() {
    loading.hidden = false;
    try {
      if (!id) throw new Error('A route ID is required.');
      const [route, assignmentEnvelope, vehicles, drivers] = await Promise.all([
        request(`/api/transport/routes/${encodeURIComponent(id)}`),
        request(`/api/transport/assignments?route_id=${encodeURIComponent(id)}&page=1&limit=500`),
        request('/api/transport/vehicles').catch(()=>[]), request('/api/transport/drivers').catch(()=>[]),
      ]);
      detailMap?.destroy();
    content.replaceChildren();
      const heading = node('div', 'transport-route-detail-heading');
      const copy = node('div'); copy.append(node('h2', '', route.name || 'Transport route'), node('p', '', [route.code, route.description].filter(Boolean).join(' · ') || 'Route details and assigned students'));
      const actions = node('div', 'transport-route-detail-actions');
      const edit = node('a', 'btn btn-outline-secondary secondary-button', 'Edit route'); edit.href = `/transport/routes/form?id=${encodeURIComponent(id)}`;
      const assign = node('a', 'btn btn-primary primary-button', 'Assign students'); assign.href = `/transport/students?route_id=${encodeURIComponent(id)}`;
      if (page.dataset.transportEdit !== 'false') actions.append(edit); if (page.dataset.transportAdd !== 'false' || page.dataset.transportEdit !== 'false') actions.append(assign); heading.append(copy, actions); content.append(heading);
      const metrics = node('div', 'transport-route-detail-metrics');
      [[ 'Vehicle', route.vehicle_name || route.vehicle?.vehicle_number || vehicles.find(row => Number(row.id) === Number(route.vehicle_id))?.vehicle_number || 'Not assigned' ], ['Driver', route.driver_name || route.driver?.name || (()=>{const driver=drivers.find(row=>Number(row.id)===Number(route.driver_id));return driver?[driver.first_name,driver.last_name].filter(Boolean).join(' '):'Not assigned';})()], ['Stops', String((route.stops || []).length)], ['Status', route.is_active ? 'Active' : 'Inactive']].forEach(([label, value]) => { const card = node('article', 'transport-route-detail-metric'); card.append(node('small', '', label), node('strong', '', value)); metrics.append(card); });
      content.append(metrics);
      const mapHost = node('section', 'transport-route-detail-section'); content.append(mapHost);
      detailMap = window.EllifoTransport?.map(mapHost); detailMap?.draw({ stops: route.stops || [], path: route.path_geometry || [] });
      const stopSection = node('section', 'transport-route-detail-section'); stopSection.append(node('h3', '', 'Route stops'));
      const stopList = node('div', 'transport-route-stop-list');
      (route.stops || []).forEach((stop, index) => { const item = node('article', 'transport-route-stop'); item.append(node('span', 'transport-route-stop-number', String(index + 1)), node('div', 'transport-route-stop-copy')); const text = item.querySelector('.transport-route-stop-copy'); text.append(node('b', '', stop.name || `Stop ${index + 1}`), node('small', '', [stop.landmark, stop.pickup_time ? `Pickup ${stop.pickup_time}` : '', stop.drop_time ? `Drop ${stop.drop_time}` : '', stop.is_school ? 'School' : ''].filter(Boolean).join(' · ') || `${stop.latitude}, ${stop.longitude}`)); stopList.append(item); });
      if (!(route.stops || []).length) stopList.append(node('p', 'transport-route-empty', 'No stops have been added to this route.'));
      stopSection.append(stopList); content.append(stopSection);
      const assignments = Array.isArray(assignmentEnvelope) ? assignmentEnvelope : assignmentEnvelope?.items || [];
      const section = node('section', 'transport-route-detail-section'); section.append(node('h3', '', `Assigned students (${assignments.length})`));
      const table = node('div', 'transport-route-assignment-list');
      assignments.forEach((a) => { const row = node('div', 'transport-route-assignment-row'); row.append(node('strong', '', a.student_name || `Student ${a.student_id}`), node('span', '', a.stop_name || a.stop?.name || 'Stop not set'), node('span', 'transport-trip-chip', a.trip_type || 'BOTH')); table.append(row); });
      if (!assignments.length) table.append(node('p', 'transport-route-empty', 'No students are assigned to this route yet.'));
      section.append(table); content.append(section);
      empty.hidden = true; view.hidden = false;
    } catch (error) { feedback.textContent = error.message; feedback.classList.add('error'); feedback.hidden = false; empty.hidden = false; }
    finally { loading.hidden = true; }
  }
  page.querySelector('[data-module-refresh]')?.addEventListener('click', load);
  load();
})();