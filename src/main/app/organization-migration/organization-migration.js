(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const head = page.querySelector('[data-module-head]'), body = page.querySelector('[data-module-body]');
  const loading = page.querySelector('[data-module-loading]'), empty = page.querySelector('[data-module-empty]');
  const wrap = page.querySelector('[data-module-table-wrap]'), feedback = page.querySelector('[data-module-feedback]');
  async function json(response) { const result = await response.json().catch(() => null); if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`); return result?.data ?? result; }
  function notify(value, error = false) { feedback.textContent = value; feedback.classList.toggle('error', error); feedback.hidden = false; }
  function renderMigrationRuns(runs) {
    head.innerHTML = '<tr><th>Run</th><th>Type</th><th>Status</th><th>Started</th><th>Completed</th><th>Actions</th></tr>'; body.replaceChildren();
    runs.forEach((run) => {
      const tr = document.createElement('tr');
      [run.id, run.type ?? run.migration_type, run.status, run.started_at, run.completed_at].forEach((value) => { const td = document.createElement('td'); td.textContent = value == null ? '—' : String(value); tr.append(td); });
      const actions = document.createElement('td');
      const statusButton = document.createElement('button'); statusButton.type = 'button'; statusButton.className = 'secondary-button'; statusButton.textContent = 'Status';
      statusButton.addEventListener('click', async () => { statusButton.disabled = true; try { const data = await json(await fetch(`/api/migration/${encodeURIComponent(run.id)}/status`, { credentials: 'same-origin', headers: { Accept: 'application/json' } })); window.alert(JSON.stringify(data, null, 2)); } catch (error) { notify(error.message, true); } finally { statusButton.disabled = false; } });
      const reportButton = document.createElement('button'); reportButton.type = 'button'; reportButton.className = 'secondary-button'; reportButton.textContent = 'Report';
      reportButton.addEventListener('click', async () => { reportButton.disabled = true; try { const data = await json(await fetch(`/api/migration/${encodeURIComponent(run.id)}/report`, { credentials: 'same-origin', headers: { Accept: 'application/json' } })); window.alert(JSON.stringify(data, null, 2)); } catch (error) { notify(error.message, true); } finally { reportButton.disabled = false; } });
      const rollbackButton = document.createElement('button'); rollbackButton.type = 'button'; rollbackButton.className = 'secondary-button danger'; rollbackButton.textContent = 'Rollback';
      rollbackButton.addEventListener('click', async () => { if (!window.confirm('Roll back this migration run?')) return; rollbackButton.disabled = true; try { await json(await fetch(`/api/migration/${encodeURIComponent(run.id)}/rollback`, { method: 'POST', credentials: 'same-origin', headers: { Accept: 'application/json' } })); notify('Migration rolled back.'); await loadMigrationHistory(); } catch (error) { notify(error.message, true); } finally { rollbackButton.disabled = false; } });
      actions.append(statusButton, reportButton, rollbackButton); tr.append(actions); body.append(tr);
    });
    wrap.hidden = runs.length === 0; empty.hidden = runs.length > 0; page.querySelector('[data-module-data-view]').hidden = false;
  }
  async function loadMigrationHistory() {
    loading.hidden = false;
    try { const rows = await json(await fetch('/api/migration/history', { credentials: 'same-origin', headers: { Accept: 'application/json' } })); renderMigrationRuns(Array.isArray(rows) ? rows : []); }
    catch (error) { notify(error.message, true); wrap.hidden = true; empty.hidden = false; }
    finally { loading.hidden = true; }
  }
  page.querySelector('[data-module-refresh]')?.addEventListener('click', loadMigrationHistory);
  loadMigrationHistory();
})();
