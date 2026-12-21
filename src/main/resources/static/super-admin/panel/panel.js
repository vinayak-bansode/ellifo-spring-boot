'use strict';

const API_PREFIX = window.location.pathname.startsWith('/api') ? '/api' : '';
const API        = window.location.origin + API_PREFIX;
let token        = localStorage.getItem('xp_admin_token') || '';
let adminEmail = localStorage.getItem('xp_admin_email') || '';
let pendingOrgId = null;
let searchTimeout = null;
let ceSearchTimeout = null;
let otpSearchTimeout = null;
let tplSearchTimeout = null;
let logSearchTimeout = null;
let mhSearchTimeout = null;

// ── BOOT ──────────────────────────────────────────────
document.addEventListener('DOMContentLoaded', () => {
  if (token) {
    showDashboard();
  }

  // Login: email → 6-digit code
  document.getElementById('login-btn').addEventListener('click', requestLoginCode);
  document.getElementById('login-email').addEventListener('keydown', e => {
    if (e.key === 'Enter') requestLoginCode();
  });
  document.getElementById('login-verify-btn').addEventListener('click', verifyLoginCode);
  document.getElementById('login-otp').addEventListener('input', e => {
    e.target.value = e.target.value.replace(/\D/g, '').slice(0, 6);
    if (e.target.value.length === 6) verifyLoginCode();
  });
  document.getElementById('login-resend').addEventListener('click', requestLoginCode);
  document.getElementById('login-change-email').addEventListener('click', () => showLoginStep('email'));

  // Topbar / Sidebar
  const logoutBtn = document.getElementById('logout-btn');
  if (logoutBtn) logoutBtn.addEventListener('click', logout);
  const logoutBtnMobile = document.getElementById('logout-btn-mobile');
  if (logoutBtnMobile) logoutBtnMobile.addEventListener('click', logout);

  const sidebarToggle = document.getElementById('sidebar-toggle');
  if (sidebarToggle) sidebarToggle.addEventListener('click', toggleSidebar);
  const sidebarBackdrop = document.getElementById('sidebar-backdrop');
  if (sidebarBackdrop) sidebarBackdrop.addEventListener('click', closeSidebar);

  document.getElementById('refresh-btn').addEventListener('click', loadOrganizations);
  document.getElementById('search-input').addEventListener('input', onSearch);

  // Tabs
  document.querySelectorAll('.tab-btn').forEach(btn => {
    btn.addEventListener('click', () => switchTab(btn.dataset.tab));
  });

  // Contact Enquiries
  document.getElementById('ce-refresh-btn').addEventListener('click', loadContactEnquiries);
  document.getElementById('ce-search-input').addEventListener('input', onCeSearch);
  document.getElementById('ce-status-filter').addEventListener('change', loadContactEnquiries);
  document.getElementById('ce-source-filter').addEventListener('change', loadContactEnquiries);
  document.getElementById('ce-add-btn').addEventListener('click', () => openEnquiryForm(null));
  document.getElementById('ce-save-btn').addEventListener('click', saveEnquiry);
  // Buttons in the enquiry details modal act on the enquiry it shows
  document.getElementById('ce-view-edit').addEventListener('click', () => openEnquiryForm(ceCache[ceViewingId]));
  document.getElementById('ce-view-email').addEventListener('click', () => { closeModal('ce-message-modal'); replyToEnquiry(ceViewingId, 'EMAIL'); });
  document.getElementById('ce-view-wa').addEventListener('click', () => { closeModal('ce-message-modal'); replyToEnquiry(ceViewingId, 'WHATSAPP'); });
  document.getElementById('ce-table-body').addEventListener('click', e => {
    const btn = e.target.closest('[data-action]');
    if (!btn) return;
    const { action, id } = btn.dataset;
    if (action === 'ce-view') viewContactEnquiry(id);
    if (action === 'ce-edit') openEnquiryForm(ceCache[id]);
    if (action === 'ce-email') replyToEnquiry(id, 'EMAIL');
    if (action === 'ce-wa') replyToEnquiry(id, 'WHATSAPP');
    if (action === 'ce-delete') deleteContactEnquiry(id);
  });
  document.getElementById('ce-table-body').addEventListener('change', e => {
    const sel = e.target.closest('[data-status-select]');
    if (!sel) return;
    updateContactEnquiryStatus(sel.dataset.statusSelect, sel.value);
  });

  // Message history
  document.getElementById('mh-refresh-btn').addEventListener('click', loadMessageHistory);
  document.getElementById('mh-search-input').addEventListener('input', () => {
    clearTimeout(mhSearchTimeout);
    mhSearchTimeout = setTimeout(loadMessageHistory, 400);
  });
  ['mh-channel-filter', 'mh-status-filter'].forEach(id =>
    document.getElementById(id).addEventListener('change', loadMessageHistory));
  document.getElementById('mh-table-body').addEventListener('click', e => {
    const btn = e.target.closest('[data-action]');
    if (!btn) return;
    if (btn.dataset.action === 'mh-view') openSentMessage(btn.dataset.id);
    if (btn.dataset.action === 'mh-enquiry') openEnquiryFromHistory(btn.dataset.id);
  });
  document.getElementById('ce-followups').addEventListener('click', e => {
    const item = e.target.closest('[data-msg-id]');
    if (item) openSentMessage(item.dataset.msgId);
  });

  // OTPs
  document.getElementById('otp-refresh-btn').addEventListener('click', loadOtps);
  document.getElementById('otp-search-input').addEventListener('input', onOtpSearch);
  document.getElementById('otp-status-filter').addEventListener('change', loadOtps);
  document.getElementById('otp-table-body').addEventListener('click', e => {
    const btn = e.target.closest('[data-action]');
    if (!btn) return;
    const { action, id } = btn.dataset;
    if (action === 'otp-delete') deleteOtp(id);
  });

  // Templates
  document.getElementById('tpl-refresh-btn').addEventListener('click', loadTemplates);
  document.getElementById('tpl-search-input').addEventListener('input', onTplSearch);
  document.getElementById('tpl-type-filter').addEventListener('change', loadTemplates);
  document.getElementById('tpl-scope-filter').addEventListener('change', loadTemplates);
  document.getElementById('tpl-add-btn').addEventListener('click', () => openTemplateModal(null));
  document.getElementById('tpl-type').addEventListener('change', e => fillFileSelect(e.target.value, ''));
  document.getElementById('tpl-file-preview-btn').addEventListener('click', () => {
    const type = document.getElementById('tpl-type').value;
    const file = document.getElementById('tpl-file').value;
    if (file) previewTemplate(type, file, file + '.html');
  });
  document.getElementById('tpl-submit-btn').addEventListener('click', submitTemplate);
  document.getElementById('tpl-delete-submit-btn').addEventListener('click', submitTemplateDelete);
  document.getElementById('tpl-table-body').addEventListener('click', e => {
    const btn = e.target.closest('[data-action]');
    if (!btn) return;
    const t = tplCache[btn.dataset.id];
    if (!t) return;
    if (btn.dataset.action === 'tpl-preview') previewTemplate(t.type, fileName(t.title), t.display_name || t.title);
    if (btn.dataset.action === 'tpl-edit') openTemplateModal(t);
    if (btn.dataset.action === 'tpl-delete') openTemplateDelete(t);
  });

  // Database
  document.getElementById('db-run-btn').addEventListener('click', () => runDbQuery());
  document.getElementById('db-export-btn').addEventListener('click', exportDbQuery);
  document.getElementById('db-editor').addEventListener('keydown', e => {
    if ((e.ctrlKey || e.metaKey) && e.key === 'Enter') { e.preventDefault(); runDbQuery(); }
  });
  document.getElementById('db-table-filter').addEventListener('input', renderDbTables);
  document.getElementById('db-table-list').addEventListener('click', e => {
    const btn = e.target.closest('[data-table]');
    if (!btn) return;
    document.getElementById('db-editor').value = 'SELECT * FROM `' + btn.dataset.table + '` ORDER BY 1 DESC LIMIT 100';
    runDbQuery();
  });
  document.getElementById('db-history').addEventListener('change', e => {
    if (e.target.value !== '') document.getElementById('db-editor').value = dbHistory()[Number(e.target.value)] || '';
    e.target.value = '';
  });
  document.getElementById('db-results').addEventListener('click', e => {
    const btn = e.target.closest('[data-row]');
    if (btn) openRowEditor(Number(btn.dataset.row));
  });
  document.getElementById('db-confirm-nowhere').addEventListener('change', updateDbConfirmButton);
  document.getElementById('db-confirm-btn').addEventListener('click', applyDbWrite);
  document.getElementById('db-row-save-btn').addEventListener('click', saveRowEdit);

  // Logs
  document.getElementById('log-refresh-btn').addEventListener('click', () => loadLogs());
  document.getElementById('log-download-btn').addEventListener('click', downloadLog);
  ['log-file', 'log-level', 'log-limit', 'log-type', 'log-org'].forEach(id =>
    document.getElementById(id).addEventListener('change', () => loadLogs()));
  ['log-search', 'log-email'].forEach(id => document.getElementById(id).addEventListener('input', () => {
    clearTimeout(logSearchTimeout);
    logSearchTimeout = setTimeout(loadLogs, 400);
  }));
  document.getElementById('log-live').addEventListener('change', setLogAutoRefresh);
  document.getElementById('log-list').addEventListener('click', e => {
    // Clicking a user or school tag filters the list down to it
    const tag = e.target.closest('[data-filter-email], [data-filter-org]');
    if (tag) {
      if (tag.dataset.filterEmail) document.getElementById('log-email').value = tag.dataset.filterEmail;
      if (tag.dataset.filterOrg) setLogOrgFilter(tag.dataset.filterOrg);
      loadLogs();
      return;
    }
    const entry = e.target.closest('.log-entry.has-meta');
    if (entry && !window.getSelection().toString()) entry.classList.toggle('open');
  });

  // Send message
  document.getElementById('msg-channel').addEventListener('click', e => {
    const btn = e.target.closest('[data-channel]');
    if (btn) setMsgChannel(btn.dataset.channel);
  });
  document.getElementById('msg-template').addEventListener('change', applyMsgTemplate);
  document.getElementById('msg-send-btn').addEventListener('click', sendMessage);
  document.getElementById('msg-reset-btn').addEventListener('click', () => resetCompose(msgChannel));
  document.getElementById('msg-enquiry-clear').addEventListener('click', clearMsgEnquiry);
  document.getElementById('msg-chips').addEventListener('click', e => {
    const chip = e.target.closest('[data-ph]');
    if (chip) insertAtCursor(document.getElementById('msg-body'), chip.dataset.ph);
  });

  // Email / WhatsApp templates
  document.querySelectorAll('[data-add-template]').forEach(btn =>
    btn.addEventListener('click', () => openMsgTemplateModal(btn.dataset.addTemplate, null)));
  ['EMAIL', 'WHATSAPP'].forEach(channel => {
    document.getElementById('mt-' + channel + '-body').addEventListener('click', e => {
      const btn = e.target.closest('[data-mt-action]');
      if (!btn) return;
      const t = (msgTemplates[channel] || []).find(x => String(x.id) === btn.dataset.id);
      if (!t) return;
      if (btn.dataset.mtAction === 'edit') openMsgTemplateModal(channel, t);
      if (btn.dataset.mtAction === 'delete') deleteMsgTemplate(t);
      if (btn.dataset.mtAction === 'use') { msgComposeReady = true; switchTab('messages'); setMsgChannel(channel, t.id); }
    });
  });
  document.getElementById('mt-save-btn').addEventListener('click', saveMsgTemplate);
  document.getElementById('mt-chips').addEventListener('click', e => {
    const chip = e.target.closest('[data-ph]');
    if (chip) insertAtCursor(document.getElementById('mt-body'), chip.dataset.ph);
  });

  // Modals — close on backdrop click or [data-close] button
  document.querySelectorAll('.modal-overlay').forEach(overlay => {
    overlay.addEventListener('click', e => {
      if (e.target === overlay) closeModal(overlay.id);
    });
  });
  document.querySelectorAll('[data-close]').forEach(btn => {
    btn.addEventListener('click', () => closeModal(btn.dataset.close));
  });

  // Modal submit buttons
  document.getElementById('expiry-submit-btn').addEventListener('click', submitExtendExpiry);
  document.getElementById('delete-submit-btn').addEventListener('click', submitDelete);
  document.getElementById('sub-submit-btn').addEventListener('click', submitSubscription);
  document.getElementById('features-submit-btn').addEventListener('click', submitFeatures);
  document.getElementById('feature-defaults-save').addEventListener('click', saveFeatureDefaults);
  document.getElementById('perm-submit-btn').addEventListener('click', submitResetRolePermissions);

  // Direct login / Impersonate modal actions
  document.getElementById('imp-copy-token-btn').addEventListener('click', () => {
    const val = document.getElementById('imp-token').value;
    if (val) { navigator.clipboard.writeText(val); toast('Access token copied!', 'success'); }
  });
  document.getElementById('imp-copy-refresh-btn').addEventListener('click', () => {
    const val = document.getElementById('imp-refresh-token').value;
    if (val) { navigator.clipboard.writeText(val); toast('Refresh token copied!', 'success'); }
  });
  document.getElementById('imp-copy-json-btn').addEventListener('click', () => {
    const val = document.getElementById('imp-json').value;
    if (val) { navigator.clipboard.writeText(val); toast('Session JSON copied!', 'success'); }
  });
  document.getElementById('imp-launch-btn').addEventListener('click', () => {
    const token = document.getElementById('imp-token').value;
    const refreshToken = document.getElementById('imp-refresh-token').value;
    if (!token) return;

    // Use app.ellifo.com on production, or location.origin if running on local dev
    const isLocal = window.location.hostname === 'localhost' || window.location.hostname === '127.0.0.1';
    const baseUrl = isLocal ? window.location.origin : 'https://app.ellifo.com';

    // Only a short one-time code goes in the URL; the app exchanges it for the
    // session. Putting tokens + user/org JSON here made the URL too long.
    const url = new URL(baseUrl);
    if (impLoginCode) {
      url.searchParams.set('login_code', impLoginCode);
      impLoginCode = null; // single use
    } else {
      url.searchParams.set('token', token);
      if (refreshToken) url.searchParams.set('refreshToken', refreshToken);
    }

    try {
      localStorage.setItem('auth_token', token);
      localStorage.setItem('token', token);
      if (impUserCache) localStorage.setItem('user', JSON.stringify(impUserCache));
      if (impOrgCache) localStorage.setItem('organization', JSON.stringify(impOrgCache));
    } catch (e) {}

    window.open(url.toString(), '_blank');
  });

  // Table action delegation
  document.getElementById('org-table-body').addEventListener('click', e => {
    const btn = e.target.closest('[data-action]');
    if (!btn) return;
    if (btn.dataset.action === 'impersonate') impersonateSchool(btn.dataset.id);
    if (btn.dataset.action === 'usage') openUsageModal(btn.dataset.id);
    if (btn.dataset.action === 'msg-email') messageSchool(btn.dataset.id, 'EMAIL');
    if (btn.dataset.action === 'msg-whatsapp') messageSchool(btn.dataset.id, 'WHATSAPP');
    if (btn.dataset.action === 'menu') { e.stopPropagation(); openOrgMenu(btn); }
  });
  document.getElementById('org-row-menu').addEventListener('click', e => {
    const item = e.target.closest('[data-menu]');
    if (!item) return;
    const org = orgById[menuOrgId];
    closeOrgMenu();
    if (!org) return;
    const id = String(org.id);
    const action = item.dataset.menu;
    if (action === 'impersonate') impersonateSchool(id);
    if (action === 'usage') openUsageModal(id);
    if (action === 'logs') { switchTab('logs'); setLogOrgFilter(id); loadLogs(); }
    if (action === 'toggle') toggleStatus(id, !!org.is_active, org.name);
    if (action === 'expiry') openExpiryModal(id, org.name);
    if (action === 'sub') openSubModal(id, org.name, org.subscription_status || 'ACTIVE');
    if (action === 'perm') openPermModal(id, org.name);
    if (action === 'features') openFeaturesModal(id, org.name);
    if (action === 'delete') openDeleteModal(id, org.name);
  });
  document.addEventListener('click', e => {
    if (!e.target.closest('#org-row-menu')) closeOrgMenu();
  });
  window.addEventListener('resize', closeOrgMenu);
  window.addEventListener('scroll', closeOrgMenu, true);
  document.addEventListener('keydown', e => { if (e.key === 'Escape') closeOrgMenu(); });
});

