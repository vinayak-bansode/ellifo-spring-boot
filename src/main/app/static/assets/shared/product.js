(() => {
  document.querySelectorAll("[data-school-selector]").forEach((select) => {
    select.addEventListener("change", () => {
      const slug = select.selectedOptions[0]?.dataset.schoolSlug;
      const suffix = select.dataset.tenantDomainSuffix;
      if (!slug || !suffix || !/^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?$/i.test(slug)) return;
      const target = new URL(window.location.href);
      target.hostname = `${slug}.${suffix}`;
      target.pathname = "/login";
      target.search = "";
      target.hash = "";
      window.location.assign(target.href);
    });
  });
  const requestJson = async (url, body) => {
    const response = await fetch(url, {
      method: "POST",
      headers: {
        Accept: "application/json",
        "Content-Type": "application/json",
      },
      body: JSON.stringify(body),
    });
    const data = await response.json().catch(() => ({}));
    if (!response.ok || data.success === false)
      throw new Error(data.message || `Request failed (${response.status}).`);
    return data;
  };
  const showAlert = (form, message) => {
    const box = form
      ?.closest(".auth-card, .register-card")
      ?.querySelector("[data-form-alert]");
    if (box) {
      box.textContent = message;
      box.hidden = false;
    }
  };
  const establishSession = async (form, result, rememberMe = false) => {
    if (!result.token)
      throw new Error(
        "The authentication response did not contain a session token.",
      );
    const csrf = form.querySelector('input[name="_csrf"]');
    const headers = {
      Accept: "application/json",
      "Content-Type": "application/json",
    };
    if (csrf && csrf.value && form.dataset.csrfHeader) {
      headers[form.dataset.csrfHeader] = csrf.value;
    }
    const sessionResponse = await fetch(form.dataset.sessionUrl, {
      method: "POST",
      body: JSON.stringify({ token: result.token, remember_me: rememberMe }),
      headers,
    });
    const session = await sessionResponse.json().catch(() => ({}));
    if (!sessionResponse.ok || !session.success)
      throw new Error(
        session.message ||
          "Sign-in succeeded, but the web session could not be started. Please try again.",
      );
    window.location.assign(session.redirect || "/dashboard");
  };
  document.querySelectorAll("[data-password-toggle]").forEach((button) => {
    button.addEventListener("click", () => {
      const input = button.parentElement.querySelector("input");
      const visible = input.type === "password";
      input.type = visible ? "text" : "password";
      button.dataset.visible = visible ? "true" : "false";
      const label = button.querySelector("[data-password-toggle-label]");
      if (label) label.textContent = visible ? "Hide" : "Show";
      else if (!button.querySelector(".iconsax, svg"))
        button.textContent = visible ? "Hide" : "Show";
      button.setAttribute(
        "aria-label",
        `${visible ? "Hide" : "Show"} password`,
      );
    });
  });
  const strengthInput = document.querySelector('input[name="password"]');
  const strengthLabel = document.querySelector("[data-password-strength]");
  strengthInput?.addEventListener("input", () => {
    const n = strengthInput.value.length;
    if (strengthLabel)
      strengthLabel.textContent =
        n === 0
          ? "Use at least 8 characters."
          : n < 8
            ? "Add more characters (8 minimum)."
            : n < 12
              ? "Good length. Add a number or symbol for extra strength."
              : "Strong password length.";
  });
  document.querySelectorAll("[data-async-form]").forEach((form) => {
    form.addEventListener("submit", async (event) => {
      if (!window.fetch) return;
      event.preventDefault();
      if (!form.reportValidity()) return;
      const submit = form.querySelector('button[type="submit"]');
      const original = submit?.innerHTML;
      const values = new FormData(form);
      if (form.dataset.authMode === "login") {
        const savedEmail = localStorage.getItem("ellifo.saved-login-email");
        if (savedEmail && !form.elements.email.value)
          form.elements.email.value = savedEmail;
      }
      const alert = form
        .closest(".auth-card, .register-card")
        ?.querySelector("[data-form-alert]");
      if (alert) {
        alert.hidden = true;
        alert.textContent = "";
      }
      if (submit) {
        submit.disabled = true;
        submit.textContent = "Working…";
      }
      try {
        const mode = form.dataset.authMode;
        let payload;
        if (mode === "login") {
          payload = {
            email: values.get("email"),
            password: values.get("password"),
            organization_id: values.get("organizationId")
              ? Number(values.get("organizationId"))
              : null,
          };
        } else {
          if (form.dataset.emailVerified !== "true")
            throw new Error(
              "Verify your registration email before creating the workspace.",
            );
          payload = {
            user: {
              first_name: values.get("firstName"),
              last_name: values.get("lastName"),
              email: values.get("email"),
              password: values.get("password"),
              phone: values.get("phone")
                ? `${values.get("phoneCountryCode")} ${String(values.get("phone")).trim()}`
                : null,
              user_type: "SCHOOL",
            },
            organization: {
              name: values.get("organizationName"),
              slug: values.get("organizationSlug"),
              website: values.get("website") || null,
              city: values.get("city") || null,
              state: values.get("state") || null,
              country: values.get("country") || null,
              postal_code: values.get("postalCode") || null,
              udise_code: values.get("udiseCode") || null,
              organization_type: values.get("organizationType"),
              extra_data: { enrollment_tier: values.get("enrollmentTier") },
            },
          };
        }
        const result = await requestJson(form.dataset.apiUrl, payload);
        if (result.requiresOrganizationSelection)
          throw new Error(
            "This email belongs to more than one school. Select your school and try again.",
          );
        const remember = values.get("rememberMe") === "on";
        if (remember)
          localStorage.setItem(
            "ellifo.saved-login-email",
            String(values.get("email") || ""),
          );
        else localStorage.removeItem("ellifo.saved-login-email");
        await establishSession(form, result, remember);
      } catch (error) {
        showAlert(
          form,
          error.message || "The server could not be reached. Please try again.",
        );
      } finally {
        if (submit) {
          submit.disabled = false;
          submit.innerHTML = original;
        }
      }
    });
  });
  const slug = document.querySelector('input[name="organizationSlug"]');
  const name = document.querySelector('input[name="organizationName"]');
  const suffix =
    document.querySelector(".slug-input > span")?.textContent || ".localhost";
  const preview = document.querySelector("[data-tenant-preview]");
  const updatePreview = () => {
    if (preview)
      preview.textContent = `${slug?.value || "apsc"}${suffix}`;
  };
  name?.addEventListener("input", () => {
    if (slug?.dataset.edited === "true") return;
    if (!slug) return;
    const words = name.value.toLowerCase().match(/[a-z0-9]+/g) || [];
    const significant = words.filter((word) => !["and", "of", "the"].includes(word));
    const parts = significant.length ? significant : words;
    const suggestion = parts.length > 1 ? parts.map((word) => word[0]).join("") : parts[0] || "";
    slug.value = (suggestion.length >= 2 ? suggestion : words.join("")).slice(0, 6);
    updatePreview();
  });
  slug?.addEventListener("input", () => {
    slug.dataset.edited = "true";
    updatePreview();
  });
  const registerForm = document.querySelector(
    'form[data-auth-mode="register"]',
  );
  const regStatus = document.querySelector("[data-register-otp-status]");
  document
    .querySelector("[data-register-send-otp]")
    ?.addEventListener("click", async (event) => {
      const email = registerForm?.elements.email.value.trim();
      if (!email) {
        showAlert(registerForm, "Enter your registration email first.");
        return;
      }
      const button = event.currentTarget;
      button.disabled = true;
      try {
        const result = await requestJson(registerForm.dataset.otpUrl, {
          email,
          type: "ACCOUNT_VERIFICATION",
        });
        registerForm.dataset.emailVerified = "false";
        if (regStatus)
          regStatus.textContent =
            result.message || "Code sent. Check your email.";
      } catch (error) {
        showAlert(registerForm, error.message);
      } finally {
        button.disabled = false;
      }
    });
  document
    .querySelector("[data-register-verify-otp]")
    ?.addEventListener("click", async (event) => {
      const email = registerForm?.elements.email.value.trim();
      const otp = registerForm?.elements.registrationOtp.value.trim();
      if (!email || !otp) {
        showAlert(registerForm, "Enter your email and verification code.");
        return;
      }
      const button = event.currentTarget;
      button.disabled = true;
      try {
        await requestJson(registerForm.dataset.verifyOtpUrl, {
          email,
          type: "ACCOUNT_VERIFICATION",
          otp,
        });
        registerForm.dataset.emailVerified = "true";
        if (regStatus) regStatus.textContent = "Email verified.";
      } catch (error) {
        showAlert(registerForm, error.message);
      } finally {
        button.disabled = false;
      }
    });
  const forgotPanel = document.querySelector("[data-forgot-panel]");
  let forgotStep = "email";
  document
    .querySelector("[data-forgot-open]")
    ?.addEventListener("click", () => {
      const emailInput = document.querySelector("[data-reset-email]");
      emailInput.value =
        document.querySelector(
          'form[data-auth-mode="login"] input[name="email"]',
        )?.value || "";
      forgotStep = "email";
      const school = document.querySelector("[data-reset-school]");
      school.value = document.querySelector('form[data-auth-mode="login"]').elements.organizationId?.value || "";
      school.disabled = false;
      emailInput.disabled = false;
      document.querySelector("[data-forgot-otp]").hidden = true;
      document.querySelector("[data-reset-otp]").value = "";
      document.querySelector("[data-reset-password]").value = "";
      document.querySelector("[data-forgot-action]").textContent = "Send code";
      document.querySelector(".forgot-panel > p").textContent = "We'll send a verification code to your email to confirm it's you.";
      forgotPanel.hidden = false;
      document.querySelector('.auth-card form[data-auth-mode="login"]').hidden =
        true;
    });
  document
    .querySelector("[data-forgot-close]")
    ?.addEventListener("click", () => {
      forgotPanel.hidden = true;
      document.querySelector('.auth-card form[data-auth-mode="login"]').hidden =
        false;
    });
  document
    .querySelector("[data-forgot-action]")
    ?.addEventListener("click", async (event) => {
      const form = document.querySelector('form[data-auth-mode="login"]');
      const button = event.currentTarget;
      const email = document.querySelector("[data-reset-email]").value.trim();
      const school = document.querySelector("[data-reset-school]");
      const organizationId = school.value ? Number(school.value) : null;
      if (!organizationId) {
        showAlert(form, "Select your school.");
        return;
      }
      if (!email) {
        showAlert(form, "Enter your account email.");
        return;
      }
      button.disabled = true;
      try {
        if (forgotStep === "email") {
          await requestJson(
            form.dataset.apiUrl.replace("/auth/login", "/auth/send-otp"),
            { email, type: "PASSWORD_RESET", organization_id: organizationId },
          );
          forgotStep = "reset";
          school.disabled = true;
          document.querySelector("[data-reset-email]").disabled = true;
          document.querySelector("[data-forgot-otp]").hidden = false;
          button.textContent = "Reset password";
          const note = document.querySelector(".forgot-panel > p");
          if (note)
            note.textContent = "Code sent. Enter it with your new password.";
        } else {
          const otp = document.querySelector("[data-reset-otp]").value.trim();
          const password = document.querySelector(
            "[data-reset-password]",
          ).value;
          const result = await requestJson(
            form.dataset.apiUrl.replace("/auth/login", "/auth/reset-password"),
            { email, type: "PASSWORD_RESET", otp, newPassword: password, organization_id: organizationId },
          );
          if (result.success) {
            forgotPanel.hidden = true;
            form.hidden = false;
            form.elements.email.value = email;
            form.elements.password.value = "";
            form.elements.organizationId.value = String(organizationId);
            showAlert(
              form,
              "Password updated. Sign in with your new password.",
            );
          }
        }
      } catch (error) {
        showAlert(form, error.message);
      } finally {
        button.disabled = false;
      }
    });
  const loginForm = document.querySelector('form[data-auth-mode="login"]');
  if (loginForm) {
    const savedEmail = localStorage.getItem("ellifo.saved-login-email");
    if (savedEmail) {
      loginForm.elements.email.value = savedEmail;
      loginForm.elements.rememberMe.checked = true;
    }
  }
  const googleButton = document.querySelector("[data-google-signin]");
  let googlePopup;
  let googleMessageListener;
  googleButton?.addEventListener("click", () => {
    const school = loginForm?.elements.organizationId;
    if (!school?.value) {
      showAlert(loginForm, "Select your school before continuing.");
      school?.reportValidity();
      return;
    }
    const organizationId = school.value;
    const clientId = document.querySelector('meta[name="google-client-id"]')?.content;
    if (!clientId) {
      showAlert(loginForm, "Google sign-in is not configured. Please contact support.");
      return;
    }
    if (googleMessageListener) window.removeEventListener("message", googleMessageListener);
    const state = JSON.stringify({ nonce: crypto.randomUUID(), origin: location.origin });
    const configuredRedirect = document.querySelector('meta[name="google-redirect-uri"]')?.content;
    const redirectUri = new URL(configuredRedirect || "/auth.html", location.origin);
    const callbackOrigin = redirectUri.origin;
    const params = new URLSearchParams({
      client_id: clientId,
      redirect_uri: redirectUri.href,
      response_type: "token id_token",
      scope: "openid email profile",
      nonce: crypto.randomUUID(),
      state,
      prompt: "select_account",
    });
    googlePopup = window.open(
      `https://accounts.google.com/o/oauth2/v2/auth?${params}`,
      "ellifo-google-signin",
      "popup,width=520,height=650",
    );
    if (!googlePopup) {
      showAlert(loginForm, "Allow pop-ups for this site, then try Google sign-in again.");
      return;
    }
    const listener = async (event) => {
      if (
        event.origin !== callbackOrigin ||
        event.source !== googlePopup ||
        event.data?.type !== "ellifo-google-auth"
      ) return;
      window.removeEventListener("message", listener);
      googlePopup?.close();
      if (event.data.state !== state) {
        showAlert(loginForm, "Google sign-in could not be verified. Please try again.");
        return;
      }
      if (event.data.error) {
        showAlert(loginForm, event.data.error === "access_denied"
          ? "Google sign-in was cancelled. You can try again."
          : "Google sign-in failed. Please try again.");
        return;
      }
      googleButton.disabled = true;
      try {
        const result = await requestJson(loginForm.dataset.googleApiUrl, {
          idToken: event.data.idToken,
          accessToken: event.data.accessToken,
          organization_id: organizationId ? Number(organizationId) : null,
        });
        if (result.requiresOrganizationSelection)
          throw new Error("This email belongs to more than one school. Select your school and try again.");
        await establishSession(loginForm, result, false);
      } catch (error) {
        showAlert(loginForm, error.message);
      } finally {
        googleButton.disabled = false;
      }
    };
    googleMessageListener = listener;
    window.addEventListener("message", listener);
  });
  const sidebar = document.getElementById("productSidebar");
  const scrim = document.querySelector("[data-sidebar-close]");
  const sideNav = sidebar?.querySelector(".side-nav");
  const sideNavScrollKey = "ellifo-sidebar-scroll-top";
  // Keep the selected child visible after navigating into a module's detail pages.
  const currentNavPath = window.location.pathname.replace(/\/$/, '');
  const childLinks = [...(sideNav?.querySelectorAll('.nav-children a[href]') || [])];
  const selectedNav = childLinks.filter(link => {
    const target = new URL(link.href, window.location.origin).pathname.replace(/\/$/, '');
    return currentNavPath === target || currentNavPath.startsWith(target + '/');
  }).sort((a, b) => b.pathname.length - a.pathname.length)[0];
  if (selectedNav) {
    selectedNav.classList.add('active');
    selectedNav.setAttribute('aria-current', 'page');
    const group = selectedNav.closest('.nav-group');
    group?.classList.add('expanded');
    group?.querySelector('.nav-group-toggle')?.setAttribute('aria-expanded', 'true');
  }

  if (sideNav) {
    let savedScroll = null;
    try {
      savedScroll = window.sessionStorage.getItem(sideNavScrollKey);
    } catch (_) {
      savedScroll = null;
    }
    if (savedScroll !== null && Number.isFinite(Number(savedScroll))) {
      requestAnimationFrame(() => {
        sideNav.scrollTop = Number(savedScroll);
      });
    } else {
      const activeLink = sideNav.querySelector(
        ".nav-children a.active, .nav-link.active",
      );
      if (activeLink) {
        requestAnimationFrame(() => {
          const navRect = sideNav.getBoundingClientRect();
          const activeRect = activeLink.getBoundingClientRect();
          if (activeRect.top < navRect.top || activeRect.bottom > navRect.bottom) {
            sideNav.scrollTop += activeRect.top - navRect.top - (navRect.height - activeRect.height) / 2;
          }
        });
      }
    }
    sideNav.addEventListener("scroll", () => {
      try {
        window.sessionStorage.setItem(sideNavScrollKey, String(sideNav.scrollTop));
      } catch (_) {
        // Keep navigation usable when browser storage is unavailable.
      }
    }, { passive: true });
    sideNav.querySelectorAll('a[href]').forEach((link) => {
      link.addEventListener("click", () => {
        try {
          window.sessionStorage.setItem(sideNavScrollKey, String(sideNav.scrollTop));
        } catch (_) {
          // The current scroll position will still be restored by the browser.
        }
      });
    });
  }
  const mobileSidebar = () => window.matchMedia("(max-width: 1023px)").matches;
  const closeSidebar = () => {
    sidebar?.classList.remove("open");
    scrim?.classList.remove("visible");
  };
  document
    .querySelector("[data-sidebar-toggle]")
    ?.addEventListener("click", () => {
      if (mobileSidebar()) {
        sidebar?.classList.toggle("open");
        scrim?.classList.toggle("visible");
      } else {
        sidebar?.classList.toggle("collapsed");
        document
          .querySelector(".app-main")
          ?.classList.toggle("sidebar-collapsed");
      }
    });
  document.querySelectorAll(".nav-group-toggle").forEach((button) =>
    button.addEventListener("click", () => {
      if (sidebar?.classList.contains("collapsed") && !mobileSidebar()) {
        sidebar.classList.remove("collapsed");
        document
          .querySelector(".app-main")
          ?.classList.remove("sidebar-collapsed");
      }
      const group = button.closest(".nav-group");
      const expanded = group?.classList.toggle("expanded") ?? false;
      button.setAttribute("aria-expanded", String(expanded));
    }),
  );
  scrim?.addEventListener("click", closeSidebar);
  window.addEventListener("resize", () => {
    if (!mobileSidebar()) closeSidebar();
  });
  document
    .querySelector(".banner-close")
    ?.addEventListener("click", (event) =>
      event.currentTarget.closest(".setup-banner")?.remove(),
    );

  // Keep the native select as the submitted form value while presenting the
  // same searchable, anchored option panel on auth and product screens.
  const enhancedDropdowns = [];
  let dropdownIndex = 0;
  const closeDropdown = (dropdown) => {
    dropdown.panel.classList.remove("open");
    dropdown.trigger.setAttribute("aria-expanded", "false");
    dropdown.wrapper.classList.remove("dropdown-open");
    if (dropdown.active === true) dropdown.active = false;
  };
  const closeOtherDropdowns = (except) => {
    enhancedDropdowns.forEach((dropdown) => {
      if (dropdown !== except && dropdown.active) closeDropdown(dropdown);
    });
  };

  function enhanceDropdown(select) {
    if (select.multiple || select.dataset.nativeDropdown === "true" || select.dataset.ellifoDropdownEnhanced === "true") return;
    select.dataset.ellifoDropdownEnhanced = "true";
    const index = dropdownIndex++;
    const fieldLabel = select.getAttribute("aria-label") || [...(select.closest("label")?.childNodes || [])]
      .filter((node) => node !== select)
      .map((node) => node.textContent || "")
      .join(" ")
      .replace(/\s+/g, " ")
      .trim();
    const wrapper = document.createElement("span");
    wrapper.className = "ellifo-dropdown";
    const inlineWidth = select.style.width;
    if (inlineWidth) wrapper.style.width = inlineWidth;
    select.parentNode.insertBefore(wrapper, select);
    wrapper.append(select);
    select.classList.add("ellifo-dropdown-native");
    select.tabIndex = -1;
    select.setAttribute("aria-hidden", "true");

    const trigger = document.createElement("button");
    trigger.type = "button";
    trigger.className = "ellifo-dropdown-trigger";
    trigger.setAttribute("role", "combobox");
    trigger.setAttribute("aria-haspopup", "listbox");
    trigger.setAttribute("aria-expanded", "false");
    trigger.setAttribute("aria-controls", `ellifo-dropdown-list-${index}`);
    const value = document.createElement("span");
    value.className = "ellifo-dropdown-value";
    trigger.append(value);
    wrapper.insertBefore(trigger, select);

    const panel = document.createElement("div");
    panel.className = "ellifo-dropdown-panel";
    panel.id = `ellifo-dropdown-list-${index}`;
    panel.setAttribute("role", "listbox");
    const searchWrap = document.createElement("div");
    searchWrap.className = "ellifo-dropdown-search-wrap";
    const search = document.createElement("input");
    search.type = "search";
    search.className = "ellifo-dropdown-search";
    search.placeholder = "Search...";
    search.setAttribute("aria-label", "Search options");
    search.autocomplete = "off";
    searchWrap.append(search);
    const options = document.createElement("div");
    options.className = "ellifo-dropdown-options";
    panel.append(searchWrap, options);
    const panelHost = select.closest("dialog") || document.body;
    panelHost.append(panel);
    panel.addEventListener("click", (event) => event.stopPropagation());

    const dropdown = { wrapper, select, trigger, panel, search, options, active: false, showInvalid: false };
    enhancedDropdowns.push(dropdown);
    function renderOptions() {
      const query = search.value.trim().toLocaleLowerCase();
      options.replaceChildren();
      let matches = 0;
      [...select.options].forEach((nativeOption, optionIndex) => {
        const label = nativeOption.textContent.trim();
        if (query && !label.toLocaleLowerCase().includes(query)) return;
        matches += 1;
        const item = document.createElement("button");
        item.type = "button";
        item.className = "ellifo-dropdown-option";
        item.setAttribute("role", "option");
        item.setAttribute("aria-selected", String(optionIndex === select.selectedIndex));
        item.disabled = nativeOption.disabled;
        const itemLabel = document.createElement("span");
        itemLabel.textContent = label;
        const check = document.createElement("span");
        check.className = "ellifo-dropdown-check";
        check.textContent = optionIndex === select.selectedIndex ? "✓" : "";
        item.append(itemLabel, check);
        item.addEventListener("click", () => {
          select.selectedIndex = optionIndex;
          select.dispatchEvent(new Event("input", { bubbles: true }));
          select.dispatchEvent(new Event("change", { bubbles: true }));
          syncValue();
          closeDropdown(dropdown);
          trigger.focus();
        });
        options.append(item);
      });
      if (!matches) {
        const empty = document.createElement("div");
        empty.className = "ellifo-dropdown-empty";
        empty.textContent = "No results found";
        options.append(empty);
      }
    }
    function syncValue() {
      const selected = select.selectedOptions[0];
      const label = selected?.textContent.trim() || select.dataset.placeholder || "Choose...";
      value.textContent = label;
      value.classList.toggle("ellifo-dropdown-placeholder", !selected || selected.value === "");
      trigger.disabled = select.disabled;
      trigger.setAttribute("aria-label", fieldLabel ? `${fieldLabel}: ${label}` : label);
      trigger.setAttribute("aria-required", String(select.required));
      const showInvalid = dropdown.showInvalid && !select.validity.valid && select.required;
      trigger.setAttribute("aria-invalid", String(showInvalid));
      wrapper.classList.toggle("ellifo-dropdown-invalid", showInvalid);
      if (dropdown.active) renderOptions();
    }
    function positionPanel() {
      if (!dropdown.active) return;
      const rect = trigger.getBoundingClientRect();
      const gap = 6;
      const margin = 8;
      const width = Math.min(Math.max(rect.width, 200), window.innerWidth - margin * 2);
      const below = window.innerHeight - rect.bottom - gap - margin;
      const above = rect.top - gap - margin;
      const openUp = below < 210 && above > below;
      const available = Math.max(120, openUp ? above : below);
      const left = Math.min(Math.max(margin, rect.left), window.innerWidth - width - margin);
      panel.style.left = `${left}px`;
      panel.style.width = `${width}px`;
      panel.style.maxHeight = `${Math.min(340, available)}px`;
      panel.style.top = openUp ? "auto" : `${rect.bottom + gap}px`;
      panel.style.bottom = openUp ? `${window.innerHeight - rect.top + gap}px` : "auto";
    }
    function openDropdown() {
      if (select.disabled) return;
      closeOtherDropdowns(dropdown);
      dropdown.active = true;
      search.value = "";
      renderOptions();
      panel.classList.add("open");
      wrapper.classList.add("dropdown-open");
      trigger.setAttribute("aria-expanded", "true");
      positionPanel();
      window.requestAnimationFrame(() => search.focus());
    }
    trigger.addEventListener("click", (event) => {
      event.preventDefault();
      if (dropdown.active) closeDropdown(dropdown);
      else openDropdown();
    });
    trigger.addEventListener("keydown", (event) => {
      if (["ArrowDown", "Enter", " "].includes(event.key)) {
        event.preventDefault();
        openDropdown();
      }
      if (event.key === "Escape") closeDropdown(dropdown);
    });
    search.addEventListener("input", renderOptions);
    search.addEventListener("keydown", (event) => {
      if (event.key === "Escape") {
        event.preventDefault();
        closeDropdown(dropdown);
        trigger.focus();
      } else if (event.key === "ArrowDown") {
        event.preventDefault();
        options.querySelector(".ellifo-dropdown-option:not(:disabled)")?.focus();
      }
    });
    options.addEventListener("keydown", (event) => {
      const items = [...options.querySelectorAll(".ellifo-dropdown-option:not(:disabled)")];
      if (!items.length) return;
      const current = items.indexOf(document.activeElement);
      if (event.key === "ArrowDown" || event.key === "ArrowUp") {
        event.preventDefault();
        const step = event.key === "ArrowDown" ? 1 : -1;
        items[(current + step + items.length) % items.length]?.focus();
      } else if (event.key === "Escape") {
        closeDropdown(dropdown);
        trigger.focus();
      }
    });
    select.addEventListener("ellifo:sync", syncValue);
    select.addEventListener("change", () => {
      if (select.validity.valid) dropdown.showInvalid = false;
      syncValue();
    });
    select.addEventListener("invalid", (event) => {
      event.preventDefault();
      dropdown.showInvalid = true;
      trigger.setAttribute("aria-invalid", "true");
      wrapper.classList.add("ellifo-dropdown-invalid");
      trigger.focus();
      openDropdown();
    });
    select.form?.addEventListener("reset", () => window.setTimeout(syncValue, 0));
    new MutationObserver(syncValue).observe(select, {
      attributes: true,
      childList: true,
      subtree: true,
    });
    syncValue();
    window.addEventListener("resize", positionPanel, { passive: true });
    window.addEventListener("scroll", positionPanel, { passive: true, capture: true });
  }

  document.querySelectorAll(".app-page select, .auth-page select").forEach(enhanceDropdown);
  const dropdownObserver = new MutationObserver((records) => {
    records.forEach((record) => record.addedNodes.forEach((node) => {
      if (!(node instanceof Element)) return;
      if (node.matches(".app-page select, .auth-page select")) enhanceDropdown(node);
      node.querySelectorAll?.(".app-page select, .auth-page select").forEach(enhanceDropdown);
    }));
  });
  dropdownObserver.observe(document.body, { childList: true, subtree: true });
  window.EllifoDropdowns = { enhance: enhanceDropdown };

  document.addEventListener("click", (event) => {
    document.querySelectorAll("details[open]").forEach((details) => {
      if (!details.contains(event.target)) {
        details.removeAttribute("open");
      }
    });
    enhancedDropdowns.forEach((dropdown) => {
      if (dropdown.active && !dropdown.wrapper.contains(event.target) && !dropdown.panel.contains(event.target)) {
        closeDropdown(dropdown);
      }
    });
  });

  // Shared search field behavior keeps the clear action and active state the
  // same on every server-rendered product page.
  document.querySelectorAll("[data-product-search]").forEach((input) => {
    const clearButton = input.closest(".product-search")?.querySelector("[data-search-clear]");
    const syncClearButton = () => {
      if (clearButton) clearButton.hidden = input.value.length === 0;
    };
    input.addEventListener("input", syncClearButton);
    clearButton?.addEventListener("click", () => {
      input.value = "";
      input.dispatchEvent(new Event("input", { bubbles: true }));
      input.focus();
    });
    input.form?.addEventListener("reset", () => window.setTimeout(syncClearButton, 0));
    syncClearButton();
  });

  // Topbar Dropdown Navigation & Theme Selector
  const initTopbarNavigation = () => {
    const collapseAllHeaderDropdowns = () => {
      document.querySelectorAll(".nav-item").forEach((el) => {
        el.setAttribute("data-open", "false");
      });
      document.querySelectorAll(".dropdown-btn, .profile-btn, .nav-btn, .more-btn").forEach((btn) => {
        btn.classList.remove("active");
      });
    };

    document.addEventListener("click", (e) => {
      const themeBtn = e.target.closest("[data-theme-val]");
      if (themeBtn) {
        const themeVal = themeBtn.dataset.themeVal;
        if (window.EllifoTheme?.apply) {
          window.EllifoTheme.apply(themeVal);
        } else {
          document.documentElement.setAttribute("data-theme", themeVal);
          try { localStorage.setItem("ellifo-theme", themeVal); } catch (_) {}
        }
        return;
      }

      const toggleBtn = e.target.closest(".nav-item > button, .nav-item > .nav-btn, .nav-item > .profile-btn, .nav-item > .more-btn, .dropdown-btn");
      if (toggleBtn) {
        const item = toggleBtn.closest(".nav-item");
        const menu = item?.querySelector(".dropdown-menu, .dropdown-btn-menu, .btn-icon-dropdown-menu");
        if (menu && menu.contains(e.target)) return;

        const isOpen = (item && item.getAttribute("data-open") === "true") || toggleBtn.classList.contains("active");
        collapseAllHeaderDropdowns();
        if (!isOpen && item) {
          item.setAttribute("data-open", "true");
          toggleBtn.classList.add("active");
        }
      } else {
        const insideMenu = e.target.closest(".dropdown-menu, .dropdown-btn-menu, .btn-icon-dropdown-menu");
        if (!insideMenu) {
          collapseAllHeaderDropdowns();
        }
      }
    });
  };

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", initTopbarNavigation);
  } else {
    initTopbarNavigation();
  }
})();
