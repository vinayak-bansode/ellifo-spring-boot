(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const head = page.querySelector('[data-module-head]'), body = page.querySelector('[data-module-body]');
  const loading = page.querySelector('[data-module-loading]'), wrap = page.querySelector('[data-module-table-wrap]');
  const empty = page.querySelector('[data-module-empty]'), feedback = page.querySelector('[data-module-feedback]');
  const dialog = page.querySelector('[data-module-dialog]'), form = page.querySelector('[data-module-form]');
  async function getPendingFees() {
    loading.hidden = false;
    try {
      const response = await fetch('/api/fee/pending', { credentials: 'same-origin', headers: { Accept: 'application/json' } });
      const payload = await response.json().catch(() => null);
      if (!response.ok || payload?.success === false) throw new Error(payload?.message || `Request failed (${response.status}).`);
      const rows = Array.isArray(payload?.data) ? payload.data : [];
      head.innerHTML = '<tr><th>Student</th><th>Class</th><th>Fee</th><th>Balance</th><th>Due date</th></tr>';
      body.replaceChildren();
      rows.forEach((row) => { const tr = document.createElement('tr'); [row.student_name, row.standard_name ?? row.class_name, row.fee_name, row.balance ?? row.pending_amount, row.due_date].forEach((value) => { const td = document.createElement('td'); td.textContent = value == null ? '—' : String(value); tr.append(td); }); body.append(tr); });
      wrap.hidden = rows.length === 0; empty.hidden = rows.length > 0; page.querySelector('[data-module-data-view]').hidden = false;
    } catch (error) { feedback.textContent = error.message; feedback.classList.add('error'); feedback.hidden = false; wrap.hidden = true; empty.hidden = false; }
    finally { loading.hidden = true; }
  }
  form.addEventListener('submit', async (event) => {
    event.preventDefault(); const save = form.querySelector('[data-module-dialog-save]'); save.disabled = true;
    try {
      const values = Object.fromEntries(new FormData(form).entries());
      let studentIds;
      try { studentIds = JSON.parse(values.student_ids); } catch { throw new Error('Student IDs must be a JSON array, for example [12, 15].'); }
      if (!Array.isArray(studentIds) || studentIds.some((id) => !Number.isInteger(Number(id)))) throw new Error('Enter student IDs as a JSON array of numbers.');
      const payload = { fee_structure_id: Number(values.fee_structure_id), student_ids: studentIds.map(Number), start_date: values.start_date || null, due_date: values.due_date || null, installment_name: values.installment_name || null, remarks: values.remarks || null };
      if (values.amount) payload.amount = Number(values.amount);
      if (values.custom_amount) payload.custom_amount = Number(values.custom_amount);
      const response = await fetch('/api/fee/assign/bulk', { method: 'POST', credentials: 'same-origin', headers: { Accept: 'application/json', 'Content-Type': 'application/json' }, body: JSON.stringify(payload) });
      const result = await response.json().catch(() => null);
      if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`);
      dialog.close(); feedback.textContent = 'Fees assigned.'; feedback.classList.remove('error'); feedback.hidden = false; await getPendingFees();
    } catch (error) { const target = form.querySelector('[data-module-dialog-error]'); target.textContent = error.message; target.hidden = false; }
    finally { save.disabled = false; }
  });
  const add = page.querySelector('[data-module-add]'); add.hidden = false; add.textContent = 'Assign fees'; add.addEventListener('click', () => { form.reset(); dialog.showModal(); });
  page.querySelector('[data-module-refresh]')?.addEventListener('click', getPendingFees);
  page.querySelector('[data-module-dialog-close]')?.addEventListener('click', () => dialog.close());
  page.querySelector('[data-module-dialog-cancel]')?.addEventListener('click', () => dialog.close());
  getPendingFees();
})();
