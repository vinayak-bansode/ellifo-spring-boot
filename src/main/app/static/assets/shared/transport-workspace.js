/* Shared route, vehicle and GPS display for the product Transport pages. */
(() => {
  const name = value => value?.name || value?.full_name || [value?.first_name, value?.last_name].filter(Boolean).join(' ');
  function map(host, { onClick } = {}) {
    const frame = document.createElement('div'); frame.className = 'transport-map'; frame.setAttribute('aria-label', onClick ? 'Route map. Click to add a stop.' : 'Transport route and bus locations'); host.append(frame);
    if (!window.L) { frame.textContent = 'The map could not load. Route and location details remain available below.'; return { draw() {}, destroy() {} }; }
    const view = L.map(frame).setView([20.5937, 78.9629], 5);
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', { maxZoom: 19, attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors' }).addTo(view);
    const layer = L.layerGroup().addTo(view);
    const point = row => {
      const lat = Array.isArray(row) ? row[0] : row?.latitude;
      const lng = Array.isArray(row) ? row[1] : row?.longitude;
      return lat != null && lng != null && String(lat).trim() && String(lng).trim() && Number.isFinite(Number(lat)) && Number.isFinite(Number(lng)) ? [Number(lat), Number(lng)] : null;
    };
    const label = text => { const node = document.createElement('span'); node.textContent = text; return node; };
    if (onClick) view.on('click', event => onClick(event.latlng));
    let fitted = false;
    const resize = new ResizeObserver(() => view.invalidateSize()); resize.observe(frame);
    function draw({ stops = [], path = [], paths = [], trail = [], buses = [] } = {}, fit = !fitted) {
      layer.clearLayers(); const bounds = [];
      for (const [rows, token, dashed] of [[path.length ? path : stops, 'primary-600', !path.length], ...paths.map(points => [points, 'primary-600', false]), [trail, 'blue-600', true]]) {
        const points = rows.map(point).filter(Boolean); bounds.push(...points);
        if (points.length > 1) L.polyline(points, { color: window.EllifoTheme.color(token), weight: 4, ...(dashed ? { dashArray: '6 5' } : {}) }).addTo(layer);
      }
      stops.forEach((stop, index) => { const p = point(stop); if (!p) return; bounds.push(p); L.marker(p, { icon: L.divIcon({ className: `transport-map-pin${stop.is_school ? ' school' : ''}`, html: String(index + 1), iconSize: [28, 28], iconAnchor: [14, 14] }) }).bindPopup(label(stop.name || `Stop ${index + 1}`)).addTo(layer); });
      buses.forEach(bus => { const p = point([bus.current_latitude, bus.current_longitude]); if (!p) return; bounds.push(p); L.marker(p, { icon: L.divIcon({ className: 'transport-map-bus', html: '🚌', iconSize: [34, 34], iconAnchor: [17, 17] }) }).bindPopup(label(bus.route_name || 'Bus location')).addTo(layer); });
      view.invalidateSize();
      if (fit && bounds.length) { view.fitBounds(bounds, { padding: [32, 32], maxZoom: 16 }); fitted = true; }
    }
    let destroyed = false;
    function destroy() { if (destroyed) return; destroyed = true; resize.disconnect(); view.remove(); window.removeEventListener('pagehide', destroy); }
    window.addEventListener('pagehide', destroy, { once: true });
    return { draw, destroy };
  }
  function exportTable(page) {
    const table = page.querySelector('.module-table'); if (!table) return;
    const headers = [...table.querySelectorAll('thead th')];
    const columns = headers.map((cell,index) => /actions?/i.test(cell.textContent) ? -1 : index).filter(index=>index>=0);
    const escape = value => { let text=String(value??'').trim(); if (/^[=+@\-\t\r]/.test(text)) text="'"+text; return '"'+text.replaceAll('"','""')+'"'; };
    const rows=[columns.map(index=>escape(headers[index].textContent)), ...[...table.querySelectorAll('tbody tr')].filter(row=>!row.hidden).map(row=>columns.map(index=>escape(row.cells[index]?.textContent)))];
    const url=URL.createObjectURL(new Blob(['\ufeff'+rows.map(row=>row.join(',')).join('\r\n')],{type:'text/csv;charset=utf-8'}));
    const link=document.createElement('a');link.href=url;link.download='transport.csv';link.click();setTimeout(()=>URL.revokeObjectURL(url),1000);
  }
  document.querySelectorAll('[data-module-export]').forEach(button=>{ button.textContent='Export CSV'; button.title='Export the rows on this page';button.addEventListener('click',()=>exportTable(button.closest('[data-api-path]'))); });
  window.EllifoTransport = { map, name, exportTable };
})();
