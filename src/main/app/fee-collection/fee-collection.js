(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const head = page.querySelector('[data-module-head]'), body = page.querySelector('[data-module-body]');
  const loading = page.querySelector('[data-module-loading]'), empty = page.querySelector('[data-module-empty]');
  const wrap = page.querySelector('[data-module-table-wrap]'), feedback = page.querySelector('[data-module-feedback]');
  const dialog = page.querySelector('[data-module-dialog]'), form = page.querySelector('[data-module-form]');
  async function request(url, options = {}) {
    const response = await fetch(url, { credentials: 'same-origin', headers: { Accept: 'application/json', ...(options.body ? { 'Content-Type': 'application/json' } : {}) }, ...options });
    const result = await response.json().catch(() => null);
    if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`);
    return result?.data ?? result;
  }
  function notify(message, error = false) { feedback.textContent = message; feedback.classList.toggle('error', error); feedback.hidden = false; }
  async function loadPendingFees() {
    loading.hidden = false;
    try {
      const rows = await request('/api/fee/pending');
      const fees = Array.isArray(rows) ? rows : [];
      head.innerHTML = '<tr><th>Student</th><th>Class</th><th>Fee</th><th>Due date</th><th>Balance</th><th>Action</th></tr>';
      body.replaceChildren();
      fees.forEach((fee) => {
        const tr = document.createElement('tr');
        [fee.student_name, fee.standard_name ?? fee.class_name, fee.fee_name, fee.due_date, fee.balance ?? fee.pending_amount].forEach((value) => { const td = document.createElement('td'); td.textContent = value == null ? '—' : String(value); tr.append(td); });
        const action = document.createElement('td'); const collect = document.createElement('button'); collect.type = 'button'; collect.className = 'secondary-button'; collect.textContent = 'Collect payment';
        collect.addEventListener('click', () => { form.reset(); form.elements.namedItem('student_fee_id').value = fee.student_fee_id ?? fee.id ?? ''; form.elements.namedItem('amount').value = fee.balance ?? fee.pending_amount ?? ''; dialog.showModal(); });
        action.append(collect); tr.append(action); body.append(tr);
      });
      wrap.hidden = fees.length === 0; empty.hidden = fees.length > 0; page.querySelector('[data-module-data-view]').hidden = false;
    } catch (error) { notify(error.message, true); wrap.hidden = true; empty.hidden = false; }
    finally { loading.hidden = true; }
  }
  form.addEventListener('submit', async (event) => {
    event.preventDefault(); const save = form.querySelector('[data-module-dialog-save]'); save.disabled = true;
    try {
      const payload = Object.fromEntries(new FormData(form).entries()); payload.student_fee_id = Number(payload.student_fee_id); payload.amount = Number(payload.amount);
      await request('/api/fee/payment', { method: 'POST', body: JSON.stringify(payload) });
      dialog.close(); notify('Payment recorded.'); await loadPendingFees();
    } catch (error) { const target = form.querySelector('[data-module-dialog-error]'); target.textContent = error.message; target.hidden = false; }
    finally { save.disabled = false; }
  });
  const add = page.querySelector('[data-module-add]'); add.hidden = false; add.textContent = 'Record payment'; add.addEventListener('click', () => { form.reset(); dialog.showModal(); });
  page.querySelector('[data-module-refresh]')?.addEventListener('click', loadPendingFees);
  page.querySelector('[data-module-dialog-close]')?.addEventListener('click', () => dialog.close());
  page.querySelector('[data-module-dialog-cancel]')?.addEventListener('click', () => dialog.close());
  page.querySelector('[data-module-export]')?.addEventListener('click', () => { window.location.href = '/api/fee/export'; });
  loadPendingFees();
})();