// ── AUTH ──────────────────────────────────────────────
let resendTimer = null;

function loginMessage(kind, text) {
  const err = document.getElementById('login-error');
  const info = document.getElementById('login-info');
  err.style.display = kind === 'error' ? 'block' : 'none';
  info.style.display = kind === 'info' ? 'block' : 'none';
  if (kind === 'error') err.textContent = text;
  if (kind === 'info') info.textContent = text;
}

function showLoginStep(step) {
  document.getElementById('login-step-email').style.display = step === 'email' ? 'block' : 'none';
  document.getElementById('login-step-otp').style.display = step === 'otp' ? 'block' : 'none';
  loginMessage(null);
  if (step === 'email') document.getElementById('login-email').focus();
  if (step === 'otp') {
    document.getElementById('login-otp').value = '';
    document.getElementById('login-otp').focus();
  }
}

// Resend is allowed again after 30 seconds
function startResendCooldown() {
  const btn = document.getElementById('login-resend');
  let left = 30;
  clearInterval(resendTimer);
  btn.disabled = true;
  btn.textContent = 'Resend code (' + left + 's)';
  resendTimer = setInterval(() => {
    left -= 1;
    if (left <= 0) {
      clearInterval(resendTimer);
      btn.disabled = false;
      btn.textContent = 'Resend code';
    } else {
      btn.textContent = 'Resend code (' + left + 's)';
    }
  }, 1000);
}

