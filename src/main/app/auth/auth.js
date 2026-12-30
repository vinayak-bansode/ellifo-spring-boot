(() => {
  const form = document.querySelector('form[data-auth-mode="register"]');
  if (!form) return;

  const countrySelect = form.querySelector("[data-country-select]");
  const stateSelect = form.querySelector("[data-state-select]");
  const phoneCodeSelect = form.querySelector("[data-phone-code-select]");
  const countryNameInput = form.elements.country;
  const phoneInput = form.elements.phone;
  const emailInput = form.elements.email;
  const otpStatus = form.querySelector("[data-register-otp-status]");
  let countries = [];
  let statesRequestId = 0;

  const setOptions = (select, entries, placeholder, selectedValue) => {
    const fragment = document.createDocumentFragment();
    const first = document.createElement("option");
    first.value = "";
    first.textContent = placeholder;
    fragment.append(first);
    entries.forEach((entry) => {
      const option = document.createElement("option");
      option.value = entry.value;
      option.textContent = entry.label;
      if (entry.value === selectedValue) option.selected = true;
      fragment.append(option);
    });
    select.replaceChildren(fragment);
  };

  const flagFor = (iso2) => {
    if (!/^[A-Z]{2}$/.test(iso2 || "")) return "🌐";
    return Array.from(iso2)
      .map((letter) => String.fromCodePoint(127397 + letter.charCodeAt(0)))
      .join("");
  };

  const countryForName = (name) =>
    countries.find((country) => country.name === name);

  const loadStates = async (country) => {
    const requestId = ++statesRequestId;
    stateSelect.disabled = true;
    setOptions(stateSelect, [], "Loading states…", "");
    if (!country?.iso2) {
      setOptions(stateSelect, [], "Choose a country first", "");
      return;
    }
    try {
      const response = await fetch(
        `${form.dataset.countriesUrl}/${encodeURIComponent(country.iso2)}/states`,
        { headers: { Accept: "application/json" } },
      );
      const result = await response.json().catch(() => ({}));
      if (requestId !== statesRequestId) return;
      if (!response.ok || result.success === false)
        throw new Error(result.message || "States could not be loaded.");
      const entries = (result.data || [])
        .map((state) => ({ value: state.name, label: state.name }))
        .filter((state) => state.value);
      setOptions(
        stateSelect,
        entries,
        entries.length ? "Select State / Province" : "No states available",
        entries[0]?.value || "",
      );
      stateSelect.disabled = entries.length === 0;
    } catch (_) {
      if (requestId !== statesRequestId) return;
      setOptions(stateSelect, [], "States unavailable", "");
      stateSelect.disabled = true;
    }
  };

  const updateCountry = async (countryName) => {
    countryNameInput.value = countryName;
    const country = countryForName(countryName);
    if (country?.phonecode) {
      const code = String(country.phonecode).startsWith("+")
        ? String(country.phonecode)
        : `+${country.phonecode}`;
      phoneCodeSelect.value = code;
    }
    await loadStates(country);
  };

  const loadCountries = async () => {
    countrySelect.disabled = true;
    setOptions(countrySelect, [], "Loading countries…", "");
    try {
      const response = await fetch(form.dataset.countriesUrl, {
        headers: { Accept: "application/json" },
      });
      const result = await response.json().catch(() => ({}));
      if (!response.ok || result.success === false)
        throw new Error(result.message || "Countries could not be loaded.");
      countries = result.data || [];
      const countryEntries = countries
        .map((country) => ({
          value: country.name,
          label: `${flagFor(country.iso2)}  ${country.name}`,
        }))
        .filter((country) => country.value);
      const phoneEntries = countries
        .map((country) => {
          const rawCode = String(country.phonecode || "");
          const code = rawCode.startsWith("+") ? rawCode : `+${rawCode}`;
          return {
            value: code,
            label: `${flagFor(country.iso2)}  ${code}  ${country.name}`,
          };
        })
        .filter((entry) => entry.value !== "+");
      const defaultCountry =
        countries.find(
          (country) => country.iso2 === "IN" || country.name === "India",
        ) || countries[0];
      const defaultCode = defaultCountry
        ? `+${String(defaultCountry.phonecode || "91").replace(/^\+/, "")}`
        : "+91";
      setOptions(
        countrySelect,
        countryEntries,
        "Select Country",
        defaultCountry?.name || "",
      );
      setOptions(
        phoneCodeSelect,
        phoneEntries,
        "Code",
        phoneEntries.some((entry) => entry.value === defaultCode)
          ? defaultCode
          : "+91",
      );
      countrySelect.disabled = countryEntries.length === 0;
      if (defaultCountry) await updateCountry(defaultCountry.name);
    } catch (_) {
      setOptions(countrySelect, [], "Countries unavailable", "");
      countrySelect.disabled = true;
      setOptions(stateSelect, [], "States unavailable", "");
      stateSelect.disabled = true;
    }
  };

  countrySelect?.addEventListener("change", () =>
    updateCountry(countrySelect.value),
  );
  emailInput?.addEventListener("input", () => {
    form.dataset.emailVerified = "false";
    if (otpStatus)
      otpStatus.textContent = "Verify your personal email address using OTP.";
  });

  document.querySelectorAll(".enrollment-tier input").forEach((radio) => {
    radio.addEventListener("change", () => {
      document
        .querySelectorAll(".enrollment-tier")
        .forEach((tier) =>
          tier.classList.toggle(
            "selected",
            tier.querySelector("input")?.checked,
          ),
        );
    });
  });

  const slugInput = form.elements.organizationSlug;
  const tenantPreview = document.querySelector("[data-tenant-preview]");
  const suffix =
    document.querySelector(".slug-suffix")?.textContent?.trim() ||
    ".ellifo.com";
  const updateSlug = () => {
    const slug = slugInput.value.trim().toLowerCase() || "your-subdomain";
    tenantPreview.textContent = `${slug}${suffix.startsWith(".") ? suffix : `.${suffix}`}`;
  };
  slugInput?.addEventListener("input", updateSlug);
  updateSlug();
  loadCountries();
})();

