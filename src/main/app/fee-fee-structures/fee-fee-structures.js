(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const body = page.querySelector('[data-module-body]');
  const head = page.querySelector('[data-module-head]');
  const wrap = page.querySelector('[data-module-table-wrap]');
  const loading = page.querySelector('[data-module-loading]');
  const empty = page.querySelector('[data-module-empty]');
  const feedback = page.querySelector('[data-module-feedback]');
  const dialog = page.querySelector('[data-module-dialog]');
  const form = page.querySelector('[data-module-form]');
  let feeStructures = [];
  let editingFeeStructureId = null;

  async function responseData(response) {
    const result = await response.json().catch(() => null);
    if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`);
    return result?.data ?? result;
  }

  function showMessage(value, isError = false) {
    feedback.textContent = value; feedback.classList.toggle('error', isError); feedback.hidden = false;
  }

  function renderFeeStructures() {
    head.innerHTML = '<tr><th>Fee name</th><th>Amount</th><th>Rule</th><th>Status</th><th>Actions</th></tr>';
    body.replaceChildren();
    feeStructures.forEach((fee) => {
      const tr = document.createElement('tr');
      [fee.fee_name, fee.amount, fee.rule, fee.is_active ? 'Active' : '—'].forEach((value) => {
        const td = document.createElement('td'); td.textContent = value == null || value === '' ? '—' : String(value); tr.append(td);
      });
      const actions = document.createElement('td');
      const edit = document.createElement('button'); edit.type = 'button'; edit.className = 'secondary-button'; edit.textContent = 'Edit';
      edit.addEventListener('click', () => {
        editingFeeStructureId = fee.id;
        form.reset();
        form.elements.namedItem('fee_name').value = fee.fee_name ?? '';
        form.elements.namedItem('amount').value = fee.amount ?? '';
        form.elements.namedItem('rule').value = fee.rule ?? '';
        form.elements.namedItem('is_active').checked = Boolean(fee.is_active);
        page.querySelector('[data-module-dialog-title]').textContent = 'Edit fee structure'; dialog.showModal();
      });
      const remove = document.createElement('button'); remove.type = 'button'; remove.className = 'secondary-button danger'; remove.textContent = 'Delete';
      remove.addEventListener('click', async () => {
        if (!window.confirm(`Delete fee structure “${fee.fee_name}”?`)) return;
        remove.disabled = true;
        try { await responseData(await fetch(`/api/fee/structure/${encodeURIComponent(fee.id)}`, { method: 'DELETE', credentials: 'same-origin', headers: { Accept: 'application/json' } })); showMessage('Fee structure deleted.'); await loadFeeStructures(); }
        catch (error) { showMessage(error.message, true); }
        finally { remove.disabled = false; }
      });
      actions.append(edit, remove); tr.append(actions); body.append(tr);
    });
    const hasRows = feeStructures.length > 0; wrap.hidden = !hasRows; empty.hidden = hasRows;
    page.querySelector('[data-module-data-view]').hidden = false;
  }

  async function loadFeeStructures() {
    loading.hidden = false;
    try {
      const result = await responseData(await fetch('/api/fee/structure', { credentials: 'same-origin', headers: { Accept: 'application/json' } }));
      feeStructures = Array.isArray(result) ? result : [];
      renderFeeStructures();
    } catch (error) { showMessage(error.message, true); wrap.hidden = true; empty.hidden = false; }
    finally { loading.hidden = true; }
  }

  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    const save = form.querySelector('[data-module-dialog-save]'); save.disabled = true;
    try {
      const payload = Object.fromEntries(new FormData(form).entries());
      payload.amount = Number(payload.amount);
      payload.is_active = form.elements.namedItem('is_active').checked;
      const editing = editingFeeStructureId != null;
      await responseData(await fetch(editing ? `/api/fee/structure/${encodeURIComponent(editingFeeStructureId)}` : '/api/fee/structure', {
        method: editing ? 'PUT' : 'POST', credentials: 'same-origin', headers: { Accept: 'application/json', 'Content-Type': 'application/json' }, body: JSON.stringify(payload),
      }));
      dialog.close(); showMessage(editing ? 'Fee structure updated.' : 'Fee structure created.'); await loadFeeStructures();
    } catch (error) { const target = form.querySelector('[data-module-dialog-error]'); target.textContent = error.message; target.hidden = false; }
    finally { save.disabled = false; }
  });

  const add = page.querySelector('[data-module-add]'); add.hidden = false; add.textContent = 'Add fee structure';
  add.addEventListener('click', () => { editingFeeStructureId = null; form.reset(); page.querySelector('[data-module-dialog-title]').textContent = 'Add fee structure'; dialog.showModal(); });
  page.querySelector('[data-module-refresh]')?.addEventListener('click', loadFeeStructures);
  page.querySelector('[data-module-dialog-close]')?.addEventListener('click', () => dialog.close());
  page.querySelector('[data-module-dialog-cancel]')?.addEventListener('click', () => dialog.close());
  page.querySelector('[data-module-export]')?.addEventListener('click', () => { window.location.href = '/api/fee/export'; });
  loadFeeStructures();
})();