async function postJson(path, body) {
  const res = await fetch(`${API}${path}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body)
  });
  return res.json();
}

async function requestLoginCode() {
  const email = document.getElementById('login-email').value.trim();
  const btn = document.getElementById('login-btn');
  if (!email) {
    loginMessage('error', 'Please enter your email.');
    return;
  }

  btn.textContent = 'Sending code…';
  btn.disabled = true;
  try {
    const data = await postJson('/super-admin/login/request-otp', { email });
    if (data.success) {
      document.getElementById('login-otp-email').textContent = email;
      showLoginStep('otp');
      loginMessage('info', data.message);
      startResendCooldown();
    } else {
      loginMessage('error', data.message || 'Could not send the code.');
    }
  } catch {
    loginMessage('error', 'Could not reach server. Check your connection.');
  } finally {
    btn.textContent = 'Send Login Code';
    btn.disabled = false;
  }
}

async function verifyLoginCode() {
  const email = document.getElementById('login-email').value.trim();
  const otp = document.getElementById('login-otp').value.trim();
  const btn = document.getElementById('login-verify-btn');
  if (!/^\d{6}$/.test(otp)) {
    loginMessage('error', 'Enter the 6-digit code from the email.');
    return;
  }
  if (btn.disabled) return;

  btn.textContent = 'Verifying…';
  btn.disabled = true;
  try {
    const data = await postJson('/super-admin/login/verify-otp', { email, otp });
    if (data.success) {
      token = data.token;
      adminEmail = data.email;
      localStorage.setItem('xp_admin_token', token);
      localStorage.setItem('xp_admin_email', adminEmail);
      clearInterval(resendTimer);
      showDashboard();
    } else {
      loginMessage('error', data.message || 'Invalid code.');
      document.getElementById('login-otp').value = '';
      document.getElementById('login-otp').focus();
    }
  } catch {
    loginMessage('error', 'Could not reach server. Check your connection.');
  } finally {
    btn.textContent = 'Verify & Sign In';
    btn.disabled = false;
  }
}

function logout() {
  clearInterval(logTimer);
  logTimer = null;
  localStorage.removeItem('xp_admin_token');
  localStorage.removeItem('xp_admin_email');
  token = '';
  adminEmail = '';
  document.getElementById('login-page').style.display = 'flex';
  document.getElementById('dashboard-page').style.display = 'none';
  document.getElementById('login-email').value = '';
  showLoginStep('email');
}

function showDashboard() {
  document.getElementById('login-page').style.display = 'none';
  document.getElementById('dashboard-page').style.display = 'block';
  document.getElementById('admin-email-display').textContent = adminEmail;
  loadStats();
  loadOrganizations();
}

// ── SIDEBAR HELPERS ──────────────────────────────────
function toggleSidebar() {
  const sidebar = document.getElementById('sidebar');
  const backdrop = document.getElementById('sidebar-backdrop');
  if (sidebar && backdrop) {
    sidebar.classList.toggle('open');
    backdrop.classList.toggle('open');
  }
}

function closeSidebar() {
  const sidebar = document.getElementById('sidebar');
  const backdrop = document.getElementById('sidebar-backdrop');
  if (sidebar && backdrop) {
    sidebar.classList.remove('open');
    backdrop.classList.remove('open');
  }
}

// ── TABS ──────────────────────────────────────────────
let ceLoadedOnce = false;
let otpLoadedOnce = false;
let tplLoadedOnce = false;
let dbLoadedOnce = false;
let logLoadedOnce = false;
function switchTab(tab) {
  closeSidebar();
  document.querySelectorAll('.tab-btn').forEach(b => b.classList.toggle('active', b.dataset.tab === tab));
  document.getElementById('tab-organizations').classList.toggle('active', tab === 'organizations');
  document.getElementById('tab-contact-enquiries').classList.toggle('active', tab === 'contact-enquiries');
  document.getElementById('tab-otps').classList.toggle('active', tab === 'otps');
  document.getElementById('tab-templates').classList.toggle('active', tab === 'templates');
  document.getElementById('tab-features').classList.toggle('active', tab === 'features');
  if (tab === 'features') loadFeatureDefaults();
  document.getElementById('tab-database').classList.toggle('active', tab === 'database');
  document.getElementById('tab-logs').classList.toggle('active', tab === 'logs');
  ['messages', 'message-history', 'email-templates', 'whatsapp-templates'].forEach(t =>
    document.getElementById('tab-' + t).classList.toggle('active', tab === t));
  // First visit only; replyToEnquiry and "Use" set the channel themselves
  if (tab === 'messages' && !msgComposeReady) { msgComposeReady = true; setMsgChannel(msgChannel); }
  // Reloaded on every visit so messages just sent show up
  if (tab === 'message-history') loadMessageHistory();
  if (tab === 'email-templates') loadMsgTemplates('EMAIL', true);
  if (tab === 'whatsapp-templates') loadMsgTemplates('WHATSAPP', true);
  // Auto refresh only while the Logs tab is open
  if (tab !== 'logs') { clearInterval(logTimer); logTimer = null; }
  else setLogAutoRefresh();
  if (tab === 'contact-enquiries' && !ceLoadedOnce) {
    ceLoadedOnce = true;
    loadContactEnquiries();
  }
  if (tab === 'otps' && !otpLoadedOnce) {
    otpLoadedOnce = true;
    loadOtps();
  }
  if (tab === 'templates' && !tplLoadedOnce) {
    tplLoadedOnce = true;
    loadTemplates();
  }
  if (tab === 'logs' && !logLoadedOnce) {
    logLoadedOnce = true;
    loadLogFiles();
  }
  if (tab === 'database' && !dbLoadedOnce) {
    dbLoadedOnce = true;
    loadDbTables();
    renderDbHistory();
  }
}

// ── API HELPER ────────────────────────────────────────
async function apiFetch(path, options) {
  const opts = options || {};
  const res = await fetch(`${API}${path}`, {
    ...opts,
    headers: Object.assign(
      { 'Content-Type': 'application/json', 'Authorization': 'Bearer ' + token },
      opts.headers || {}
    )
  });
  if (res.status === 401) {
    logout();
    toast('Session expired. Please login again.', 'error');
    return null;
  }
  return res.json();
}

// ── STATS ─────────────────────────────────────────────
async function loadStats() {
  const data = await apiFetch('/super-admin/stats');
  if (!data || !data.success) return;
  const s = data.stats;
  document.getElementById('stat-total').textContent = s.total_organizations;
  document.getElementById('stat-active').textContent = s.active_organizations;
  document.getElementById('stat-inactive').textContent = s.inactive_organizations;
  document.getElementById('stat-students').textContent = s.total_students;
  document.getElementById('stat-teachers').textContent = s.total_teachers;
}

// ── ORGANIZATIONS TABLE ───────────────────────────────
function onSearch() {
  clearTimeout(searchTimeout);
  searchTimeout = setTimeout(loadOrganizations, 400);
}

async function loadOrganizations() {
  const q = document.getElementById('search-input').value.trim();
  const tbody = document.getElementById('org-table-body');
  tbody.innerHTML = '<tr class="empty-row"><td colspan="8">Loading...</td></tr>';

  const url = q
    ? '/super-admin/organizations?search=' + encodeURIComponent(q)
    : '/super-admin/organizations';

  const data = await apiFetch(url);

  if (!data) return;
  if (!data.success) {
    tbody.innerHTML = '<tr class="empty-row"><td colspan="8">Error: ' + esc(data.message) + '</td></tr>';
    return;
  }

  const orgs = data.organizations;
  orgs.forEach(o => { orgById[o.id] = o; });
  // The full list (not a search result) feeds the school filter on the Logs tab
  if (!q) fillLogOrgOptions(orgs);
  if (!orgs.length) {
    tbody.innerHTML = '<tr class="empty-row"><td colspan="8">No organizations found.</td></tr>';
    return;
  }

  const subBadgeMap = {
    ACTIVE: 'badge-active',
    TRIAL: 'badge-trial',
    EXPIRED: 'badge-expired',
    CANCELLED: 'badge-cancelled'
  };

  tbody.innerHTML = orgs.map((org, i) => {
    const expiry = org.trial_ends_at ? new Date(org.trial_ends_at) : null;
    const now = new Date();
    const daysLeft = expiry ? Math.ceil((expiry - now) / 86400000) : null;
    let expiryClass = '';
    let expiryText = expiry ? expiry.toLocaleDateString('en-IN') : '—';
    if (expiry) {
      if (daysLeft < 0) { expiryClass = 'expired'; expiryText += ' (Expired)'; }
      else if (daysLeft <= 7) { expiryClass = 'soon'; expiryText += ' (' + daysLeft + 'd left)'; }
    }

    const subBadge = subBadgeMap[org.subscription_status] || 'badge-inactive';
    const isActive = !!org.is_active;

    return '<tr>' +
      '<td style="color:var(--text-muted);font-size:12px">' + (i + 1) + '</td>' +
      '<td>' +
        '<div class="org-name">' + esc(org.name) + '</div>' +
        '<div class="org-meta">✉️ ' + esc(org.email || org.owner_email || '—') + ' · 📞 ' + esc(org.phone || org.owner_phone || '—') + '</div>' +
        (org.owner_name || org.owner_phone || org.owner_email
          ? '<div class="org-meta">👤 Registered by ' + esc(org.owner_name || '—') +
            (org.owner_phone ? ' · 📱 ' + esc(org.owner_phone) : '') +
            (org.owner_email ? ' · ' + esc(org.owner_email) : '') + '</div>'
          : '') +
        (org.city ? '<div class="org-meta">' + esc(org.city) + (org.state ? ', ' + esc(org.state) : '') + '</div>' : '') +
      '</td>' +
      '<td><span class="badge ' + (isActive ? 'badge-active' : 'badge-inactive') + '">' +
        (isActive ? '● Active' : '● Inactive') +
      '</span></td>' +
      '<td class="count-cell"><div class="count-num count-students">' + org.student_count + (org.max_students != null ? ' / ' + org.max_students : '') + '</div><div style="font-size:11px;color:var(--text-muted)">' + (org.max_students != null ? 'students / limit' : 'students') + '</div></td>' +
      '<td class="count-cell"><div class="count-num count-teachers">' + org.teacher_count + '</div><div style="font-size:11px;color:var(--text-muted)">teachers</div></td>' +
      '<td><span class="badge ' + subBadge + '">' + esc(org.subscription_status || '—') + '</span></td>' +
      '<td><div class="expiry-date ' + expiryClass + '">' + expiryText + '</div></td>' +
      '<td><div class="actions">' +
        '<button class="btn btn-sm btn-ghost" data-action="msg-email" data-id="' + org.id + '" title="Email this school">✉ Email</button>' +
        '<button class="btn btn-sm btn-whatsapp" data-action="msg-whatsapp" data-id="' + org.id + '" title="WhatsApp this school">WhatsApp</button>' +
        '<button class="btn btn-sm btn-primary" data-action="impersonate" data-id="' + org.id + '" title="Direct login to school">🔑 Login</button>' +
        '<button class="btn btn-sm btn-ghost" data-action="usage" data-id="' + org.id + '">📊 Data</button>' +
        '<button class="btn btn-sm btn-ghost kebab" data-action="menu" data-id="' + org.id + '" title="More actions" aria-label="More actions">⋮</button>' +
      '</div></td>' +
    '</tr>';
  }).join('');
}

// ── ORG ROW MENU ──────────────────────────────────────
const orgById = {};
let menuOrgId = null;

function openOrgMenu(btn) {
  const menu = document.getElementById('org-row-menu');
  if (menu.classList.contains('open') && menuOrgId === btn.dataset.id) { closeOrgMenu(); return; }
  menuOrgId = btn.dataset.id;
  const org = orgById[menuOrgId];
  const toggle = document.getElementById('org-menu-toggle');
  toggle.textContent = org && org.is_active ? '⏸ Deactivate' : '▶ Activate';
  menu.classList.add('open');
  // Fixed position so the table's overflow does not clip it; flip up near the bottom
  const r = btn.getBoundingClientRect();
  const w = menu.offsetWidth, h = menu.offsetHeight;
  menu.style.left = Math.max(8, Math.min(r.right - w, window.innerWidth - w - 8)) + 'px';
  menu.style.top = (r.bottom + h + 8 > window.innerHeight ? Math.max(8, r.top - h - 4) : r.bottom + 4) + 'px';
}

function closeOrgMenu() {
  document.getElementById('org-row-menu').classList.remove('open');
  menuOrgId = null;
}

// ── SCHOOL USAGE ──────────────────────────────────────
function fmtNum(n) {
  return n === null || n === undefined ? '—' : Number(n).toLocaleString('en-IN');
}

function fmtWhen(value) {
  if (!value) return { text: 'Never', cls: 'never' };
  const d = new Date(value);
  const days = Math.floor((Date.now() - d) / 86400000);
  const ago = days <= 0 ? 'today' : days === 1 ? 'yesterday' : days + ' days ago';
  return { text: d.toLocaleDateString('en-IN') + ' · ' + ago, cls: days > 14 ? 'stale' : '' };
}

function usageCards(items) {
  return '<div class="usage-grid">' + items.map(([label, value]) =>
    '<div class="usage-card"><div class="num' + (!value ? ' zero' : '') + '">' + fmtNum(value) + '</div>' +
    '<div class="lbl">' + esc(label) + '</div></div>').join('') + '</div>';
}

function usageWhenCards(items) {
  return '<div class="usage-grid">' + items.map(([label, value]) => {
    const w = fmtWhen(value);
    return '<div class="usage-card"><div class="when ' + w.cls + '">' + esc(w.text) + '</div><div class="lbl">' + esc(label) + '</div></div>';
  }).join('') + '</div>';
}

function usageSection(title, html) {
  return '<div class="usage-section"><h4>' + esc(title) + '</h4>' + html + '</div>';
}

async function openUsageModal(id) {
  const org = orgById[id];
  document.getElementById('usage-title').textContent = org ? org.name : 'School data';
  document.getElementById('usage-sub').textContent = 'Loading...';
  const body = document.getElementById('usage-body');
  body.innerHTML = '<div style="padding:32px;text-align:center;color:var(--text-muted)">Loading...</div>';
  document.getElementById('usage-modal').classList.add('open');

  const data = await apiFetch('/super-admin/organizations/' + id + '/usage');
  if (!data) return;
  if (!data.success) {
    document.getElementById('usage-sub').textContent = '';
    body.innerHTML = '<div style="padding:32px;text-align:center;color:var(--danger)">' + esc(data.message || 'Could not load school data') + '</div>';
    return;
  }

  const o = data.organization;
  const u = data.usage;
  document.getElementById('usage-sub').textContent = 'School #' + o.id + ' · ' + (o.email || '—') +
    (o.created_at ? ' · joined ' + new Date(o.created_at).toLocaleDateString('en-IN') : '');

  const roleRows = Object.entries(u.people.roles || {}).sort((a, b) => b[1].total - a[1].total);
  const perm = u.permissions;
  const permHtml =
    '<div class="org-meta" style="margin-bottom:10px">' +
      (perm.custom_role_defaults ? 'This school has its own default permissions per role. ' : 'Uses the standard default permissions per role. ') +
      fmtNum(perm.customised_users) + ' user(s) have permissions changed from their role default.' +
    '</div>' +
    (perm.users.length
      ? '<div class="table-wrap"><table class="usage-table"><thead><tr><th>User</th><th>Role</th><th>Added</th><th>Removed</th></tr></thead><tbody>' +
          perm.users.map(p => '<tr><td><div class="org-name">' + esc(p.name || '—') + '</div><div class="org-meta">' + esc(p.email) + '</div></td>' +
            '<td>' + esc(p.role) + '</td><td style="color:var(--success)">+' + p.added + '</td><td style="color:var(--danger)">−' + p.removed + '</td></tr>').join('') +
        '</tbody></table></div>' +
        (perm.customised_users > perm.users.length ? '<div class="org-meta" style="margin-top:6px">Showing first ' + perm.users.length + '.</div>' : '')
      : '');

  body.innerHTML =
    usageSection('Last activity', usageWhenCards([
      ['Last login', u.activity.last_login],
      ['Last attendance', u.activity.last_attendance],
      ['Last homework', u.activity.last_homework],
      ['Last exam', u.activity.last_exam],
      ['Last fee payment', u.activity.last_fee_payment],
      ['Last document', u.activity.last_document],
    ]) + '<div style="margin-top:10px">' + usageCards([
      ['Users active in 7 days', u.activity.active_users_7d],
      ['Users active in 30 days', u.activity.active_users_30d],
    ]) + '</div>') +
    usageSection('People', usageCards([
      ['Users', u.people.users], ['Students', u.people.students], ['Teachers', u.people.teachers],
      ...roleRows.map(([role, r]) => [role.replace(/_/g, ' ').toLowerCase().replace(/^./, c => c.toUpperCase()) + ' users', r.total]),
    ])) +
    usageSection('Classes & academics', usageCards([
      ['Standards (classes)', u.academics.standards], ['Subjects', u.academics.subjects],
      ['Academic years', u.academics.academic_years], ['Teacher-subject assignments', u.academics.teacher_assignments],
      ['Students in classes', u.academics.class_enrolments], ['Timetable slots', u.academics.timetable_slots],
      ['Academic planner entries', u.academics.planner_entries],
    ])) +
    usageSection('Attendance', usageCards([
      ['Attendance records', u.attendance.records], ['Days marked', u.attendance.days_marked],
      ['Subject attendance records', u.attendance.subject_records],
    ])) +
    usageSection('Homework, exams & tests', usageCards([
      ['Homework assigned', u.homework.assigned], ['Homework submissions', u.homework.submissions],
      ['Exams', u.exams.exams], ['Exam results', u.exams.results], ['Online tests', u.exams.online_tests],
      ['Skills', u.exams.skills], ['Skill results', u.exams.skill_results],
    ])) +
    usageSection('Fees', usageCards([
      ['Fee structures', u.fees.structures], ['Fees assigned', u.fees.assigned],
      ['Payments', u.fees.payments], ['Collected (₹)', u.fees.collected],
    ])) +
    usageSection('Other', usageCards([
      ['Notifications sent', u.other.notifications], ['Documents generated', u.other.documents],
      ['Enquiries', u.other.enquiries], ['Admissions', u.other.admissions],
    ])) +
    usageSection('Permissions', permHtml);
}

// ── DIRECT SCHOOL LOGIN (IMPERSONATION) ────────────────
let impUserCache = null;
let impOrgCache = null;
let impLoginCode = null;

async function impersonateSchool(id) {
  const org = orgById[id];
  document.getElementById('imp-title').textContent = '🔑 Direct School Login - ' + (org ? org.name : 'School #' + id);
  document.getElementById('imp-sub').textContent = 'Authenticating as school admin...';
  document.getElementById('imp-user-info').value = 'Connecting to school account...';
  document.getElementById('imp-token').value = '';
  document.getElementById('imp-refresh-token').value = '';
  document.getElementById('imp-json').value = '';
  impLoginCode = null;

  document.getElementById('impersonate-modal').classList.add('open');

  const data = await apiFetch('/super-admin/organizations/' + id + '/impersonate', {
    method: 'POST'
  });

  if (!data) return;
  if (!data.success) {
    document.getElementById('imp-sub').textContent = 'Login failed';
    document.getElementById('imp-user-info').value = 'Error: ' + (data.message || 'Could not log into school');
    toast(data.message || 'Login failed', 'error');
    return;
  }

  impUserCache = data.user;
  impOrgCache = data.organization;
  impLoginCode = data.loginCode || null;

  document.getElementById('imp-sub').textContent = 'Successfully authenticated as ' + data.user.role + ' for ' + data.organization.name;
  document.getElementById('imp-user-info').value = (data.user.first_name || '') + ' ' + (data.user.last_name || '') + ' (' + data.user.email + ') — Role: ' + data.user.role + ' [Org ID: ' + data.organization.id + ']';
  document.getElementById('imp-token').value = data.token;
  document.getElementById('imp-refresh-token').value = data.refreshToken || '';

  const fullPayload = {
    success: true,
    token: data.token,
    refreshToken: data.refreshToken,
    user: data.user,
    organization: data.organization
  };
  document.getElementById('imp-json').value = JSON.stringify(fullPayload, null, 2);

  toast(data.message || 'Logged in successfully', 'success');
}

// ── TOGGLE STATUS ─────────────────────────────────────
async function toggleStatus(id, currentActive, name) {
  const action = currentActive ? 'deactivate' : 'activate';
  if (!confirm('Are you sure you want to ' + action + ' "' + name + '"?')) return;

  const data = await apiFetch('/super-admin/organizations/' + id + '/toggle-status', { method: 'PATCH' });
  if (data && data.success) {
    toast(data.message, 'success');
    loadStats();
    loadOrganizations();
  } else {
    toast((data && data.message) || 'Failed', 'error');
  }
}

// ── EXPIRY MODAL ──────────────────────────────────────
function openExpiryModal(id, name) {
  pendingOrgId = id;
  document.getElementById('expiry-org-name').value = name;
  document.getElementById('expiry-days').value = '';
  document.getElementById('expiry-date').value = '';
  document.getElementById('expiry-status').value = 'ACTIVE';
  document.getElementById('expiry-modal').classList.add('open');
}

async function submitExtendExpiry() {
  const days = document.getElementById('expiry-days').value;
  const date = document.getElementById('expiry-date').value;
  const status = document.getElementById('expiry-status').value;

  if (!days && !date) { toast('Enter days or a specific date.', 'error'); return; }

  const body = { subscription_status: status };
  if (date) body.date = date;
  else body.days = parseInt(days, 10);

  const data = await apiFetch('/super-admin/organizations/' + pendingOrgId + '/extend-expiry', {
    method: 'POST',
    body: JSON.stringify(body)
  });

  if (data && data.success) {
    toast(data.message, 'success');
    closeModal('expiry-modal');
    loadOrganizations();
  } else {
    toast((data && data.message) || 'Failed', 'error');
  }
}

// ── SUBSCRIPTION MODAL ────────────────────────────────
function openSubModal(id, name, currentStatus) {
  pendingOrgId = id;
  document.getElementById('sub-org-name').value = name;
  document.getElementById('sub-status').value = currentStatus || 'ACTIVE';
  document.getElementById('sub-modal').classList.add('open');
}

async function submitSubscription() {
  const status = document.getElementById('sub-status').value;
  const data = await apiFetch('/super-admin/organizations/' + pendingOrgId + '/subscription', {
    method: 'PATCH',
    body: JSON.stringify({ subscription_status: status })
  });
  if (data && data.success) {
    toast(data.message, 'success');
    closeModal('sub-modal');
    loadOrganizations();
  } else {
    toast((data && data.message) || 'Failed', 'error');
  }
}

// ── FEATURES & STUDENT LIMIT ──────────────────────────
let featureCatalog = null;

async function getFeatureCatalog(force) {
  if (featureCatalog && !force) return featureCatalog;
  const data = await apiFetch('/super-admin/features');
  if (!data || !data.success) { toast((data && data.message) || 'Failed to load features', 'error'); return null; }
  featureCatalog = data.features;
  return featureCatalog;
}

async function loadFeatureDefaults() {
  const body = document.getElementById('feature-defaults-body');
  const features = await getFeatureCatalog(true);
  if (!features) return;
  body.innerHTML = features.map(f =>
    '<tr><td><strong>' + esc(f.label) + '</strong></td>' +
    '<td style="color:var(--text-muted)">' + esc(f.description) + '</td>' +
    '<td><input type="checkbox" data-feature-default="' + esc(f.key) + '"' + (f.enabled_by_default ? ' checked' : '') + ' /></td></tr>'
  ).join('');
}

async function saveFeatureDefaults() {
  const defaults = {};
  document.querySelectorAll('[data-feature-default]').forEach(cb => { defaults[cb.dataset.featureDefault] = cb.checked; });
  const data = await apiFetch('/super-admin/features/defaults', { method: 'PUT', body: JSON.stringify({ defaults }) });
  if (data && data.success) { toast('Default features saved', 'success'); featureCatalog = null; loadFeatureDefaults(); }
  else toast((data && data.message) || 'Failed', 'error');
}

async function openFeaturesModal(id, name) {
  pendingOrgId = id;
  document.getElementById('features-org-name').value = name;
  const body = document.getElementById('features-modal-body');
  body.innerHTML = '<tr><td>Loading...</td></tr>';
  document.getElementById('features-modal').classList.add('open');

  const [features, school] = await Promise.all([
    getFeatureCatalog(true),
    apiFetch('/super-admin/organizations/' + id + '/features'),
  ]);
  if (!features || !school || !school.success) {
    body.innerHTML = '<tr><td>' + esc((school && school.message) || 'Failed to load') + '</td></tr>';
    return;
  }
  const overrides = school.overrides || {};
  document.getElementById('features-max-students').value = school.max_students == null ? '' : school.max_students;
  document.getElementById('features-student-count').textContent =
    'Currently ' + school.student_count + ' active student(s)' + (school.max_students == null ? ' · no limit' : '');
  body.innerHTML = features.map(f => {
    const current = overrides[f.key] === true ? 'on' : overrides[f.key] === false ? 'off' : 'default';
    const opt = (v, label) => '<option value="' + v + '"' + (current === v ? ' selected' : '') + '>' + label + '</option>';
    return '<tr><td><strong>' + esc(f.label) + '</strong><div class="form-hint">' + esc(f.description) + '</div></td>' +
      '<td style="width:170px"><select class="status-select" data-feature="' + esc(f.key) + '">' +
      opt('default', 'Default (' + (f.enabled_by_default ? 'On' : 'Off') + ')') + opt('on', 'On') + opt('off', 'Off') +
      '</select></td></tr>';
  }).join('');
}

async function submitFeatures() {
  const overrides = {};
  document.querySelectorAll('#features-modal-body [data-feature]').forEach(sel => {
    overrides[sel.dataset.feature] = sel.value === 'on' ? true : sel.value === 'off' ? false : null;
  });
  const raw = document.getElementById('features-max-students').value.trim();
  const maxStudents = raw === '' ? null : Number(raw);
  if (maxStudents !== null && (!Number.isInteger(maxStudents) || maxStudents < 0)) {
    toast('Student limit must be a whole number, or empty for unlimited', 'error');
    return;
  }
  const data = await apiFetch('/super-admin/organizations/' + pendingOrgId + '/features', {
    method: 'PUT',
    body: JSON.stringify({ overrides, max_students: maxStudents }),
  });
  if (data && data.success) {
    toast('School features saved', 'success');
    closeModal('features-modal');
    loadOrganizations();
  } else {
    toast((data && data.message) || 'Failed', 'error');
  }
}

// ── RESET ROLE PERMISSIONS MODAL ──────────────────────
function openPermModal(id, name) {
  pendingOrgId = id;
  document.getElementById('perm-org-name').value = name;
  document.getElementById('perm-role-select').value = 'ADMIN';
  document.getElementById('perm-modal').classList.add('open');
}

async function submitResetRolePermissions() {
  const role = document.getElementById('perm-role-select').value;
  const roleLabel = document.getElementById('perm-role-select').selectedOptions[0].textContent;
  const orgName = document.getElementById('perm-org-name').value;

  if (!confirm('Reset default permissions for all ' + roleLabel + ' users in "' + orgName + '"?')) return;

  const data = await apiFetch('/super-admin/organizations/' + pendingOrgId + '/reset-role-permissions', {
    method: 'POST',
    body: JSON.stringify({ role })
  });

  if (data && data.success) {
    toast(data.message, 'success');
    closeModal('perm-modal');
  } else {
    toast((data && data.message) || 'Failed to reset permissions', 'error');
  }
}

// ── DELETE MODAL ──────────────────────────────────────
function openDeleteModal(id, name) {
  pendingOrgId = id;
  document.getElementById('delete-org-name').textContent = name;
  document.getElementById('delete-modal').classList.add('open');
}

async function submitDelete() {
  const data = await apiFetch('/super-admin/organizations/' + pendingOrgId, { method: 'DELETE' });
  if (data && data.success) {
    toast(data.message, 'success');
    closeModal('delete-modal');
    loadStats();
    loadOrganizations();
  } else {
    toast((data && data.message) || 'Failed to delete', 'error');
  }
}

// ── HELPERS ───────────────────────────────────────────
function closeModal(id) {
  document.getElementById(id).classList.remove('open');
  pendingOrgId = null;
}

function esc(str) {
  if (!str) return '';
  return String(str)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

let toastTimer;
function toast(msg, type) {
  const el = document.getElementById('toast');
  el.textContent = msg;
  el.className = 'show ' + (type || 'info');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => { el.className = ''; }, 3500);
}

// ── CONTACT ENQUIRIES (website form leads and ones added by hand) ────
let ceCache = {};
let ceViewingId = null;   // enquiry shown in the details modal
let ceEditingId = null;   // null while adding
const SOURCE_LABELS = {
  website: 'Website', google_maps: 'Google Maps', phone: 'Phone call', referral: 'Referral',
  event: 'Event', walk_in: 'Walk-in', other: 'Other'
};
const sourceLabel = src => SOURCE_LABELS[src] || src || 'Website';

function fillSourceOptions(sources) {
  const filter = document.getElementById('ce-source-filter');
  if (filter.options.length <= 1) {
    filter.insertAdjacentHTML('beforeend', sources.map(src => '<option value="' + esc(src) + '">' + esc(sourceLabel(src)) + '</option>').join(''));
  }
  // Website enquiries only come from the website form
  document.getElementById('ce-f-source').innerHTML = sources.filter(src => src !== 'website')
    .map(src => '<option value="' + esc(src) + '">' + esc(sourceLabel(src)) + '</option>').join('');
}

const CE_FIELDS = ['name', 'organization_name', 'phone', 'email', 'city', 'source', 'address', 'maps_url', 'subject', 'message', 'status'];

function openEnquiryForm(r) {
  ceEditingId = r ? r.id : null;
  document.getElementById('ce-edit-title').textContent = r ? 'Edit Enquiry' : 'Add Enquiry';
  const sourceSelect = document.getElementById('ce-f-source');
  const fromWebsite = !!(r && r.source === 'website');
  // A website enquiry keeps its source
  if (fromWebsite) sourceSelect.innerHTML = '<option value="website">Website</option>';
  else fillSourceOptions(Object.keys(SOURCE_LABELS));
  sourceSelect.disabled = fromWebsite;
  CE_FIELDS.forEach(f => { document.getElementById('ce-f-' + f).value = r ? (r[f] || '') : ''; });
  sourceSelect.value = r ? (r.source || 'other') : 'google_maps';
  if (!r) document.getElementById('ce-f-status').value = 'NEW';
  document.getElementById('ce-edit-modal').classList.add('open');
  document.getElementById('ce-f-name').focus();
}

async function saveEnquiry(e, allowDuplicate) {
  const body = {};
  CE_FIELDS.forEach(f => { body[f] = document.getElementById('ce-f-' + f).value.trim(); });
  if (!body.name) { toast('Add the contact name.', 'error'); return; }
  if (!body.email && !body.phone) { toast('Add an email or a phone number.', 'error'); return; }
  if (allowDuplicate === true) body.allowDuplicate = true;

  const btn = document.getElementById('ce-save-btn');
  btn.disabled = true;
  try {
    const data = await apiFetch(ceEditingId ? '/super-admin/contact-enquiries/' + ceEditingId : '/super-admin/contact-enquiries', {
      method: ceEditingId ? 'PUT' : 'POST',
      body: JSON.stringify(body)
    });
    if (!data) return;
    if (!data.success) {
      if (data.duplicates && data.duplicates.length) {
        const list = data.duplicates.map(d => '• ' + [d.name, d.organization_name, d.phone, d.email].filter(Boolean).join(', ')).join('\n');
        if (confirm('This email or phone already has an enquiry:\n\n' + list + '\n\nAdd it anyway?')) saveEnquiry(null, true);
        return;
      }
      toast(data.message, 'error');
      return;
    }
    toast(data.message, 'success');
    closeModal('ce-edit-modal');
    const wasEditing = ceEditingId;
    await loadContactEnquiries();
    // Kept even when the current filters hide it
    ceCache[data.data.id] = { ...ceCache[data.data.id], ...data.data };
    // Refresh the details modal after an edit made from it
    if (wasEditing && document.getElementById('ce-message-modal').classList.contains('open')) viewContactEnquiry(wasEditing);
  } finally {
    btn.disabled = false;
  }
}

function onCeSearch() {
  clearTimeout(ceSearchTimeout);
  ceSearchTimeout = setTimeout(loadContactEnquiries, 400);
}

async function loadContactEnquiries() {
  const q = document.getElementById('ce-search-input').value.trim();
  const status = document.getElementById('ce-status-filter').value;
  const source = document.getElementById('ce-source-filter').value;
  const tbody = document.getElementById('ce-table-body');
  tbody.innerHTML = '<tr class="empty-row"><td colspan="7">Loading...</td></tr>';

  const params = new URLSearchParams();
  if (q) params.set('search', q);
  if (status) params.set('status', status);
  if (source) params.set('source', source);

  const data = await apiFetch('/super-admin/contact-enquiries' + (params.toString() ? '?' + params.toString() : ''));

  if (!data) return;
  if (!data.success) {
    tbody.innerHTML = '<tr class="empty-row"><td colspan="7">Error: ' + esc(data.message) + '</td></tr>';
    return;
  }

  if (data.sources) fillSourceOptions(data.sources);
  const rows = data.data || [];
  ceCache = {};
  rows.forEach(r => { ceCache[r.id] = r; });

  document.getElementById('ce-stat-total').textContent = rows.length;
  document.getElementById('ce-stat-new').textContent = rows.filter(r => r.status === 'NEW').length;
  document.getElementById('ce-stat-responded').textContent = rows.filter(r => r.status === 'RESPONDED').length;

  if (!rows.length) {
    tbody.innerHTML = '<tr class="empty-row"><td colspan="7">No contact enquiries found.</td></tr>';
    return;
  }

  const statusBadgeMap = { NEW: 'badge-new', READ: 'badge-read', RESPONDED: 'badge-responded', ARCHIVED: 'badge-archived' };

  tbody.innerHTML = rows.map((r, i) => {
    const received = new Date(r.created_at).toLocaleString('en-IN', { dateStyle: 'medium', timeStyle: 'short' });
    return '<tr>' +
      '<td style="color:var(--text-muted);font-size:12px">' + (i + 1) + '</td>' +
      '<td>' +
        '<div class="org-name">' + esc(r.name) + '</div>' +
        (r.organization_name || r.city
          ? '<div class="org-meta" style="color:var(--text)">' + esc([r.organization_name, r.city].filter(Boolean).join(', ')) + '</div>'
          : '') +
        '<div class="org-meta">' + esc([r.email, r.phone].filter(Boolean).join(' · ')) + '</div>' +
        '<span class="source-tag">' + esc(sourceLabel(r.source)) + '</span>' +
      '</td>' +
      '<td>' + esc(r.subject || '—') + '</td>' +
      '<td class="message-cell" title="' + esc(r.message) + '">' + esc(r.message || '—') + '</td>' +
      '<td>' +
        '<select class="status-select" data-status-select="' + r.id + '">' +
          ['NEW', 'READ', 'RESPONDED', 'ARCHIVED'].map(s =>
            '<option value="' + s + '"' + (s === r.status ? ' selected' : '') + '>' + s + '</option>'
          ).join('') +
        '</select>' +
        followupMeta(r.followups) +
      '</td>' +
      '<td><div class="expiry-date">' + received + '</div></td>' +
      '<td><div class="actions">' +
        '<button class="btn btn-sm btn-ghost" data-action="ce-view" data-id="' + r.id + '">View</button>' +
        '<button class="btn btn-sm btn-ghost" data-action="ce-edit" data-id="' + r.id + '">Edit</button>' +
        '<button class="btn btn-sm btn-primary" data-action="ce-email" data-id="' + r.id + '"' +
          (r.email ? '' : ' disabled title="No email address"') + '>Email</button>' +
        '<button class="btn btn-sm btn-whatsapp" data-action="ce-wa" data-id="' + r.id + '"' +
          (r.phone ? '' : ' disabled title="No phone number"') + '>WhatsApp</button>' +
        '<button class="btn btn-sm btn-danger" data-action="ce-delete" data-id="' + r.id + '">Delete</button>' +
      '</div></td>' +
    '</tr>';
  }).join('');
}

function viewContactEnquiry(id) {
  const r = ceCache[id];
  if (!r) return;
  const received = new Date(r.created_at).toLocaleString('en-IN', { dateStyle: 'medium', timeStyle: 'short' });

  let extraHtml = '';
  if (r.extra_data && typeof r.extra_data === 'object' && Object.keys(r.extra_data).length > 0) {
    extraHtml = '<div style="margin-top:14px; padding-top:14px; border-top:1px solid var(--border);">' +
      '<p style="font-size:11px; text-transform:uppercase; letter-spacing:0.05em; margin-bottom:8px;">Additional Fields</p>' +
      Object.entries(r.extra_data).map(([k, v]) =>
        '<p style="font-size:13px;"><strong style="color:var(--text)">' + esc(k) + ':</strong> ' + esc(typeof v === 'object' ? JSON.stringify(v) : String(v)) + '</p>'
      ).join('') +
      '</div>';
  }

  const place = [r.organization_name, r.city].filter(Boolean).join(', ');
  // maps_url is checked server side to be http(s)
  const mapsLink = /^https?:\/\//i.test(r.maps_url || '')
    ? '<p><a href="' + esc(r.maps_url) + '" target="_blank" rel="noopener noreferrer" style="color:var(--primary)">Open in Google Maps ↗</a></p>'
    : '';
  document.getElementById('ce-message-detail').innerHTML =
    '<p><strong style="color:var(--text)">' + esc(r.name) + '</strong>' + (place ? ' — ' + esc(place) : '') + '</p>' +
    '<p>' + esc([r.email, r.phone].filter(Boolean).join(' · ')) + '</p>' +
    (r.address ? '<p style="white-space:pre-wrap">' + esc(r.address) + '</p>' : '') +
    mapsLink +
    '<p style="margin-top:10px">' + esc(r.subject || 'No subject') + '</p>' +
    (r.message ? '<p style="margin-top:10px; color:var(--text); white-space:pre-wrap;">' + esc(r.message) + '</p>' : '') +
    extraHtml +
    '<p style="margin-top:14px; font-size:12px;">' +
      (r.source === 'website' ? 'Received ' : 'Added ') + received +
      ' · Source: ' + esc(sourceLabel(r.source)) + (r.created_by ? ' · by ' + esc(r.created_by) : '') +
    '</p>';
  ceViewingId = id;
  document.getElementById('ce-view-email').disabled = !r.email;
  document.getElementById('ce-view-wa').disabled = !r.phone;
  document.getElementById('ce-message-modal').classList.add('open');
  loadEnquiryFollowups(id);

  if (r.status === 'NEW') {
    updateContactEnquiryStatus(id, 'READ', true);
  }
}

async function updateContactEnquiryStatus(id, status, silent) {
  const data = await apiFetch('/super-admin/contact-enquiries/' + id + '/status', {
    method: 'PATCH',
    body: JSON.stringify({ status })
  });
  if (data && data.success) {
    if (!silent) toast('Status updated.', 'success');
    loadContactEnquiries();
  } else if (!silent) {
    toast((data && data.message) || 'Failed to update status', 'error');
  }
}

async function deleteContactEnquiry(id) {
  if (!confirm('Delete this contact enquiry? This cannot be undone.')) return;
  const data = await apiFetch('/super-admin/contact-enquiries/' + id, { method: 'DELETE' });
  if (data && data.success) {
    toast('Deleted.', 'success');
    loadContactEnquiries();
  } else {
    toast((data && data.message) || 'Failed to delete', 'error');
  }
}

// ── OTPs ───────────────────────────────────────────────
function onOtpSearch() {
  clearTimeout(otpSearchTimeout);
  otpSearchTimeout = setTimeout(loadOtps, 400);
}

function otpStatus(r) {
  if (r.is_used) return 'USED';
  return new Date(r.expires_at) < new Date() ? 'EXPIRED' : 'VALID';
}

async function loadOtps() {
  const q = document.getElementById('otp-search-input').value.trim();
  const status = document.getElementById('otp-status-filter').value;
  const tbody = document.getElementById('otp-table-body');
  tbody.innerHTML = '<tr class="empty-row"><td colspan="8">Loading...</td></tr>';

  const params = new URLSearchParams();
  if (q) params.set('search', q);
  if (status) params.set('status', status);

  const data = await apiFetch('/super-admin/otps' + (params.toString() ? '?' + params.toString() : ''));

  if (!data) return;
  if (!data.success) {
    tbody.innerHTML = '<tr class="empty-row"><td colspan="8">Error: ' + esc(data.message) + '</td></tr>';
    return;
  }

  const rows = data.data || [];

  document.getElementById('otp-stat-total').textContent = rows.length;
  document.getElementById('otp-stat-valid').textContent = rows.filter(r => otpStatus(r) === 'VALID').length;
  document.getElementById('otp-stat-used').textContent = rows.filter(r => otpStatus(r) === 'USED').length;
  document.getElementById('otp-stat-expired').textContent = rows.filter(r => otpStatus(r) === 'EXPIRED').length;

  if (!rows.length) {
    tbody.innerHTML = '<tr class="empty-row"><td colspan="8">No OTPs found.</td></tr>';
    return;
  }

  const statusBadgeMap = { VALID: 'badge-active', USED: 'badge-read', EXPIRED: 'badge-expired' };

  tbody.innerHTML = rows.map((r, i) => {
    const created = new Date(r.created_at).toLocaleString('en-IN', { dateStyle: 'medium', timeStyle: 'short' });
    const expires = new Date(r.expires_at).toLocaleString('en-IN', { dateStyle: 'medium', timeStyle: 'short' });
    const st = otpStatus(r);
    return '<tr>' +
      '<td style="color:var(--text-muted);font-size:12px">' + (i + 1) + '</td>' +
      '<td>' + esc(r.email) + '</td>' +
      '<td><strong>' + esc(r.code) + '</strong></td>' +
      '<td>' + esc(r.otp_type) + '</td>' +
      '<td><span class="badge ' + statusBadgeMap[st] + '">' + st + '</span></td>' +
      '<td><div class="expiry-date">' + created + '</div></td>' +
      '<td><div class="expiry-date' + (st === 'EXPIRED' ? ' expired' : '') + '">' + expires + '</div></td>' +
      '<td><div class="actions">' +
        '<button class="btn btn-sm btn-danger" data-action="otp-delete" data-id="' + r.id + '">Delete</button>' +
      '</div></td>' +
    '</tr>';
  }).join('');
}

async function deleteOtp(id) {
  if (!confirm('Delete this OTP? This cannot be undone.')) return;
  const data = await apiFetch('/super-admin/otps/' + id, { method: 'DELETE' });
  if (data && data.success) {
    toast('Deleted.', 'success');
    loadOtps();
  } else {
    toast((data && data.message) || 'Failed to delete', 'error');
  }
}

// ── TEMPLATES ─────────────────────────────────────────
let tplCache = {};
let tplOptions = null;
let pendingTemplateId = null;

function onTplSearch() {
  clearTimeout(tplSearchTimeout);
  tplSearchTimeout = setTimeout(loadTemplates, 400);
}

function fileName(title) {
  return String(title || '').replace(/\.html$/i, '');
}

function typeLabel(type) {
  const t = tplOptions && tplOptions.types.find(x => x.type === type);
  return t ? t.label : type;
}

// Types, design files and schools for the filters and the form
async function loadTemplateOptions(force) {
  if (tplOptions && !force) return tplOptions;
  const data = await apiFetch('/super-admin/templates/options');
  if (!data || !data.success) {
    toast((data && data.message) || 'Failed to load template options', 'error');
    return null;
  }
  tplOptions = data;

  const typeFilter = document.getElementById('tpl-type-filter');
  const currentType = typeFilter.value;
  typeFilter.innerHTML = '<option value="">All Types</option>' +
    data.types.map(t => '<option value="' + esc(t.type) + '">' + esc(t.label) + '</option>').join('');
  typeFilter.value = currentType;

  const scopeFilter = document.getElementById('tpl-scope-filter');
  const currentScope = scopeFilter.value;
  scopeFilter.innerHTML = '<option value="">All Schools</option><option value="global">Global only</option>' +
    data.organizations.map(o => '<option value="' + o.id + '">' + esc(o.name) + '</option>').join('');
  scopeFilter.value = currentScope;

  document.getElementById('tpl-type').innerHTML =
    data.types.map(t => '<option value="' + esc(t.type) + '">' + esc(t.label) + ' (' + esc(t.type) + ')</option>').join('');
  document.getElementById('tpl-organization').innerHTML = '<option value="">Global – all schools</option>' +
    data.organizations.map(o => '<option value="' + o.id + '">' + esc(o.name) + '</option>').join('');
  return data;
}

async function loadTemplates() {
  const tbody = document.getElementById('tpl-table-body');
  tbody.innerHTML = '<tr class="empty-row"><td colspan="8">Loading...</td></tr>';
  if (!(await loadTemplateOptions())) {
    tbody.innerHTML = '<tr class="empty-row"><td colspan="8">Could not load templates.</td></tr>';
    return;
  }

  const params = new URLSearchParams();
  const q = document.getElementById('tpl-search-input').value.trim();
  const type = document.getElementById('tpl-type-filter').value;
  const scope = document.getElementById('tpl-scope-filter').value;
  if (q) params.set('search', q);
  if (type) params.set('type', type);
  if (scope) params.set('organization', scope);

  const data = await apiFetch('/super-admin/templates' + (params.toString() ? '?' + params.toString() : ''));
  if (!data) return;
  if (!data.success) {
    tbody.innerHTML = '<tr class="empty-row"><td colspan="8">Error: ' + esc(data.message) + '</td></tr>';
    return;
  }

  const rows = data.data || [];
  tplCache = {};
  rows.forEach(r => { tplCache[r.id] = r; });

  document.getElementById('tpl-stat-total').textContent = rows.length;
  document.getElementById('tpl-stat-global').textContent = rows.filter(r => !r.organization_id).length;
  document.getElementById('tpl-stat-school').textContent = rows.filter(r => r.organization_id).length;
  document.getElementById('tpl-stat-inactive').textContent = rows.filter(r => r.status === 'INACTIVE').length;

  if (!rows.length) {
    tbody.innerHTML = '<tr class="empty-row"><td colspan="8">No templates found.</td></tr>';
    return;
  }

  tbody.innerHTML = rows.map((t, i) => {
    const active = t.status !== 'INACTIVE';
    return '<tr>' +
      '<td style="color:var(--text-muted);font-size:12px">' + (i + 1) + '</td>' +
      '<td>' +
        '<div class="org-name">' + esc(t.display_name || t.title) +
          (t.is_premium ? '<span class="badge badge-premium">Premium</span>' : '') + '</div>' +
        '<div class="org-meta">' + esc(t.category || '—') + (t.description ? ' · ' + esc(t.description) : '') + '</div>' +
      '</td>' +
      '<td>' + esc(typeLabel(t.type)) + '</td>' +
      '<td class="file-cell"><code>' + esc(t.title) + '</code>' +
        (t.file_missing ? '<div class="file-missing">File missing on server</div>' : '') + '</td>' +
      '<td>' + (t.organization_id
        ? '<span class="badge badge-school">' + esc(t.organization_name) + '</span>'
        : '<span class="badge badge-global">Global</span>') + '</td>' +
      '<td><span class="badge ' + (active ? 'badge-active' : 'badge-inactive') + '">' + (active ? 'Active' : 'Inactive') + '</span></td>' +
      '<td class="count-cell"><div class="count-num">' + (t.generated_count || 0) + '</div></td>' +
      '<td><div class="actions">' +
        '<button class="btn btn-sm btn-ghost" data-action="tpl-preview" data-id="' + t.id + '"' + (t.file_missing ? ' disabled' : '') + '>Preview</button>' +
        '<button class="btn btn-sm btn-primary" data-action="tpl-edit" data-id="' + t.id + '">Edit</button>' +
        '<button class="btn btn-sm btn-danger" data-action="tpl-delete" data-id="' + t.id + '">Delete</button>' +
      '</div></td>' +
    '</tr>';
  }).join('');
}

function fillFileSelect(type, selected) {
  const select = document.getElementById('tpl-file');
  const files = (tplOptions && tplOptions.files[type]) || [];
  select.innerHTML = files.length
    ? files.map(f => '<option value="' + esc(f) + '">' + esc(f) + '.html</option>').join('')
    : '<option value="">No design files for this type</option>';
  if (selected && files.includes(selected)) select.value = selected;
}

async function openTemplateModal(t) {
  // Refresh so newly deployed design files and new schools show up
  if (!(await loadTemplateOptions(true))) return;
  pendingTemplateId = t ? t.id : null;
  document.getElementById('tpl-modal-title').textContent = t ? 'Edit Template' : 'Add Template';

  const type = t ? t.type : tplOptions.types[0].type;
  document.getElementById('tpl-type').value = type;
  fillFileSelect(type, t ? fileName(t.title) : '');
  document.getElementById('tpl-display-name').value = t ? (t.display_name || '') : '';
  document.getElementById('tpl-category').value = t ? (t.category || '') : '';
  document.getElementById('tpl-status').value = t && t.status === 'INACTIVE' ? 'INACTIVE' : 'ACTIVE';
  document.getElementById('tpl-organization').value = t && t.organization_id ? String(t.organization_id) : '';
  document.getElementById('tpl-description').value = t ? (t.description || '') : '';
  document.getElementById('tpl-image-url').value = t ? (t.image_url || '') : '';
  document.getElementById('tpl-tags').value = t && Array.isArray(t.tags) ? t.tags.join(', ') : '';
  document.getElementById('tpl-premium').checked = !!(t && t.is_premium);
  document.getElementById('tpl-modal').classList.add('open');
}

async function submitTemplate() {
  const body = {
    display_name: document.getElementById('tpl-display-name').value.trim(),
    type: document.getElementById('tpl-type').value,
    title: document.getElementById('tpl-file').value,
    category: document.getElementById('tpl-category').value.trim(),
    status: document.getElementById('tpl-status').value,
    organization_id: document.getElementById('tpl-organization').value || null,
    description: document.getElementById('tpl-description').value.trim(),
    image_url: document.getElementById('tpl-image-url').value.trim(),
    tags: document.getElementById('tpl-tags').value.split(',').map(x => x.trim()).filter(Boolean),
    is_premium: document.getElementById('tpl-premium').checked
  };

  if (!body.display_name) { toast('Enter a display name.', 'error'); return; }
  if (!body.title) { toast('Choose a design file.', 'error'); return; }
  if (!body.category) { toast('Enter a category.', 'error'); return; }

  const btn = document.getElementById('tpl-submit-btn');
  btn.disabled = true;
  btn.textContent = 'Saving…';
  try {
    const data = await apiFetch(
      pendingTemplateId ? '/super-admin/templates/' + pendingTemplateId : '/super-admin/templates',
      { method: pendingTemplateId ? 'PUT' : 'POST', body: JSON.stringify(body) }
    );
    if (data && data.success) {
      toast(data.message, 'success');
      closeModal('tpl-modal');
      loadTemplates();
    } else {
      toast((data && data.message) || 'Failed to save template', 'error');
    }
  } finally {
    btn.disabled = false;
    btn.textContent = 'Save Template';
  }
}

async function previewTemplate(type, file, title) {
  const data = await apiFetch('/super-admin/templates/preview?type=' + encodeURIComponent(type) + '&file=' + encodeURIComponent(file));
  if (!data || !data.success) {
    toast((data && data.message) || 'Failed to load preview', 'error');
    return;
  }
  document.getElementById('tpl-preview-title').textContent = 'Preview – ' + title;
  document.getElementById('tpl-preview-frame').srcdoc = data.html;
  document.getElementById('tpl-preview-modal').classList.add('open');
}

function openTemplateDelete(t) {
  pendingTemplateId = t.id;
  document.getElementById('tpl-delete-name').textContent = (t.display_name || t.title) +
    (t.organization_id ? ' (' + t.organization_name + ')' : ' (Global)');
  document.getElementById('tpl-delete-usage').textContent = t.generated_count
    ? t.generated_count + ' PDF(s) were generated from it. To only hide it from schools, edit it and set Status to Inactive instead.'
    : '';
  document.getElementById('tpl-delete-modal').classList.add('open');
}

async function submitTemplateDelete() {
  const data = await apiFetch('/super-admin/templates/' + pendingTemplateId, { method: 'DELETE' });
  if (data && data.success) {
    toast(data.message, 'success');
    closeModal('tpl-delete-modal');
    loadTemplates();
  } else {
    toast((data && data.message) || 'Failed to delete template', 'error');
  }
}

// ── DATABASE ──────────────────────────────────────────
let dbTables = [];
let dbResult = null;      // last read result: { sql, columns, rows, editable }
let dbPendingWrite = null; // { sql, missingWhere }
let dbEditRow = null;

function dbStatus(text, kind) {
  const el = document.getElementById('db-status');
  el.textContent = text || '';
  el.className = 'db-status' + (kind ? ' ' + kind : '');
}

// Recent queries, kept in this browser only
function dbHistory() {
  try { return JSON.parse(localStorage.getItem('xp_admin_db_history') || '[]'); } catch { return []; }
}

function rememberDbQuery(sql) {
  const list = [sql].concat(dbHistory().filter(q => q !== sql)).slice(0, 20);
  try { localStorage.setItem('xp_admin_db_history', JSON.stringify(list)); } catch { /* storage off */ }
  renderDbHistory();
}

function renderDbHistory() {
  document.getElementById('db-history').innerHTML = '<option value="">Recent queries</option>' +
    dbHistory().map((q, i) => '<option value="' + i + '">' + esc(q.replace(/\s+/g, ' ').slice(0, 80)) + '</option>').join('');
}

async function loadDbTables() {
  const data = await apiFetch('/super-admin/db/tables');
  if (!data) return;
  if (!data.success) {
    document.getElementById('db-table-list').innerHTML = '<div class="form-hint">' + esc(data.message) + '</div>';
    return;
  }
  dbTables = data.data;
  renderDbTables();
}

function renderDbTables() {
  const q = document.getElementById('db-table-filter').value.trim().toLowerCase();
  const list = dbTables.filter(t => !q || t.name.toLowerCase().includes(q));
  document.getElementById('db-table-list').innerHTML = list.length
    ? list.map(t => '<button class="db-table-item" data-table="' + esc(t.name) + '" title="Show rows">' +
        esc(t.name) + '<span>~' + t.approxRows + '</span></button>').join('')
    : '<div class="form-hint">No tables match.</div>';
}

async function runDbQuery() {
  const sql = document.getElementById('db-editor').value.trim();
  if (!sql) { dbStatus('Enter a query.', 'error'); return; }
  const btn = document.getElementById('db-run-btn');
  btn.disabled = true;
  dbStatus('Running…');
  try {
    const data = await apiFetch('/super-admin/db/query', { method: 'POST', body: JSON.stringify({ sql }) });
    if (!data) return;
    if (!data.success) { dbStatus(data.message, 'error'); return; }
    rememberDbQuery(sql);
    if (data.needsConfirm) { openDbConfirm(sql, data.missingWhere); return; }
    dbResult = { sql, ...data };
    renderDbResult();
  } finally {
    btn.disabled = false;
  }
}

function renderDbResult() {
  const r = dbResult;
  const wrap = document.getElementById('db-results');
  const editableTables = Object.keys(r.editable || {});
  dbStatus(r.rowCount + ' row(s) in ' + r.ms + ' ms' +
    (r.truncated ? ' — only the first ' + r.rowCount + ' are shown; add a WHERE / LIMIT or export to Excel' : '') +
    (r.rowCount && editableTables.length ? ' · editable: ' + editableTables.join(', ') : ''), 'ok');

  if (!r.columns.length) { wrap.style.display = 'none'; return; }
  const canEdit = r.rowCount > 0 && editableTables.length > 0;

  wrap.innerHTML = '<table><thead><tr>' +
    (canEdit ? '<th></th>' : '') +
    r.columns.map(c => '<th>' + esc(c.name) +
      (c.table && (c.table + '.' + c.column) !== c.name ? '<small>' + esc(c.table + '.' + c.column) + '</small>' : '') + '</th>').join('') +
    '</tr></thead><tbody>' +
    (r.rows.length ? r.rows.map((row, i) => '<tr>' +
      (canEdit ? '<td><button class="btn btn-sm btn-ghost" data-row="' + i + '">Edit</button></td>' : '') +
      row.map(v => v === null
        ? '<td class="null">NULL</td>'
        : '<td title="' + esc(String(v)) + '">' + esc(String(v)) + '</td>').join('') +
    '</tr>').join('') : '<tr class="empty-row"><td colspan="' + (r.columns.length + (canEdit ? 1 : 0)) + '">No rows.</td></tr>') +
    '</tbody></table>';
  wrap.style.display = 'block';
}

// ── write confirmation: dry run first, then apply ──
async function openDbConfirm(sql, missingWhere) {
  dbPendingWrite = { sql, missingWhere };
  document.getElementById('db-confirm-sql').textContent = sql;
  document.getElementById('db-confirm-nowhere').checked = false;
  document.getElementById('db-confirm-nowhere-row').style.display = missingWhere ? 'flex' : 'none';
  document.getElementById('db-confirm-btn').disabled = true;
  const preview = document.getElementById('db-confirm-preview');
  preview.textContent = 'Checking how many rows this changes…';
  document.getElementById('db-confirm-modal').classList.add('open');
  dbStatus('');

  const data = await apiFetch('/super-admin/db/query', {
    method: 'POST',
    body: JSON.stringify({ sql, dryRun: true, allowNoWhere: missingWhere })
  });
  if (!data) return;
  if (!data.success) {
    preview.innerHTML = '<span style="color:var(--danger)">' + esc(data.message) + '</span>';
    return;
  }
  preview.innerHTML = data.note
    ? esc(data.note)
    : 'Dry run: this will change <strong>' + data.affectedRows + '</strong> row(s). Nothing has been saved yet.';
  dbPendingWrite.ready = true;
  updateDbConfirmButton();
}

function updateDbConfirmButton() {
  const w = dbPendingWrite;
  document.getElementById('db-confirm-btn').disabled =
    !w || !w.ready || (w.missingWhere && !document.getElementById('db-confirm-nowhere').checked);
}

async function applyDbWrite() {
  const w = dbPendingWrite;
  if (!w) return;
  const btn = document.getElementById('db-confirm-btn');
  btn.disabled = true;
  btn.textContent = 'Running…';
  try {
    const data = await apiFetch('/super-admin/db/query', {
      method: 'POST',
      body: JSON.stringify({ sql: w.sql, confirm: true, allowNoWhere: w.missingWhere })
    });
    if (!data) return;
    if (!data.success) { toast(data.message, 'error'); return; }
    closeModal('db-confirm-modal');
    dbPendingWrite = null;
    dbStatus('Done: ' + data.affectedRows + ' row(s) affected' +
      (data.insertId ? ' · new id ' + data.insertId : '') + ' in ' + data.ms + ' ms.', 'ok');
    toast('Query applied', 'success');
    loadDbTables();
  } finally {
    btn.textContent = 'Run on live database';
    updateDbConfirmButton();
  }
}

// ── edit a row from the result ──
function openRowEditor(index) {
  const r = dbResult;
  const row = r.rows[index];
  dbEditRow = { index, tables: {} };

  let html = '';
  Object.entries(r.editable).forEach(([table, info]) => {
    const pk = {};
    info.primaryKey.forEach((col, k) => { pk[col] = row[info.pkIndexes[k]]; });
    dbEditRow.tables[table] = { primaryKey: pk, fields: [] };

    html += '<div class="row-section-title">' + esc(table) + ' (' +
      Object.entries(pk).map(([k, v]) => esc(k) + ' = ' + esc(String(v))).join(', ') + ')</div>';
    r.columns.forEach((c, i) => {
      if (c.table !== table) return;
      const meta = info.columns[c.column] || {};
      const isKey = info.primaryKey.includes(c.column);
      const locked = isKey || meta.generated;
      const value = row[i];
      const id = 'dbf-' + table + '-' + i;
      if (!locked) dbEditRow.tables[table].fields.push({ column: c.column, index: i, id, original: value, nullable: meta.nullable });
      html += '<div class="row-field"><label for="' + esc(id) + '">' + esc(c.column) +
        '<small>' + esc(meta.columnType || '') + (isKey ? ' · key' : '') + (meta.generated ? ' · generated' : '') + '</small></label><div>' +
        '<textarea id="' + esc(id) + '"' + (locked ? ' readonly' : '') + ' rows="' + (String(value ?? '').length > 80 ? 3 : 1) + '">' +
        esc(value === null ? '' : String(value)) + '</textarea>' +
        (!locked && meta.nullable
          ? '<label class="null-toggle"><input type="checkbox" id="' + esc(id) + '-null"' + (value === null ? ' checked' : '') + ' /> NULL</label>'
          : '') +
        '</div></div>';
    });
  });

  document.getElementById('db-row-fields').innerHTML = html;
  document.getElementById('db-row-modal').classList.add('open');
}

async function saveRowEdit() {
  if (!dbEditRow) return;
  const updates = [];
  Object.entries(dbEditRow.tables).forEach(([table, t]) => {
    const changes = {};
    t.fields.forEach(f => {
      const nullBox = document.getElementById(f.id + '-null');
      const value = nullBox && nullBox.checked ? null : document.getElementById(f.id).value;
      const before = f.original === null ? null : String(f.original);
      if (value !== before) changes[f.column] = value;
    });
    if (Object.keys(changes).length) updates.push({ table, primaryKey: t.primaryKey, changes });
  });
  if (!updates.length) { toast('Nothing changed.', 'info'); return; }

  const btn = document.getElementById('db-row-save-btn');
  btn.disabled = true;
  try {
    for (const u of updates) {
      const data = await apiFetch('/super-admin/db/row', { method: 'POST', body: JSON.stringify(u) });
      if (!data) return;
      if (!data.success) { toast(u.table + ': ' + data.message, 'error'); return; }
    }
    toast('Row updated', 'success');
    closeModal('db-row-modal');
    dbEditRow = null;
    // Show the saved values
    document.getElementById('db-editor').value = dbResult.sql;
    runDbQuery();
  } finally {
    btn.disabled = false;
  }
}

async function exportDbQuery() {
  const sql = document.getElementById('db-editor').value.trim();
  if (!sql) { dbStatus('Enter a query to export.', 'error'); return; }
  const btn = document.getElementById('db-export-btn');
  btn.disabled = true;
  btn.textContent = 'Exporting…';
  try {
    const res = await fetch(API + '/super-admin/db/export', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Authorization': 'Bearer ' + token },
      body: JSON.stringify({ sql })
    });
    if (res.status === 401) { logout(); toast('Session expired. Please login again.', 'error'); return; }
    if (!res.ok) {
      const data = await res.json().catch(() => ({}));
      dbStatus(data.message || 'Export failed', 'error');
      return;
    }
    const blob = await res.blob();
    const name = (/filename="([^"]+)"/.exec(res.headers.get('Content-Disposition') || '') || [])[1] || 'query.xlsx';
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = name;
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(a.href), 1000);
    rememberDbQuery(sql);
    dbStatus('Exported ' + (res.headers.get('X-Row-Count') || '') + ' row(s) to ' + name, 'ok');
  } catch {
    dbStatus('Export failed. Check your connection.', 'error');
  } finally {
    btn.disabled = false;
    btn.textContent = '⬇ Export Excel';
  }
}

// ── LOGS ──────────────────────────────────────────────
let logTimer = null;
let logFiles = [];

function formatBytes(n) {
  if (n < 1024) return n + ' B';
  if (n < 1048576) return (n / 1024).toFixed(1) + ' KB';
  return (n / 1048576).toFixed(1) + ' MB';
}

async function loadLogFiles() {
  const data = await apiFetch('/super-admin/logs/files');
  if (!data) return;
  if (!data.success) { dbStatusFor('log-status', data.message, 'error'); return; }
  logFiles = data.data;
  const select = document.getElementById('log-file');
  const current = select.value || 'combined.log';
  select.innerHTML = logFiles.length
    ? logFiles.map(f => '<option value="' + esc(f.name) + '">' + esc(f.name) + ' (' + formatBytes(f.size) + ')</option>').join('')
    : '<option value="">No log files</option>';
  select.value = logFiles.some(f => f.name === current) ? current : (logFiles[0] ? logFiles[0].name : '');
  loadLogs();
}

function dbStatusFor(id, text, kind) {
  const el = document.getElementById(id);
  el.textContent = text || '';
  el.className = 'db-status' + (kind ? ' ' + kind : '');
}

async function loadLogs() {
  const file = document.getElementById('log-file').value;
  const list = document.getElementById('log-list');
  if (!file) { list.innerHTML = '<div style="padding:48px;text-align:center;color:var(--text-muted)">No log files yet.</div>'; return; }

  const params = new URLSearchParams({ file, limit: document.getElementById('log-limit').value });
  const level = document.getElementById('log-level').value;
  const search = document.getElementById('log-search').value.trim();
  const email = document.getElementById('log-email').value.trim();
  const org = document.getElementById('log-org').value;
  const type = document.getElementById('log-type').value;
  if (level) params.set('level', level);
  if (search) params.set('search', search);
  if (email) params.set('email', email);
  if (org) params.set('org', org);
  if (type) params.set('type', type);

  const data = await apiFetch('/super-admin/logs?' + params.toString());
  if (!data) return;
  if (!data.success) { dbStatusFor('log-status', data.message, 'error'); return; }

  const entries = data.entries;
  document.getElementById('log-stat-total').textContent = entries.length;
  document.getElementById('log-stat-error').textContent = entries.filter(e => e.level === 'error').length;
  document.getElementById('log-stat-warn').textContent = entries.filter(e => e.level === 'warn').length;
  document.getElementById('log-stat-size').textContent = formatBytes(data.size);
  dbStatusFor('log-status', 'Newest first · updated ' + new Date().toLocaleTimeString('en-IN') +
    (!data.reachedStart && entries.length < Number(document.getElementById('log-limit').value)
      ? ' · searched the last ' + formatBytes(data.scannedBytes) + ' of the file' : ''));

  // Keep expanded entries open across auto refresh
  const open = new Set([...list.querySelectorAll('.log-entry.open')].map(el => el.dataset.key));
  list.innerHTML = entries.length
    ? entries.map(e => {
        const key = (e.time || '') + '|' + e.message.slice(0, 80);
        const meta = e.meta ? JSON.stringify(e.meta, null, 2).replace(/\\n/g, '\n') : '';
        return '<div class="log-entry ' + esc(e.level) + (meta ? ' has-meta' : '') + (open.has(key) ? ' open' : '') + '" data-key="' + esc(key) + '">' +
          '<span class="log-time">' + esc(e.time || '—') + '</span>' +
          '<span class="log-level ' + esc(e.level) + '">' + esc(e.level) + '</span>' +
          '<span class="log-message">' + logTags(e.meta) + esc(logText(e)) + logErrorLine(e) +
            (meta ? '<span class="log-more">details ▾</span>' : '') + '</span>' +
          (meta ? '<div class="log-meta">' + esc(meta) + '</div>' : '') +
        '</div>';
      }).join('')
    : '<div style="padding:48px;text-align:center;color:var(--text-muted)">No matching log entries.</div>';
}

function fillLogOrgOptions(orgs) {
  const select = document.getElementById('log-org');
  const current = select.value;
  select.innerHTML = '<option value="">All schools</option>' +
    orgs.slice().sort((a, b) => String(a.name).localeCompare(String(b.name)))
      .map(o => '<option value="' + o.id + '">' + esc(o.name) + ' (#' + o.id + ')</option>').join('');
  select.value = current;
}

function setLogOrgFilter(id) {
  const select = document.getElementById('log-org');
  if (![...select.options].some(o => o.value === String(id))) {
    select.insertAdjacentHTML('beforeend', '<option value="' + esc(id) + '">School #' + esc(id) + '</option>');
  }
  select.value = String(id);
}

// Who / which school / which status, shown in front of the message
function logTags(m) {
  if (!m) return '';
  const tags = [];
  if (m.type === 'request' && m.status) {
    const cls = m.status >= 500 ? 'status-error' : m.status >= 400 ? 'status-warn' : 'status-ok';
    tags.push('<span class="log-tag ' + cls + '">' + esc(m.method) + ' ' + m.status + '</span>');
  }
  if (m.reqT) {
    tags.push('<span class="log-tag reqt" title="Request Type: ' + esc(m.reqT) + '">📱 ' + esc(m.reqT) + '</span>');
  }
  if (m.email) {
    tags.push('<span class="log-tag who" data-filter-email="' + esc(m.email) + '" title="Show only this user">👤 ' + esc(m.email) +
      (m.role ? ' · ' + esc(m.role) : '') + '</span>');
  }
  if (m.organization_id !== null && m.organization_id !== undefined) {
    const org = orgById[m.organization_id];
    tags.push('<span class="log-tag school" data-filter-org="' + esc(m.organization_id) + '" title="Show only this school">🏫 ' +
      esc(org ? org.name : 'School') + ' #' + esc(m.organization_id) + '</span>');
  }
  return tags.length ? '<span class="log-tags">' + tags.join('') + '</span>' : '';
}

// Request entries: the tags already carry method/status/user, so show the path and timing
function logText(e) {
  const m = e.meta;
  if (m && m.type === 'request') return m.url + '  ' + m.duration_ms + 'ms';
  return e.message;
}

// Failed requests: the message the user's app got back
function logErrorLine(e) {
  const m = e.meta;
  return m && m.type === 'request' && m.error ? '<span class="log-error-text">' + esc(m.error) + '</span>' : '';
}

function setLogAutoRefresh() {
  clearInterval(logTimer);
  logTimer = null;
  const tabOpen = document.getElementById('tab-logs').classList.contains('active');
  if (tabOpen && document.getElementById('log-live').checked) {
    logTimer = setInterval(() => { if (!document.hidden) loadLogs(); }, 10000);
  }
}

async function downloadLog() {
  const file = document.getElementById('log-file').value;
  if (!file) return;
  const btn = document.getElementById('log-download-btn');
  btn.disabled = true;
  try {
    const res = await fetch(API + '/super-admin/logs/download?file=' + encodeURIComponent(file), {
      headers: { 'Authorization': 'Bearer ' + token }
    });
    if (res.status === 401) { logout(); toast('Session expired. Please login again.', 'error'); return; }
    if (!res.ok) { toast('Download failed', 'error'); return; }
    const blob = await res.blob();
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = file;
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(a.href), 1000);
  } catch {
    toast('Download failed. Check your connection.', 'error');
  } finally {
    btn.disabled = false;
  }
}

// ── MESSAGES & TEMPLATES ──────────────────────────────
const PLACEHOLDER_KEYS = ['name', 'email', 'phone', 'subject', 'message', 'date', 'demo_link'];
let msgChannel = 'EMAIL';
let msgComposeReady = false;
let msgEmailFrom;            // "Ellifo Sales <sales@...>", null when not configured

function updateMsgFromHint() {
  const el = document.getElementById('msg-from-hint');
  if (msgChannel !== 'EMAIL' || msgEmailFrom === undefined) { el.textContent = ''; return; }
  el.style.color = msgEmailFrom ? '' : 'var(--danger)';
  el.textContent = msgEmailFrom
    ? 'Sent from ' + msgEmailFrom + ' — replies go to this inbox.'
    : 'Sales email is not set up: add SALES_EMAIL_USER and SALES_EMAIL_PASS to the server .env and restart the backend.';
}
let msgEnquiry = null;       // enquiry being replied to
let msgSchool = null;        // school (organization row) being messaged
let msgTemplates = {};       // channel -> templates
let editingMsgTemplate = null;

function renderChips(id) {
  document.getElementById(id).innerHTML = PLACEHOLDER_KEYS
    .map(k => '<button type="button" class="chip" data-ph="{{' + k + '}}">{{' + k + '}}</button>').join('');
}

function insertAtCursor(el, text) {
  const start = el.selectionStart ?? el.value.length;
  const end = el.selectionEnd ?? el.value.length;
  el.value = el.value.slice(0, start) + text + el.value.slice(end);
  el.focus();
  el.selectionStart = el.selectionEnd = start + text.length;
}

async function loadMsgTemplates(channel, render) {
  const channels = channel ? [channel] : ['EMAIL', 'WHATSAPP'];
  for (const c of channels) {
    const data = await apiFetch('/super-admin/message-templates?channel=' + c);
    if (!data) return;
    if (!data.success) { toast(data.message, 'error'); continue; }
    msgTemplates[c] = data.data;
    msgEmailFrom = data.emailFrom;
    updateMsgFromHint();
    if (render) renderMsgTemplates(c);
    // Keep the Send Message dropdown in step after a template is added, edited or deleted
    if (c === msgChannel) fillMsgTemplateSelect();
  }
}

function renderMsgTemplates(channel) {
  const tbody = document.getElementById('mt-' + channel + '-body');
  const rows = msgTemplates[channel] || [];
  const cols = channel === 'EMAIL' ? 6 : 5;
  if (!rows.length) {
    tbody.innerHTML = '<tr class="empty-row"><td colspan="' + cols + '">No templates yet. Add one to reuse it when replying.</td></tr>';
    return;
  }
  tbody.innerHTML = rows.map((t, i) => '<tr>' +
    '<td style="color:var(--text-muted);font-size:12px">' + (i + 1) + '</td>' +
    '<td><div class="org-name">' + esc(t.name) + '</div><div class="org-meta">by ' + esc(t.created_by || '—') + '</div></td>' +
    (channel === 'EMAIL' ? '<td>' + esc(t.subject) + '</td>' : '') +
    '<td><div class="body-preview" title="' + esc(t.body) + '">' + esc(t.body) + '</div></td>' +
    '<td><span class="badge ' + (t.is_active ? 'badge-active' : 'badge-inactive') + '">' + (t.is_active ? 'Active' : 'Inactive') + '</span></td>' +
    '<td><div class="actions">' +
      '<button class="btn btn-sm ' + (channel === 'EMAIL' ? 'btn-primary' : 'btn-whatsapp') + '" data-mt-action="use" data-id="' + t.id + '">Use</button>' +
      '<button class="btn btn-sm btn-ghost" data-mt-action="edit" data-id="' + t.id + '">Edit</button>' +
      '<button class="btn btn-sm btn-danger" data-mt-action="delete" data-id="' + t.id + '">Delete</button>' +
    '</div></td>' +
  '</tr>').join('');
}

function openMsgTemplateModal(channel, t) {
  editingMsgTemplate = { channel, id: t ? t.id : null };
  const email = channel === 'EMAIL';
  document.getElementById('mt-modal-title').textContent = (t ? 'Edit ' : 'Add ') + (email ? 'Email' : 'WhatsApp') + ' Template';
  document.getElementById('mt-subject-group').style.display = email ? 'block' : 'none';
  document.getElementById('mt-name').value = t ? t.name : '';
  document.getElementById('mt-subject').value = t ? (t.subject || '') : '';
  document.getElementById('mt-body').value = t ? t.body : '';
  document.getElementById('mt-active').checked = t ? !!t.is_active : true;
  document.getElementById('mt-body-hint').textContent = email
    ? 'Plain text (new lines are kept) or HTML. Placeholders are filled from the enquiry when sending.'
    : 'Plain text. WhatsApp formatting works: *bold*, _italic_, ~strike~.';
  renderChips('mt-chips');
  document.getElementById('mt-modal').classList.add('open');
}

async function saveMsgTemplate() {
  const e = editingMsgTemplate;
  if (!e) return;
  const body = {
    channel: e.channel,
    name: document.getElementById('mt-name').value.trim(),
    subject: document.getElementById('mt-subject').value.trim(),
    body: document.getElementById('mt-body').value,
    is_active: document.getElementById('mt-active').checked
  };
  const data = await apiFetch(e.id ? '/super-admin/message-templates/' + e.id : '/super-admin/message-templates', {
    method: e.id ? 'PUT' : 'POST',
    body: JSON.stringify(body)
  });
  if (!data) return;
  if (!data.success) { toast(data.message, 'error'); return; }
  toast(data.message, 'success');
  closeModal('mt-modal');
  loadMsgTemplates(e.channel, true);
}

async function deleteMsgTemplate(t) {
  if (!confirm('Delete template "' + t.name + '"?')) return;
  const data = await apiFetch('/super-admin/message-templates/' + t.id, { method: 'DELETE' });
  if (data && data.success) {
    toast('Template deleted', 'success');
    loadMsgTemplates(t.channel, true);
  } else {
    toast((data && data.message) || 'Failed to delete', 'error');
  }
}

// ── compose ──
function fillMsgTemplateSelect(selectId) {
  const list = (msgTemplates[msgChannel] || []).filter(t => t.is_active);
  const select = document.getElementById('msg-template');
  const current = select.value;
  select.innerHTML = '<option value="">— No template (write your own) —</option>' +
    list.map(t => '<option value="' + t.id + '">' + esc(t.name) + '</option>').join('');
  if (selectId) { select.value = String(selectId); applyMsgTemplate(); }
  // Rebuilt without a new choice: keep the one already picked (empty if it was deleted)
  else if (list.some(t => String(t.id) === current)) select.value = current;
}

function applyMsgTemplate() {
  const id = document.getElementById('msg-template').value;
  const t = (msgTemplates[msgChannel] || []).find(x => String(x.id) === id);
  if (!t) return;
  const bodyEl = document.getElementById('msg-body');
  if (bodyEl.value.trim() && !confirm('Replace the current message with this template?')) return;
  bodyEl.value = t.body;
  if (msgChannel === 'EMAIL') document.getElementById('msg-subject').value = t.subject || '';
}

async function setMsgChannel(channel, templateId) {
  msgChannel = channel;
  const email = channel === 'EMAIL';
  document.querySelectorAll('#msg-channel [data-channel]').forEach(b => b.classList.toggle('active', b.dataset.channel === channel));
  document.getElementById('msg-subject-group').style.display = email ? 'block' : 'none';
  document.getElementById('msg-to-label').textContent = email ? 'To (email addresses)' : 'To (WhatsApp numbers)';
  document.getElementById('msg-to').placeholder = email ? 'name@example.com, other@example.com' : '9876543210, +44 7700 900123';
  document.getElementById('msg-to-hint').textContent = email
    ? 'Separate several with commas. Up to 50.'
    : '10-digit numbers are treated as Indian (+91). WhatsApp opens with the message ready; you press send.';
  const btn = document.getElementById('msg-send-btn');
  btn.textContent = email ? 'Send Email' : 'Open in WhatsApp';
  btn.className = 'btn ' + (email ? 'btn-primary' : 'btn-whatsapp');
  document.getElementById('msg-wa-links').style.display = 'none';
  updateMsgFromHint();
  if (msgEnquiry) document.getElementById('msg-to').value = email ? msgEnquiry.email : (msgEnquiry.phone || '');
  if (msgSchool) document.getElementById('msg-to').value = schoolContact(msgSchool, channel);
  renderChips('msg-chips');
  if (!msgTemplates[channel]) await loadMsgTemplates(channel);
  fillMsgTemplateSelect(templateId);
}

function resetCompose(channel) {
  clearMsgEnquiry();
  document.getElementById('msg-to').value = '';
  document.getElementById('msg-subject').value = '';
  document.getElementById('msg-body').value = '';
  setMsgChannel(channel || 'EMAIL');
}

function clearMsgEnquiry() {
  msgEnquiry = null;
  msgSchool = null;
  document.getElementById('msg-enquiry-banner').style.display = 'none';
}

function showMsgBanner(prefix, name, kind) {
  document.getElementById('msg-banner-prefix').textContent = prefix;
  document.getElementById('msg-enquiry-name').textContent = name;
  document.getElementById('msg-banner-kind').textContent = kind;
  document.getElementById('msg-enquiry-banner').style.display = 'flex';
}

// The school's own email / mobile, else its registering admin's
function schoolContact(org, channel) {
  return channel === 'EMAIL'
    ? (org.email || org.owner_email || '')
    : (org.phone || org.owner_phone || '');
}

// From the Organizations table: Send Message tab, prefilled for this school
async function messageSchool(id, channel) {
  const org = orgById[id];
  if (!org) return;
  msgComposeReady = true;
  switchTab('messages');
  clearMsgEnquiry();
  msgSchool = org;
  const contact = schoolContact(org, channel);
  showMsgBanner('Messaging school', org.name + ' (' + (contact || (channel === 'EMAIL' ? 'no email' : 'no mobile')) + ')', 'school');
  document.getElementById('msg-body').value = '';
  document.getElementById('msg-subject').value = '';
  await setMsgChannel(channel);
  document.getElementById('msg-to').value = contact;
  if (!contact) toast(channel === 'EMAIL' ? 'This school has no email saved.' : 'This school has no mobile number saved.', 'error');
}

// From the Contact Enquiries table
async function replyToEnquiry(id, channel) {
  const r = ceCache[id];
  if (!r) return;
  msgComposeReady = true;
  switchTab('messages');
  msgSchool = null;
  msgEnquiry = r;
  showMsgBanner('Replying to enquiry from', r.name + ' (' + (channel === 'EMAIL' ? r.email : (r.phone || 'no phone')) + ')', 'enquiry');
  document.getElementById('msg-body').value = '';
  document.getElementById('msg-subject').value = channel === 'EMAIL' && r.subject ? 'Re: ' + r.subject : '';
  await setMsgChannel(channel);
  document.getElementById('msg-to').value = channel === 'EMAIL' ? r.email : (r.phone || '');
}

async function sendMessage() {
  const email = msgChannel === 'EMAIL';
  const payload = {
    to: document.getElementById('msg-to').value,
    body: document.getElementById('msg-body').value,
    enquiryId: msgEnquiry ? msgEnquiry.id : null,
    organizationId: msgSchool ? msgSchool.id : null,
    templateId: document.getElementById('msg-template').value || null
  };
  if (email) payload.subject = document.getElementById('msg-subject').value;
  if (!payload.to.trim()) { toast(email ? 'Add an email address.' : 'Add a phone number.', 'error'); return; }
  if (!payload.body.trim()) { toast('Write a message.', 'error'); return; }
  if (email && !payload.subject.trim()) { toast('Add a subject.', 'error'); return; }

  // Opened now, while the click still counts as a user action, so it isn't blocked as a popup
  const waWindow = email ? null : window.open('', '_blank');
  const btn = document.getElementById('msg-send-btn');
  btn.disabled = true;
  try {
    const data = await apiFetch('/super-admin/messages/' + (email ? 'email' : 'whatsapp'), {
      method: 'POST',
      body: JSON.stringify(payload)
    });
    if (!data) { if (waWindow) waWindow.close(); return; }
    if (!data.success) { if (waWindow) waWindow.close(); toast(data.message, 'error'); return; }

    if (email) {
      toast(data.message, 'success');
      if (msgEnquiry) { loadContactEnquiries(); }
      return;
    }
    if (waWindow) waWindow.location.href = data.links[0].url;
    showWhatsappLinks(data);
  } finally {
    btn.disabled = false;
  }
}

function showWhatsappLinks(data) {
  const box = document.getElementById('msg-wa-links');
  box.innerHTML = '<div class="form-hint" style="margin-bottom:8px">WhatsApp opened for the first number. Press send there, then open the next chat:</div>' +
    data.links.map((l, i) => '<div class="wa-link-row"><span>' + esc(l.phone) + (i === 0 ? ' · opened' : '') + '</span>' +
      '<a class="btn btn-sm btn-whatsapp" href="' + esc(l.url) + '" target="_blank" rel="noopener">Open chat</a></div>').join('') +
    (data.invalid.length ? '<div class="form-hint" style="color:var(--danger)">Skipped invalid: ' + esc(data.invalid.join(', ')) + '</div>' : '');
  box.style.display = 'block';
  if (msgEnquiry) loadContactEnquiries();
}

// ── MESSAGE HISTORY (emails / WhatsApp sent from this panel) ──
let mhCache = {};
const MH_STATUS = {
  SENT: ['badge-sent', 'Sent'],
  OPENED: ['badge-opened', 'WhatsApp opened'],
  FAILED: ['badge-failed', 'Failed'],
  INVALID: ['badge-invalid', 'Invalid']
};
const isHtmlBody = body => /<\/?[a-z][\s\S]*>/i.test(body || '');

function fmtDateTime(value) {
  return value ? new Date(value).toLocaleString('en-IN', { dateStyle: 'medium', timeStyle: 'short' }) : '—';
}

function channelTag(channel) {
  return channel === 'EMAIL'
    ? '<span class="channel-tag" style="color:var(--primary)">✉ Email</span>'
    : '<span class="channel-tag" style="color:#25d366">💬 WhatsApp</span>';
}

function statusBadge(status) {
  const [cls, label] = MH_STATUS[status] || ['badge-read', status];
  return '<span class="badge ' + cls + '">' + esc(label) + '</span>';
}

// Plain-text preview of a stored message (HTML emails are stripped)
function bodyPreview(m) {
  const text = isHtmlBody(m.body) ? m.body.replace(/<[^>]*>/g, ' ') : m.body;
  return String(text || '').replace(/\s+/g, ' ').trim();
}

// Under the status select in the enquiries table
function followupMeta(f) {
  if (!f) return '<div class="followup-meta">No follow-up yet</div>';
  const parts = [];
  if (f.email) parts.push(f.email + ' email' + (f.email > 1 ? 's' : ''));
  if (f.whatsapp) parts.push(f.whatsapp + ' WhatsApp');
  return '<div class="followup-meta" title="Last follow-up ' + esc(fmtDateTime(f.last_at)) + '">' +
    esc(parts.join(' · ')) + ' · last ' + esc(new Date(f.last_at).toLocaleDateString('en-IN', { day: 'numeric', month: 'short' })) + '</div>';
}

async function loadMessageHistory() {
  const tbody = document.getElementById('mh-table-body');
  tbody.innerHTML = '<tr class="empty-row"><td colspan="8">Loading...</td></tr>';
  const params = new URLSearchParams({ limit: '200' });
  const q = document.getElementById('mh-search-input').value.trim();
  const channel = document.getElementById('mh-channel-filter').value;
  const status = document.getElementById('mh-status-filter').value;
  if (q) params.set('search', q);
  if (channel) params.set('channel', channel);
  if (status) params.set('status', status);

  const data = await apiFetch('/super-admin/messages?' + params.toString());
  if (!data) return;
  if (!data.success) {
    tbody.innerHTML = '<tr class="empty-row"><td colspan="8">Error: ' + esc(data.message) + '</td></tr>';
    return;
  }
  const rows = data.data || [];
  rows.forEach(m => { mhCache[m.id] = m; });

  document.getElementById('mh-stat-total').textContent = data.count;
  document.getElementById('mh-stat-email').textContent = rows.filter(m => m.channel === 'EMAIL' && m.status === 'SENT').length;
  document.getElementById('mh-stat-wa').textContent = rows.filter(m => m.status === 'OPENED').length;
  document.getElementById('mh-stat-failed').textContent = rows.filter(m => m.status === 'FAILED' || m.status === 'INVALID').length;

  if (!rows.length) {
    tbody.innerHTML = '<tr class="empty-row"><td colspan="8">No messages sent yet.</td></tr>';
    return;
  }
  tbody.innerHTML = rows.map((m, i) => '<tr>' +
    '<td style="color:var(--text-muted);font-size:12px">' + (i + 1) + '</td>' +
    '<td><div class="expiry-date">' + esc(fmtDateTime(m.created_at)) + '</div></td>' +
    '<td>' + channelTag(m.channel) + '</td>' +
    '<td>' +
      '<div class="org-name">' + esc(m.enquiry ? m.enquiry.name : m.recipient) + '</div>' +
      (m.enquiry ? '<div class="org-meta">' + esc(m.recipient) + '</div>' : '') +
    '</td>' +
    '<td>' +
      (m.subject ? '<div class="org-name" style="font-size:13px">' + esc(m.subject) + '</div>' : '') +
      '<div class="body-preview" title="' + esc(bodyPreview(m)) + '">' + esc(bodyPreview(m)) + '</div>' +
      (m.template_name ? '<div class="org-meta">Template: ' + esc(m.template_name) + '</div>' : '') +
    '</td>' +
    '<td>' + statusBadge(m.status) + (m.error ? '<div class="org-meta" style="color:var(--danger)">' + esc(m.error) + '</div>' : '') + '</td>' +
    '<td><div class="org-meta">' + esc(m.sent_by || '—') + '</div></td>' +
    '<td><div class="actions">' +
      '<button class="btn btn-sm btn-ghost" data-action="mh-view" data-id="' + m.id + '">View</button>' +
      (m.enquiry ? '<button class="btn btn-sm btn-ghost" data-action="mh-enquiry" data-id="' + m.enquiry.id + '">Enquiry</button>' : '') +
    '</div></td>' +
  '</tr>').join('');
}

// Follow-up timeline inside the enquiry details modal
async function loadEnquiryFollowups(id) {
  const box = document.getElementById('ce-followups');
  box.innerHTML = '<p class="timeline-title">Follow-up history</p><p class="form-hint">Loading...</p>';
  const data = await apiFetch('/super-admin/contact-enquiries/' + id + '/messages');
  if (!data) return;
  if (!data.success) {
    box.innerHTML = '<p class="timeline-title">Follow-up history</p><p class="form-hint" style="color:var(--danger)">' + esc(data.message) + '</p>';
    return;
  }
  const rows = data.data || [];
  rows.forEach(m => { mhCache[m.id] = m; });
  box.innerHTML = '<p class="timeline-title">Follow-up history (' + rows.length + ')</p>' +
    (rows.length ? rows.map(m =>
      '<div class="timeline-item" data-msg-id="' + m.id + '">' +
        '<div class="timeline-head">' +
          '<span>' + channelTag(m.channel) + ' <span style="color:var(--text-muted)">to ' + esc(m.recipient) + '</span></span>' +
          statusBadge(m.status) +
        '</div>' +
        '<div class="timeline-body">' + (m.subject ? '<strong>' + esc(m.subject) + '</strong> — ' : '') + esc(bodyPreview(m)) + '</div>' +
        '<div class="org-meta">' + esc(fmtDateTime(m.created_at)) + (m.sent_by ? ' · by ' + esc(m.sent_by) : '') +
          (m.template_name ? ' · template ' + esc(m.template_name) : '') + '</div>' +
      '</div>').join('')
    : '<p class="form-hint">No emails or WhatsApp messages sent to this contact yet.</p>');
}

function openSentMessage(id) {
  const m = mhCache[id];
  if (!m) return;
  document.getElementById('mh-modal-title').textContent = (m.channel === 'EMAIL' ? 'Email' : 'WhatsApp message') + ' to ' + (m.enquiry ? m.enquiry.name : m.recipient);
  document.getElementById('mh-modal-meta').innerHTML =
    '<div><strong style="color:var(--text)">To:</strong> ' + esc(m.recipient) + '</div>' +
    (m.subject ? '<div><strong style="color:var(--text)">Subject:</strong> ' + esc(m.subject) + '</div>' : '') +
    '<div><strong style="color:var(--text)">Sent:</strong> ' + esc(fmtDateTime(m.created_at)) + (m.sent_by ? ' by ' + esc(m.sent_by) : '') + '</div>' +
    '<div><strong style="color:var(--text)">Status:</strong> ' + statusBadge(m.status) + (m.error ? ' <span style="color:var(--danger)">' + esc(m.error) + '</span>' : '') + '</div>' +
    (m.template_name ? '<div><strong style="color:var(--text)">Template:</strong> ' + esc(m.template_name) + '</div>' : '');
  const body = document.getElementById('mh-modal-body');
  if (isHtmlBody(m.body)) {
    // Sandboxed: no scripts, no access to the panel
    body.innerHTML = '<iframe class="msg-detail-frame" sandbox=""></iframe>';
    body.firstChild.srcdoc = m.body;
  } else {
    body.innerHTML = '<div class="msg-detail-body">' + esc(m.body) + '</div>';
  }
  document.getElementById('mh-modal').classList.add('open');
}

async function openEnquiryFromHistory(id) {
  if (!ceCache[id]) {
    const data = await apiFetch('/super-admin/contact-enquiries/' + id);
    if (!data || !data.success) { toast((data && data.message) || 'Enquiry not found', 'error'); return; }
    ceCache[id] = data.data;
  }
  viewContactEnquiry(id);
}
