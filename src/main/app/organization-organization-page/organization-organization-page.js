(() => {
  const A = window.EllifoAdmin;
  const ui = A.workspace('School Profile', 'View and manage your school information.');
  if (!ui) return;

  ui.heading.remove();
  ui.panel.classList.add('organization-profile-page');

  let organization;

  function act(action) {
    return action().catch(error => ui.notify(error.message, true));
  }

  function display(value) {
    return value == null || String(value).trim() === '' ? 'Not provided' : String(value);
  }

  function formatDate(value) {
    if (!value) return 'Not provided';
    const date = new Date(value);
    return Number.isNaN(date.getTime())
      ? display(value)
      : new Intl.DateTimeFormat(undefined, { year: 'numeric', month: 'long', day: 'numeric' }).format(date);
  }

  function profileCard(title, subtitle, rows, className = '') {
    const card = A.el('section', null, `organization-profile-card ${className}`.trim());
    const header = A.el('div', null, 'organization-profile-card-header');
    header.append(A.el('h3', title), A.el('p', subtitle, 'organization-profile-muted'));
    card.append(header);

    const details = A.el('dl', null, 'organization-profile-details');
    rows.forEach(([label, value]) => {
      const item = A.el('div', null, 'organization-profile-detail');
      item.append(A.el('dt', label), A.el('dd', display(value)));
      details.append(item);
    });
    card.append(details);
    return card;
  }

  function assetCard(title, url, endpoint) {
    const card = A.el('section', null, 'organization-profile-asset');
    const preview = A.el('div', null, 'organization-profile-asset-preview');
    if (url) {
      const image = A.el('img');
      image.src = url;
      image.alt = title;
      preview.append(image);
    } else {
      preview.append(A.el('span', title === 'School logo' ? 'S' : 'STAMP', 'organization-profile-asset-placeholder'));
    }

    const content = A.el('div', null, 'organization-profile-asset-content');
    content.append(A.el('h4', title), A.el('p', url ? 'Current image' : 'No image uploaded', 'organization-profile-muted'));
    const field = A.field('Upload replacement', 'asset', '', 'file');
    const input = field.querySelector('input');
    input.accept = 'image/png,image/jpeg,image/webp';
    content.append(field);
    input.addEventListener('change', () => {
      const file = input.files?.[0];
      if (!file) return;
      input.disabled = true;
      void act(async () => {
        const body = new FormData();
        body.append('file', file);
        await A.request(endpoint, { method: 'POST', body });
        ui.notify(`${title} updated.`);
        await load();
      });
    });
    card.append(preview, content);
    return card;
  }

  function assetsCard() {
    const card = A.el('section', null, 'organization-profile-card');
    const header = A.el('div', null, 'organization-profile-card-header');
    header.append(A.el('h3', 'School branding'), A.el('p', 'Your logo and stamp appear on school documents.', 'organization-profile-muted'));
    const assets = A.el('div', null, 'organization-profile-assets');
    assets.append(
      assetCard('School logo', organization.logo_url, '/organizations/upload-logo'),
      assetCard('School stamp', organization.stamp_url, '/organizations/upload-stamp')
    );
    card.append(header, assets);
    return card;
  }

  function academicYearCard() {
    const card = profileCard('Academic year', 'Academic years and dates are managed separately.', [
      ['Current academic year ID', organization.current_academic_year_id ?? 'Not configured'],
      ['Subscription status', organization.subscription_status ?? 'Not provided'],
      ['Account status', organization.is_active === false ? 'Inactive' : 'Active']
    ]);
    const link = A.el('a', 'Manage academic years', 'btn secondary-button organization-profile-year-link');
    link.href = '/organization/academic-year';
    card.append(link);
    return card;
  }

  function openEdit() {
    const fields = [
      ['name', 'School name', 'text', true],
      ['organization_type', 'School type', 'text'],
      ['email', 'Email', 'email'],
      ['phone', 'Phone', 'tel'],
      ['website', 'Website', 'url'],
      ['address', 'Address', 'text'],
      ['city', 'City', 'text'],
      ['state', 'State / Province', 'text'],
      ['country', 'Country', 'text'],
      ['postal_code', 'Postal code', 'text'],
      ['udise_code', 'UDISE code', 'text'],
      ['affiliation_number', 'Affiliation number', 'text'],
      ['gst_number', 'GST number', 'text'],
      ['pan_number', 'PAN number', 'text'],
      ['description', 'About the school', 'textarea']
    ];
    const form = A.el('div', null, 'admin-grid');
    fields.forEach(([key, label, type, required]) => {
      const node = A.field(label, key, organization[key] ?? '', type);
      if (required) node.querySelector('input,textarea').required = true;
      if (key === 'description') node.classList.add('admin-wide');
      form.append(node);
    });
    A.dialog('Edit School Profile', form, async dialogForm => {
      const body = Object.fromEntries(new FormData(dialogForm));
      await A.request('/organizations/update', { method: 'POST', body: JSON.stringify(body) });
      ui.notify('School profile saved.');
      await load();
    });
  }

  function render() {
    ui.content.replaceChildren();

    const hero = A.el('section', null, 'organization-profile-hero');
    const logo = A.el('div', null, 'organization-profile-hero-logo');
    if (organization.logo_url) {
      const image = A.el('img');
      image.src = organization.logo_url;
      image.alt = `${organization.name} logo`;
      logo.append(image);
    } else {
      const initial = (organization.name || 'S').trim().charAt(0).toUpperCase();
      logo.append(A.el('span', initial, 'organization-profile-hero-initial'));
    }

    const summary = A.el('div', null, 'organization-profile-hero-summary');
    summary.append(
      A.el('p', 'SCHOOL PROFILE', 'organization-profile-eyebrow'),
      A.el('h2', display(organization.name)),
      A.el('p', [organization.organization_type, organization.city, organization.state].filter(Boolean).join(' · ') || 'School details and contact information', 'organization-profile-muted')
    );
    const status = A.el('span', organization.is_active === false ? 'Inactive' : 'Active', `organization-profile-status${organization.is_active === false ? ' is-inactive' : ''}`);
    const edit = A.button('Edit Profile', openEdit, true);
    edit.classList.add('organization-profile-edit');
    hero.append(logo, summary, status, edit);

    const layout = A.el('div', null, 'organization-profile-layout');
    const main = A.el('div', null, 'organization-profile-main');
    main.append(
      profileCard('Basic information', 'School identity and primary contacts.', [
        ['School name', organization.name],
        ['School code', organization.slug],
        ['School type', organization.organization_type],
        ['Email', organization.email],
        ['Phone', organization.phone],
        ['Website', organization.website],
        ['Registration date', formatDate(organization.created_at)]
      ]),
      profileCard('Address and location', 'Where your school is located.', [
        ['Address', organization.address],
        ['City', organization.city],
        ['State / Province', organization.state],
        ['Country', organization.country],
        ['Postal code', organization.postal_code]
      ]),
      profileCard('School identifiers', 'Registration and affiliation details.', [
        ['UDISE code', organization.udise_code],
        ['Affiliation number', organization.affiliation_number],
        ['GST number', organization.gst_number],
        ['PAN number', organization.pan_number]
      ])
    );

    const side = A.el('aside', null, 'organization-profile-side');
    side.append(assetsCard(), academicYearCard());
    if (organization.description) {
      main.append(profileCard('About the school', 'A short description of your institution.', [
        ['Description', organization.description]
      ], 'organization-profile-description'));
    }

    layout.append(main, side);
    ui.content.append(hero, layout);
  }

  async function load() {
    const data = await A.request('/organizations/list');
    if (!data || typeof data !== 'object' || Array.isArray(data)) {
      throw new Error('The school profile could not be loaded.');
    }
    organization = data;
    render();
  }

  void act(load);
})();
