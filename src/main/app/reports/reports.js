(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const head = page.querySelector('[data-module-head]');
  const body = page.querySelector('[data-module-body]');
  const loading = page.querySelector('[data-module-loading]');
  const empty = page.querySelector('[data-module-empty]');
  const wrap = page.querySelector('[data-module-table-wrap]');
  const feedback = page.querySelector('[data-module-feedback]');

  async function loadReports() {
    loading.hidden = false;
    try {
      const response = await fetch('/api/reports/list', { credentials: 'same-origin', headers: { Accept: 'application/json' } });
      const result = await response.json().catch(() => null);
      if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`);
      const reports = Array.isArray(result?.data) ? result.data : [];
      head.innerHTML = '<tr><th>Report</th><th>Description</th><th>Download</th></tr>';
      body.replaceChildren();
      reports.forEach((report) => {
        const tr = document.createElement('tr');
        const name = report.name ?? report.title ?? report.label ?? report.report_key;
        const description = report.description ?? report.summary ?? '';
        const nameCell = document.createElement('td'); nameCell.textContent = name ?? 'Report';
        const descriptionCell = document.createElement('td'); descriptionCell.textContent = description;
        const actionCell = document.createElement('td');
        const download = document.createElement('button'); download.type = 'button'; download.className = 'secondary-button'; download.textContent = 'Download Excel';
        download.addEventListener('click', async () => {
          if (!report.report_key) { feedback.textContent = 'This report does not include a report key.'; feedback.classList.add('error'); feedback.hidden = false; return; }
          download.disabled = true;
          try {
            const fileResponse = await fetch(`/api/reports/download/${encodeURIComponent(report.report_key)}`, { credentials: 'same-origin', headers: { Accept: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' } });
            if (!fileResponse.ok) throw new Error(`Download failed (${fileResponse.status}).`);
            const blob = await fileResponse.blob();
            const objectUrl = URL.createObjectURL(blob);
            const anchor = document.createElement('a'); anchor.href = objectUrl; anchor.download = `${report.report_key}.xlsx`; anchor.click(); URL.revokeObjectURL(objectUrl);
          } catch (error) { feedback.textContent = error.message; feedback.classList.add('error'); feedback.hidden = false; }
          finally { download.disabled = false; }
        });
        actionCell.append(download); tr.append(nameCell, descriptionCell, actionCell); body.append(tr);
      });
      wrap.hidden = reports.length === 0; empty.hidden = reports.length > 0;
      page.querySelector('[data-module-data-view]').hidden = false;
    } catch (error) {
      feedback.textContent = error.message; feedback.classList.add('error'); feedback.hidden = false;
      wrap.hidden = true; empty.hidden = false;
    } finally { loading.hidden = true; }
  }

  page.querySelector('[data-module-refresh]')?.addEventListener('click', loadReports);
  page.querySelector('[data-module-export]')?.addEventListener('click', () => window.print());
  loadReports();
})();