(() => {
  const form = document.querySelector('form[data-auth-mode="register"]');
  const steps = form ? [...form.querySelectorAll('[data-registration-step]')] : [];
  if (!steps.length) return;
  let currentStep = 0;
  const progress = [...document.querySelectorAll('.registration-progress [data-registration-go]')];
  const alert = document.querySelector('[data-form-alert]');
  const next = form.querySelector('[data-registration-next]');
  const back = form.querySelector('[data-registration-back]');
  const create = form.querySelector('[data-registration-create]');
  const value = name => form.elements.namedItem(name)?.value.trim() || '';
  const message = text => {
    alert.textContent = text;
    alert.hidden = false;
    alert.scrollIntoView({ block: 'nearest', behavior: 'smooth' });
  };
  const reviewList = (selector, rows) => {
    const root = form.querySelector(selector);
    root.replaceChildren();
    rows.forEach(([label, text]) => {
      const entry = document.createElement('div');
      const term = document.createElement('dt'); term.textContent = label;
      const description = document.createElement('dd'); description.textContent = text || 'Not provided';
      entry.append(term, description); root.append(entry);
    });
  };
  const showStep = (index, focus = true) => {
    currentStep = index;
    steps.forEach((step, i) => { step.hidden = i !== index; });
    progress.forEach((button, i) => {
      button.classList.toggle('complete', i < index);
      if (i === index) button.setAttribute('aria-current', 'step');
      else button.removeAttribute('aria-current');
    });
    document.querySelector('[data-registration-step-copy]').textContent = `STEP ${index + 1} OF 3`;
    next.hidden = index === 2; create.hidden = index !== 2; back.hidden = index === 0;
    if (index === 2) {
      reviewList('[data-registration-school-review]', [
        ['Institution', value('organizationName')],
        ['School portal', document.querySelector('[data-tenant-preview]').textContent],
        ['Type', form.elements.organizationType.selectedOptions[0]?.textContent],
        ['Location', [value('city'), value('state'), value('country'), value('postalCode')].filter(Boolean).join(', ')],
        ['Enrollment', form.querySelector('input[name="enrollmentTier"]:checked')?.closest('label').querySelector('strong').textContent.replace('Popular', '').trim()],
      ]);
      reviewList('[data-registration-admin-review]', [
        ['Name', `${value('firstName')} ${value('lastName')}`],
        ['Email', `${value('email')} · Verified`],
        ['Mobile', `${value('phoneCountryCode')} ${value('phone')}`],
      ]);
    }
    if (focus) {
      const heading = steps[index].querySelector('h2');
      heading.tabIndex = -1; heading.focus({ preventScroll: true });
      document.querySelector('.register-card').scrollIntoView({ behavior: 'smooth', block: 'start' });
    }
  };
  const validateStep = index => {
    const controls = [...steps[index].querySelectorAll('input,select')];
    const unavailable = controls.find(control => control.required && control.disabled);
    if (unavailable) { showStep(index); message('Location options are not ready. Please wait for them to load or choose another country.'); return false; }
    const invalid = controls.find(control => !control.checkValidity());
    if (invalid) { showStep(index); invalid.reportValidity(); return false; }
    if (index === 1 && form.dataset.emailVerified !== 'true') {
      showStep(1); message('Verify your email address before continuing.');
      form.elements.registrationOtp.focus(); return false;
    }
    return true;
  };
  const moveTo = index => {
    alert.hidden = true;
    if (index > currentStep) {
      for (let i = 0; i < index; i++) if (!validateStep(i)) return;
    }
    showStep(index);
  };
  document.querySelectorAll('[data-registration-go]').forEach(button => {
    button.addEventListener('click', () => moveTo(Number(button.dataset.registrationGo)));
  });
  next.addEventListener('click', () => moveTo(currentStep + 1));
  back.addEventListener('click', () => moveTo(currentStep - 1));
  // Stop implicit Enter submission until the user has completed all steps.
  form.addEventListener('submit', event => {
    if (currentStep !== 2) {
      event.preventDefault(); event.stopImmediatePropagation(); moveTo(currentStep + 1); return;
    }
    for (let i = 0; i < 2; i++) if (!validateStep(i)) {
      event.preventDefault(); event.stopImmediatePropagation(); return;
    }
  }, true);
  showStep(0, false);
})();
