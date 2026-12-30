(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const loading = page.querySelector('[data-module-loading]'), empty = page.querySelector('[data-module-empty]');
  const view = page.querySelector('[data-module-data-view]'), feedback = page.querySelector('[data-module-feedback]');
  const tableWrap = page.querySelector('[data-module-table-wrap]');
  const oldToolbar = view.querySelector('.module-toolbar'); oldToolbar?.remove();
  const head = page.querySelector('[data-module-head]'), body = page.querySelector('[data-module-body]');
  const cards = document.createElement('section'); cards.className = 'transport-family-cards';
  tableWrap.before(cards); tableWrap.remove(); page.querySelector('[data-module-pagination]')?.remove();
  const request = async () => {
    const response = await fetch('/api/transport/my-transport?path=true', { credentials: 'same-origin', headers: { Accept: 'application/json' } });
    const result = await response.json().catch(() => null);
    if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`);
    return result?.data ?? {};
  };
  const value = (obj, ...keys) => { for (const key of keys) if (obj?.[key] != null && obj[key] !== '') return obj[key]; return null; };
  let familyMaps = [];
  function render(children) {
    familyMaps.forEach(map => map?.destroy()); familyMaps = [];
    cards.replaceChildren();
    if (!children.length) {
      empty.hidden = false; view.hidden = false;
      empty.querySelector('[data-module-empty-title]').textContent = 'No school bus information';
      empty.querySelector('[data-module-empty-copy]').textContent = 'No student is linked to this account, or the school has not assigned a bus route.';
      return;
    }
    children.forEach((child) => {
      const student = child.student || {}, route = child.route || {}, vehicle = child.vehicle || {}, driver = child.driver || {}, trip = child.live_trip || null, stop = child.stop || {};
      const card = document.createElement('article'); card.className = 'transport-family-card';
      const header = document.createElement('header');
      const title = document.createElement('div');
      const studentTitle = document.createElement('h2'); studentTitle.textContent = value(student, 'name', 'full_name') || [student.first_name, student.last_name].filter(Boolean).join(' ') || 'Student';
      const studentMeta = document.createElement('p'); studentMeta.textContent = [student.class_name, student.section, student.roll_number ? `Roll ${student.roll_number}` : ''].filter(Boolean).join(' · ') || 'Student transport';
      title.append(studentTitle, studentMeta);
      const status = document.createElement('span'); status.className = `transport-family-status ${child.assigned ? (trip ? 'running' : 'assigned') : 'unassigned'}`; status.textContent = !child.assigned ? 'No bus assigned' : trip ? 'Bus running' : 'Assigned';
      header.append(title, status); card.append(header);
      if (child.assigned) {
        const grid = document.createElement('div'); grid.className = 'transport-family-grid';
        [['Route', value(route, 'name') || 'Not set'], ['Stop', value(stop, 'name') || 'Not set'], ['Vehicle', value(vehicle, 'vehicle_number', 'name') || 'Not set'], ['Driver', value(driver, 'name', 'full_name') || [driver.first_name, driver.last_name].filter(Boolean).join(' ') || 'Not set'], ['Uses', child.trip_type || 'BOTH'], ['Trip status', trip?.status || 'No trip running']].forEach(([label, text]) => { const item = document.createElement('div'); const itemLabel = document.createElement('small'); itemLabel.textContent = label; const itemValue = document.createElement('strong'); itemValue.textContent = text; item.append(itemLabel, itemValue); grid.append(item); }); card.append(grid);
        if (trip) {
          const live = document.createElement('div'); live.className = 'transport-family-live';
          const lat = trip.current_latitude, lng = trip.current_longitude;
          const liveTitle = document.createElement('strong'); liveTitle.textContent = `Live trip ${trip.trip_type || ''}`;
          const liveProgress = document.createElement('span'); liveProgress.textContent = `${trip.stops_done ?? trip.progress?.done ?? 0} of ${trip.stops_total ?? trip.progress?.total ?? 0} stops completed`;
          const liveLocation = document.createElement('small'); liveLocation.textContent = lat == null || lng == null ? 'Waiting for the next bus location update' : `Current location: ${Number(lat).toFixed(5)}, ${Number(lng).toFixed(5)}`;
          live.append(liveTitle, liveProgress, liveLocation); card.append(live);
        }
      } else {
        const hint = document.createElement('p'); hint.className = 'transport-family-unassigned'; hint.textContent = `Contact the school office if ${value(student, 'name', 'full_name') || 'this student'} should use the school bus.`; card.append(hint);
      }
      if (child.assigned) { const map = window.EllifoTransport?.map(card); familyMaps.push(map); map?.draw({ stops: route.stops || [], path: route.path_geometry || [], buses: trip ? [trip] : [] }); }
      cards.append(card);
    });
    empty.hidden = true; view.hidden = false;
  }
  async function load() {
    loading.hidden = false;
    try { const data = await request(); render(Array.isArray(data.children) ? data.children : []); }
    catch (error) { feedback.textContent = error.message; feedback.classList.add('error'); feedback.hidden = false; empty.hidden = false; view.hidden = false; }
    finally { loading.hidden = true; }
  }
  page.querySelector('[data-module-refresh]')?.addEventListener('click', load);
  load();
  const timer = window.setInterval(() => { if (!document.hidden) load(); }, 20000);
  window.addEventListener('pagehide', () => window.clearInterval(timer), { once: true });
})();
