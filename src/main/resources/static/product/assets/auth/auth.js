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
