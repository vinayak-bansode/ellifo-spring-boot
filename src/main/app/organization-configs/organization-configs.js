(() => {
  const A = window.EllifoAdmin, ui = A.workspace('Configuration', 'Manage your organization settings.'); if (!ui) return;
  const catalog = [['HOMEWORK & STORAGE', [['GOOGLE_DRIVE', 'Soft Submission (Drive)']]], ['DOCUMENTS & PRINTING', [['document_signature', 'Document Signatures']]], ['CALENDAR & WORKING DAYS', [['weekday_config', 'Weekday & Week Off']]]]; let configs = [], selected = 'GOOGLE_DRIVE', staff = [];
  const act = async fn => { try { await fn(); } catch (e) { ui.notify(e.message, true); } }, title = key => key.replaceAll('_', ' ').replace(/\b\w/g, c => c.toUpperCase());

  function openGoogleAuthPopup() {
    return new Promise((resolve, reject) => {
      const clientId = "149131137858-a75i1iujkoik6foupm4rvjkqrkiu39vs.apps.googleusercontent.com";
      const hostname = window.location.hostname;
      const isLocal = hostname === "localhost" || hostname.endsWith(".localhost") || hostname === "127.0.0.1";
      const redirectUri = isLocal
        ? `${window.location.protocol}//${window.location.host}/auth.html`
        : "https://app.ellifo.com/auth.html";
      const authUrl = `https://accounts.google.com/o/oauth2/v2/auth?client_id=${encodeURIComponent(clientId)}&redirect_uri=${encodeURIComponent(redirectUri)}&response_type=token%20id_token&nonce=${Date.now()}&prompt=consent&scope=${encodeURIComponent("https://www.googleapis.com/auth/userinfo.email https://www.googleapis.com/auth/userinfo.profile")}`;

      const popup = window.open(authUrl, "google_oauth", "width=500,height=600");
      if (!popup) {
        reject(new Error("Popup blocked. Please allow popups for this site."));
        return;
      }

      const listener = (event) => {
        const origin = event.origin || "";
        if (!origin.includes("localhost") && !origin.endsWith("ellifo.com")) return;
        const data = event.data;
        if (data && typeof data === "object") {
          const token = data.id_token || data.access_token || data.code;
          if (token) {
            window.removeEventListener("message", listener);
            try { popup.close(); } catch (_) {}
            resolve(token);
          } else if (data.error) {
            window.removeEventListener("message", listener);
            try { popup.close(); } catch (_) {}
            reject(new Error(data.error));
          }
        }
      };
      window.addEventListener("message", listener);
    });
  }

  async function load() { const rows = await A.request('/configs/list'); configs = Array.isArray(rows) ? rows : []; render(); }
  function render() {
    ui.content.replaceChildren(); ui.panel.classList.add('configuration-page'); const shell = A.el('div', null, 'settings-layout'), sidebar = A.el('aside', null, 'settings-sidebar'); sidebar.append(A.el('h2', 'Configuration'), A.el('p', 'Manage your organization settings')); const search = A.field('', 'settings-search', '', 'search'); search.querySelector('input').placeholder = 'Search settings…'; search.querySelector('input').setAttribute('aria-label', 'Search settings'); sidebar.append(search); const nav = A.el('nav', null, 'settings-nav'); nav.setAttribute('aria-label', 'Organization settings');
    for (const [group, items] of catalog) { nav.append(A.el('h4', group)); for (const [key, label] of items) { const button = A.button(label, () => { selected = key; render(); }); button.classList.toggle('active', key === selected); button.setAttribute('aria-pressed', String(key === selected)); nav.append(button); } }
    sidebar.append(nav); const editor = A.el('section', null, 'settings-editor'); shell.append(sidebar, editor); ui.content.append(shell);
    search.querySelector('input').addEventListener('input', e => { const q = e.target.value.toLowerCase(); nav.querySelectorAll('button').forEach(b => b.hidden = !b.textContent.toLowerCase().includes(q)); nav.querySelectorAll('h4').forEach(h => { let next = h.nextElementSibling, visible = false; while (next && next.tagName === 'BUTTON') { visible ||= !next.hidden; next = next.nextElementSibling; } h.hidden = !visible; }); });
    const labels = Object.fromEntries(catalog.flatMap(([, items]) => items)), current = configs.find(c => c.config_type === selected), data = current?.config_data && typeof current.config_data === 'object' ? structuredClone(current.config_data) : {}; const heading = A.el('header', null, 'settings-page-heading'); heading.append(A.el('h2', labels[selected] || title(selected)), A.el('p', selected === 'GOOGLE_DRIVE' ? 'Configure Google Drive to store students’ soft copy submissions securely.' : selected === 'document_signature' ? 'Choose who signs generated documents. Their uploaded digital signature is printed on the PDF.' : 'Configure school working days and week off days. By default, Sunday is configured as a week off for all.')); editor.append(heading);
    const card = A.el('section', null, 'settings-card'), form = A.el('form', null, 'settings-form'); editor.append(card); card.append(form); const readers = [];
    if (selected === 'GOOGLE_DRIVE') {
      const intro = A.el('div', null, 'settings-integration'); intro.append(A.el('span', 'GD', 'settings-icon drive-icon'), (() => { const copy = A.el('div'); copy.append(A.el('h3', 'Google Drive Integration'), A.el('p', "Connect your organization's Google Drive account")); return copy; })()); form.append(intro, A.el('p', 'To enable soft copy submissions for homework, authorize this application to create and manage files in your Google Drive. A structured folder system will be created for submissions.', 'settings-help'));
      const connected = Boolean(current?.is_active);
      const connect = A.permissionButton('MANAGE_ORG_CONFIG', connected ? 'Reconnect Google Drive' : 'Connect Google Drive', () => act(async () => {
        const token = await openGoogleAuthPopup();
        await A.request('/homework/configure-drive', { method: 'POST', body: JSON.stringify({ authCode: token }) });
        await load();
        ui.notify('Google Drive connected.');
      }), true);
      connect.classList.add('settings-connect');
      form.append(connect);
      const state = A.el('p', connected ? 'Google Drive storage is connected.' : 'Google Drive is not connected.', connected ? 'settings-state connected' : 'settings-state'); form.append(state);
    } else if (selected === 'document_signature') {
      const desc = A.el('p', 'Select staff members for the signing roles printed on generated documents.', 'settings-help'); form.append(desc); const signatureFields = [['principal', 'Principal', 'Signs bonafide, leaving certificate, ID card and fee receipt (Authorised Signatory)'], ['clerk', 'Clerk', 'Signs the leaving certificate'], ['accountant', 'Accountant', 'Signs the fee receipt (Received By / Cashier)']];
      const roleKeys = Object.keys(data); for (const [key, label, hint] of signatureFields) { const existing = roleKeys.find(k => k.toLowerCase() === key || k.toLowerCase().includes(key + '_id') || k.toLowerCase().includes(key + 'id')) || key; const currentValue = data[existing] ?? ''; const row = A.el('label', null, 'signature-field'); row.append(A.el('span', label), A.el('small', hint)); const select = A.el('select'); select.append(new Option('Choose staff member', '')); for (const person of staff) { if (person.role === 'STUDENT' || person.role === 'PARENT') continue; select.append(new Option(person.name || person.full_name || [person.first_name, person.last_name].filter(Boolean).join(' ') || person.email, String(person.id))); } select.value = String(currentValue); row.append(select); form.append(row); readers.push(() => { data[existing] = select.value ? Number(select.value) : null; }); }
    } else if (selected === 'weekday_config') {
      const sections = [['Week Off Days', 'week_off_days', ['SUNDAY']], ['Half Working Days', 'half_working_days', []]], days = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY']; for (const [label, key, fallback] of sections) { const section = A.el('fieldset', null, 'weekday-section'); section.append(A.el('legend', label), A.el('p', label === 'Week Off Days' ? 'Selected days are treated as non-working school week off days.' : 'Selected days are treated as half working days.')); const choices = A.el('div', null, 'weekday-choices'), selectedDays = Array.isArray(data[key]) ? data[key] : fallback; for (const day of days) { const choice = A.el('label', null, 'weekday-choice'); const input = A.el('input'); input.type = 'checkbox'; input.value = day; input.checked = selectedDays.includes(day); choice.append(input, A.el('span', day)); choices.append(choice); } section.append(choices); form.append(section); readers.push(() => { data[key] = [...choices.querySelectorAll('input:checked')].map(input => input.value); }); }
    } else {
      const entries = A.el('div', null, 'settings-entries'); form.append(entries); function setting(key = '', value = '') { const row = A.el('div', null, 'settings-entry'); const name = A.field('Setting name', 'setting_key', key); const nameInput = name.querySelector('input'); nameInput.required = true; const field = A.field('Value', 'setting_value', typeof value === 'object' ? JSON.stringify(value) : value); const input = field.querySelector('input'); const remove = A.permissionButton('MANAGE_ORG_CONFIG', 'Remove', () => row.remove()); row.append(name, field, remove); entries.append(row); readers.push(() => { if (!row.isConnected) { delete data[key]; return; } const next = nameInput.value.trim(); if (!next) throw new Error('Every setting needs a name.'); if (key && key !== next) delete data[key]; data[next] = input.value; }); } Object.entries(data).forEach(([key, value]) => setting(key, value)); form.append(A.permissionButton('MANAGE_ORG_CONFIG', 'Add setting', () => setting()));
    }
    if (selected !== 'GOOGLE_DRIVE') { const save = A.el('button', 'Save changes', 'btn primary-button settings-save'); save.type = 'submit'; window.EllifoPermissions.guard(save, 'MANAGE_ORG_CONFIG'); form.append(save); form.addEventListener('submit', async event => { event.preventDefault(); save.disabled = true; await act(async () => { readers.forEach(read => read()); await A.request(`/configs/type/${encodeURIComponent(selected)}`, { method: 'POST', body: JSON.stringify({ config_type: selected, config_data: data, description: current?.description || '', is_active: current?.is_active ?? true }) }); await load(); ui.notify('Configuration saved.'); }); save.disabled = false; }); }
  }
  act(async () => { const users = await A.request('/users/list').catch(() => []); staff = Array.isArray(users) ? users : users?.users || []; await load(); });
})();
