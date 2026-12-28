(() => {
  const page = document.querySelector('[data-api-path]');
  if (!page) return;
  const head = page.querySelector('[data-module-head]'), body = page.querySelector('[data-module-body]');
  const loading = page.querySelector('[data-module-loading]'), empty = page.querySelector('[data-module-empty]');
  const wrap = page.querySelector('[data-module-table-wrap]'), feedback = page.querySelector('[data-module-feedback]');
  async function loadGeneratedCertificates() {
    loading.hidden = false;
    try {
      const response = await fetch('/api/pdf-generation/organization/documents', { credentials: 'same-origin', headers: { Accept: 'application/json' } });
      const result = await response.json().catch(() => null);
      if (!response.ok || result?.success === false) throw new Error(result?.message || `Request failed (${response.status}).`);
      const docs = Array.isArray(result?.data) ? result.data : [];
      head.innerHTML = '<tr><th>Document</th><th>Student</th><th>Type</th><th>Created</th><th>Status</th></tr>'; body.replaceChildren();
      docs.forEach((doc) => { const tr = document.createElement('tr'); [doc.file_name ?? doc.name ?? doc.title, doc.student_name, doc.type ?? doc.document_type, doc.created_at, doc.status ?? (doc.locked ? 'Locked' : 'Available')].forEach((value) => { const td = document.createElement('td'); td.textContent = value == null ? '—' : String(value); tr.append(td); }); body.append(tr); });
      wrap.hidden = docs.length === 0; empty.hidden = docs.length > 0; page.querySelector('[data-module-data-view]').hidden = false;
    } catch (error) { feedback.textContent = error.message; feedback.classList.add('error'); feedback.hidden = false; wrap.hidden = true; empty.hidden = false; }
    finally { loading.hidden = true; }
  }
  page.querySelector('[data-module-refresh]')?.addEventListener('click', loadGeneratedCertificates);
  page.querySelector('[data-module-export]')?.addEventListener('click', () => window.print());
  loadGeneratedCertificates();
})();
