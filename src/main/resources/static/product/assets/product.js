(() => {
  const requestJson = async (url, body) => {
    const response = await fetch(url, {method: 'POST', headers: {'Accept': 'application/json', 'Content-Type': 'application/json'}, body: JSON.stringify(body)});
    const data = await response.json().catch(() => ({}));
    if (!response.ok || data.success === false) throw new Error(data.message || `Request failed (${response.status}).`);
    return data;
  };
  const showAlert = (form, message) => {
    const box = form?.closest('.auth-card, .register-card')?.querySelector('[data-form-alert]');
    if (box) { box.textContent = message; box.hidden = false; }
  };
  const establishSession = async (form, result, rememberMe = false) => {
    if (!result.token) throw new Error('The authentication response did not contain a session token.');
    const csrf = form.querySelector('input[name="_csrf"]');
    if (!csrf) throw new Error('The secure web session could not be started. Reload this page and try again.');
    const sessionResponse = await fetch(form.dataset.sessionUrl, {
      method: 'POST', body: JSON.stringify({token: result.token, remember_me: rememberMe}),
      headers: {'Accept': 'application/json', 'Content-Type': 'application/json', [form.dataset.csrfHeader]: csrf.value}
    });
    const session = await sessionResponse.json().catch(() => ({}));
    if (!sessionResponse.ok || !session.success) throw new Error(session.message || 'Sign-in succeeded, but the web session could not be started. Please try again.');
    window.location.assign(session.redirect || '/dashboard');
  };
  document.querySelectorAll('[data-password-toggle]').forEach((button) => {
    button.addEventListener('click', () => {
      const input = button.parentElement.querySelector('input');
      const visible = input.type === 'password';
      input.type = visible ? 'text' : 'password';
      button.dataset.visible = visible ? 'true' : 'false';
      const label = button.querySelector('[data-password-toggle-label]');
      if (label) label.textContent = visible ? 'Hide' : 'Show';
      else if (!button.querySelector('.iconsax')) button.textContent = visible ? 'Hide' : 'Show';
      button.setAttribute('aria-label', `${visible ? 'Hide' : 'Show'} password`);
    });
  });
  const strengthInput = document.querySelector('input[name="password"]');
  const strengthLabel = document.querySelector('[data-password-strength]');
  strengthInput?.addEventListener('input', () => {
    const n = strengthInput.value.length;
    if (strengthLabel) strengthLabel.textContent = n === 0 ? 'Use at least 8 characters.' : n < 8 ? 'Add more characters (8 minimum).' : n < 12 ? 'Good length. Add a number or symbol for extra strength.' : 'Strong password length.';
  });
  document.querySelectorAll('[data-async-form]').forEach((form) => {
    form.addEventListener('submit', async (event) => {
      if (!window.fetch) return;
      event.preventDefault();
      const submit = form.querySelector('button[type="submit"]');
      const original = submit?.innerHTML;
      const values = new FormData(form);
      if (form.dataset.authMode === 'login') {
        const savedEmail = localStorage.getItem('ellifo.saved-login-email');
        if (savedEmail && !form.elements.email.value) form.elements.email.value = savedEmail;
      }
      const alert = form.closest('.auth-card, .register-card')?.querySelector('[data-form-alert]');
      if (alert) { alert.hidden = true; alert.textContent = ''; }
      if (submit) { submit.disabled = true; submit.textContent = 'Working…'; }
      try {
        const mode = form.dataset.authMode;
        let payload;
        if (mode === 'login') {
          payload = {email: values.get('email'), password: values.get('password'), organization_id: values.get('organizationId') ? Number(values.get('organizationId')) : null};
        } else {
          if (form.dataset.emailVerified !== 'true') throw new Error('Verify your registration email before creating the workspace.');
          payload = {
            user: {first_name: values.get('firstName'), last_name: values.get('lastName'), email: values.get('email'), password: values.get('password'), phone: values.get('phone') ? `${values.get('phoneCountryCode')} ${String(values.get('phone')).trim()}` : null, user_type: 'SCHOOL'},
            organization: {name: values.get('organizationName'), slug: values.get('organizationSlug'), website: values.get('website') || null, city: values.get('city') || null, state: values.get('state') || null, country: values.get('country') || null, postal_code: values.get('postalCode') || null, udise_code: values.get('udiseCode') || null, organization_type: values.get('organizationType'), extra_data: {enrollment_tier: values.get('enrollmentTier')}}
          };
        }
        const result = await requestJson(form.dataset.apiUrl, payload);
        if (result.requiresOrganizationSelection) throw new Error('This email belongs to more than one organization. Enter the Organization ID and try again.');
        const remember = values.get('rememberMe') === 'on';
        if (remember) localStorage.setItem('ellifo.saved-login-email', String(values.get('email') || ''));
        else localStorage.removeItem('ellifo.saved-login-email');
        await establishSession(form, result, remember);
      } catch (error) { showAlert(form, error.message || 'The server could not be reached. Please try again.'); }
      finally { if (submit) { submit.disabled = false; submit.innerHTML = original; } }
    });
  });
  const slug = document.querySelector('input[name="organizationSlug"]');
  const name = document.querySelector('input[name="organizationName"]');
  const suffix = document.querySelector('.slug-input > span')?.textContent || '.localhost';
  const preview = document.querySelector('[data-tenant-preview]');
  const updatePreview = () => { if (preview) preview.textContent = `${slug?.value || 'your-school'}${suffix}`; };
  name?.addEventListener('input', () => {
    if (slug?.dataset.edited === 'true') return;
    slug.value = name.value.toLowerCase().trim().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '').slice(0, 63);
    updatePreview();
  });
  slug?.addEventListener('input', () => { slug.dataset.edited = 'true'; updatePreview(); });
  const registerForm = document.querySelector('form[data-auth-mode="register"]');
  const regStatus = document.querySelector('[data-register-otp-status]');
  document.querySelector('[data-register-send-otp]')?.addEventListener('click', async (event) => {
    const email = registerForm?.elements.email.value.trim();
    if (!email) { showAlert(registerForm, 'Enter your registration email first.'); return; }
    const button = event.currentTarget; button.disabled = true;
    try { const result = await requestJson(registerForm.dataset.otpUrl, {email, type: 'ACCOUNT_VERIFICATION'}); registerForm.dataset.emailVerified = 'false'; if (regStatus) regStatus.textContent = result.message || 'Code sent. Check your email.'; }
    catch (error) { showAlert(registerForm, error.message); }
    finally { button.disabled = false; }
  });
  document.querySelector('[data-register-verify-otp]')?.addEventListener('click', async (event) => {
    const email = registerForm?.elements.email.value.trim(); const otp = registerForm?.elements.registrationOtp.value.trim();
    if (!email || !otp) { showAlert(registerForm, 'Enter your email and verification code.'); return; }
    const button = event.currentTarget; button.disabled = true;
    try { await requestJson(registerForm.dataset.verifyOtpUrl, {email, type: 'ACCOUNT_VERIFICATION', otp}); registerForm.dataset.emailVerified = 'true'; if (regStatus) regStatus.textContent = 'Email verified.'; }
    catch (error) { showAlert(registerForm, error.message); }
    finally { button.disabled = false; }
  });
  const forgotPanel = document.querySelector('[data-forgot-panel]');
  let forgotStep = 'email';
  document.querySelector('[data-forgot-open]')?.addEventListener('click', () => {
    const emailInput = document.querySelector('[data-reset-email]');
    emailInput.value = document.querySelector('form[data-auth-mode="login"] input[name="email"]')?.value || '';
    forgotStep = 'email'; forgotPanel.hidden = false; document.querySelector('.auth-card form[data-auth-mode="login"]').hidden = true;
  });
  document.querySelector('[data-forgot-close]')?.addEventListener('click', () => { forgotPanel.hidden = true; document.querySelector('.auth-card form[data-auth-mode="login"]').hidden = false; });
  document.querySelector('[data-forgot-action]')?.addEventListener('click', async (event) => {
    const form = document.querySelector('form[data-auth-mode="login"]'); const button = event.currentTarget;
    const email = document.querySelector('[data-reset-email]').value.trim();
    if (!email) { showAlert(form, 'Enter your account email.'); return; }
    button.disabled = true;
    try {
      if (forgotStep === 'email') {
        await requestJson(form.dataset.apiUrl.replace('/auth/login', '/auth/send-otp'), {email, type: 'PASSWORD_RESET'});
        forgotStep = 'reset'; document.querySelector('[data-forgot-otp]').hidden = false; button.textContent = 'Reset password';
        const note = document.querySelector('.forgot-panel > p');
        if (note) note.textContent = 'Code sent. Enter it with your new password.';
      } else {
        const otp = document.querySelector('[data-reset-otp]').value.trim(); const password = document.querySelector('[data-reset-password]').value;
        const result = await requestJson(form.dataset.apiUrl.replace('/auth/login', '/auth/reset-password'), {email, type: 'PASSWORD_RESET', otp, newPassword: password});
        if (result.success) { forgotPanel.hidden = true; form.hidden = false; document.querySelector('input[name="email"]').value = email; showAlert(form, 'Password updated. Sign in with your new password.'); }
      }
    } catch (error) { showAlert(form, error.message); }
    finally { button.disabled = false; }
  });
  const loginForm = document.querySelector('form[data-auth-mode="login"]');
  if (loginForm) {
    const savedEmail = localStorage.getItem('ellifo.saved-login-email');
    if (savedEmail) { loginForm.elements.email.value = savedEmail; loginForm.elements.rememberMe.checked = true; }
  }
  const googleButton = document.querySelector('[data-google-signin]');
  let googlePopup;
  googleButton?.addEventListener('click', () => {
    const clientId = document.querySelector('meta[name="google-client-id"]')?.content || '149131137858-a75i1iujkoik6foupm4rvjkqrkiu39vs.apps.googleusercontent.com';
    const state = crypto.randomUUID(); const nonce = crypto.randomUUID();
    const isLocalHost = location.hostname === 'localhost' || location.hostname.endsWith('.localhost');
    const callbackOrigin = isLocalHost ? location.origin : 'https://app.ellifo.com';
    const params = new URLSearchParams({client_id: clientId, redirect_uri: `${callbackOrigin}/auth.html`, response_type: 'id_token token', scope: 'openid email profile', nonce, state, prompt: 'consent'});
    googlePopup = window.open(`https://accounts.google.com/o/oauth2/v2/auth?${params}`, 'ellifo-google-signin', 'popup,width=520,height=650');
    const listener = async (event) => {
      if (event.origin !== callbackOrigin || event.source !== googlePopup || event.data?.type !== 'ellifo-google-auth') return;
      window.removeEventListener('message', listener); googlePopup?.close();
      if (event.data.state !== state) { showAlert(loginForm, 'Google sign-in could not be verified. Please try again.'); return; }
      const button = googleButton; button.disabled = true;
      try {
        const organizationId = loginForm.elements.organizationId?.value;
        const result = await requestJson(loginForm.dataset.googleApiUrl, {idToken: event.data.idToken, accessToken: event.data.accessToken, organization_id: organizationId ? Number(organizationId) : null});
        if (result.requiresOrganizationSelection) throw new Error('This email belongs to more than one organization. Enter your Organization ID and try again.');
        await establishSession(loginForm, result, false);
      } catch (error) { showAlert(loginForm, error.message); }
      finally { button.disabled = false; }
    };
    window.addEventListener('message', listener);
  });
  const sidebar = document.getElementById('productSidebar'); const scrim = document.querySelector('[data-sidebar-close]');
  const mobileSidebar = () => window.matchMedia('(max-width: 1023px)').matches;
  const closeSidebar = () => { sidebar?.classList.remove('open'); scrim?.classList.remove('visible'); };
  document.querySelector('[data-sidebar-toggle]')?.addEventListener('click', () => {
    if (mobileSidebar()) { sidebar?.classList.toggle('open'); scrim?.classList.toggle('visible'); }
    else { sidebar?.classList.toggle('collapsed'); document.querySelector('.app-main')?.classList.toggle('sidebar-collapsed'); }
  });
  document.querySelectorAll('.nav-group-toggle').forEach((button) => button.addEventListener('click', () => {
    if (sidebar?.classList.contains('collapsed') && !mobileSidebar()) {
      sidebar.classList.remove('collapsed'); document.querySelector('.app-main')?.classList.remove('sidebar-collapsed');
    }
    const group = button.closest('.nav-group'); const expanded = group?.classList.toggle('expanded') ?? false;
    button.setAttribute('aria-expanded', String(expanded));
  }));
  scrim?.addEventListener('click', closeSidebar);
  window.addEventListener('resize', () => { if (!mobileSidebar()) closeSidebar(); });
  document.querySelector('.banner-close')?.addEventListener('click', (event) => event.currentTarget.closest('.setup-banner')?.remove());
})();
