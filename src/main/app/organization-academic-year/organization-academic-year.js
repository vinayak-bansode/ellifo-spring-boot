(() => {
  const A = window.EllifoAdmin;
  const ui = A.workspace('Academic years', 'Manage school years and their student transitions.');
  if (!ui) return;

  let years = [];
  let query = '';
  let status = '';
  let loading = false;

  const act = async action => {
    try {
      await action();
    } catch (error) {
      ui.notify(error.message, true);
    }
  };

  const icon = name => {
    const node = A.el('i', null, `iconsax icon-${name}`);
    node.setAttribute('aria-hidden', 'true');
    return node;
  };

  const yearName = year => year.name || `${year.start_date || ''} – ${year.end_date || ''}`;

  const yearStatus = year => String(year.status || (year.is_current ? 'Active' : 'Upcoming')).toLowerCase();

  const displayStatus = year => yearStatus(year).replace(/^./, letter => letter.toUpperCase());

  const dateLabel = value => {
    if (!value) return 'Date not set';
    const date = new Date(String(value).length === 10 ? `${value}T00:00:00` : value);
    if (Number.isNaN(date.valueOf())) return String(value);
    return new Intl.DateTimeFormat('en-IN', {
      day: 'numeric',
      month: 'short',
      year: 'numeric'
    }).format(date);
  };

  function actionButton(permission, iconName, label, callback) {
    const button = permission
      ? A.permissionButton(permission, label, callback)
      : A.button(label, callback);
    button.classList.add('academic-year-action');
    button.replaceChildren(icon(iconName));
    button.setAttribute('aria-label', label);
    button.title = label;
    return button;
  }

  function edit(year = null) {
    const grid = A.el('div', null, 'admin-grid academic-year-form');
    const nameField = A.field('Academic year name (YYYY-YYYY)', 'name', year?.name || '', 'text', true);
    nameField.querySelector('input').placeholder = '2026-2027';
    const startField = A.field('Start date', 'start_date', year?.start_date || '', 'date', true);
    const endField = A.field('End date', 'end_date', year?.end_date || '', 'date', true);
    const currentField = A.field('Set as current academic year', 'is_current', Boolean(year?.is_current), 'checkbox');
    currentField.classList.add('academic-year-current-field');
    grid.append(nameField, startField, endField, currentField);

    const modal = A.dialog(year ? 'Edit academic year' : 'Add academic year', grid, async form => {
      const values = Object.fromEntries(new FormData(form));
      if (!/^\d{4}-\d{4}$/.test(String(values.name || ''))) {
        throw new Error('Enter the year name in YYYY-YYYY format.');
      }
      if (values.end_date <= values.start_date) {
        throw new Error('End date must be after the start date.');
      }

      const payload = {
        name: values.name.trim(),
        start_date: values.start_date,
        end_date: values.end_date,
        is_current: form.elements.is_current.checked,
        extra_data: year?.extra_data || {}
      };
      await A.request(year ? `/academic-years/${year.id}` : '/academic-years/create', {
        method: year ? 'PUT' : 'POST',
        body: JSON.stringify(payload)
      });
      await load();
      ui.notify(year ? 'Academic year updated.' : 'Academic year created.');
    });

    window.EllifoPermissions.guard(
      modal.querySelector('button[type="submit"]'),
      year ? 'EDIT_ACADEMIC_YEAR' : 'ADD_ACADEMIC_YEAR'
    );
  }

  async function showStatistics(year) {
    const stats = await A.request(`/academic-years/${year.id}/stats`);
    A.details(`${yearName(year)} · Overview`, {
      academic_year: stats.academic_year || yearName(year),
      period: stats.periods || {
        start: dateLabel(year.start_date),
        end: dateLabel(year.end_date)
      },
      counts: stats.counts || {},
      financials: stats.financials || {}
    });
  }

  async function setCurrent(year) {
    if (!window.confirm(`Set ${yearName(year)} as the current academic year? School data will use this year.`)) return;
    await A.request(`/academic-years/${year.id}/set-current`, { method: 'PUT' });
    await load();
    ui.notify(`${yearName(year)} is now the current academic year.`);
  }

  async function remove(year) {
    if (year.is_current) return;
    if (!window.confirm(`Delete ${yearName(year)}?`)) return;
    await A.request(`/academic-years/${year.id}`, { method: 'DELETE' });
    await load();
    ui.notify('Academic year deleted.');
  }

  function renderToolbar() {
    const toolbar = A.el('div', null, 'academic-years-toolbar');
    const title = A.el('div', null, 'academic-years-chip');
    title.append(icon('calendar-1-copy'), A.el('span', 'Academic years'));
    title.append(A.el('span', String(years.length), 'academic-years-count'));

    const search = A.field('', 'academic-year-search', query, 'search');
    search.querySelector('span').classList.add('sr-only');
    const searchInput = search.querySelector('input');
    searchInput.placeholder = 'Search by year...';
    searchInput.setAttribute('aria-label', 'Search academic years');
    searchInput.addEventListener('input', event => {
      query = event.target.value;
      renderList();
    });

    const filter = A.select('Status', [
      ['', 'All statuses'],
      ['Active', 'Active'],
      ['Upcoming', 'Upcoming'],
      ['Completed', 'Completed'],
      ['Closed', 'Closed']
    ], status);
    filter.host.classList.add('academic-years-filter');
    filter.host.querySelector('span').classList.add('sr-only');
    filter.input.setAttribute('aria-label', 'Filter academic years by status');
    filter.input.addEventListener('change', () => {
      status = filter.input.value;
      renderList();
    });

    const migration = A.button('Migration', () => {
      window.location.href = '/organization/migration';
    });
    migration.classList.add('academic-years-migration');
    migration.prepend(icon('arrow-right-copy'));

    const add = A.permissionButton('ADD_ACADEMIC_YEAR', 'Add year', () => edit(), true);
    add.classList.add('academic-years-add');
    add.prepend(icon('add-copy'));

    toolbar.append(title, search, filter.host, migration, add);
    return toolbar;
  }

  function renderCurrentYear(year) {
    const banner = A.el('section', null, 'academic-current-banner');
    const calendar = A.el('span', null, 'academic-current-icon');
    calendar.append(icon('calendar-1-copy'));
    const copy = A.el('div', null, 'academic-current-copy');
    copy.append(
      A.el('span', 'CURRENT ACADEMIC YEAR', 'academic-current-label'),
      A.el('strong', yearName(year)),
      A.el('small', `${dateLabel(year.start_date)} – ${dateLabel(year.end_date)}`)
    );
    banner.append(calendar, copy, A.el('span', 'Active', 'academic-current-badge'));
    return banner;
  }

  function renderEmptyState(host, hasYears) {
    const empty = A.el('div', null, 'academic-years-empty');
    const emptyIcon = A.el('span', null, 'academic-years-empty-icon');
    emptyIcon.append(icon('calendar-1-copy'));
    empty.append(
      emptyIcon,
      A.el('h3', hasYears ? 'No matching academic years' : 'No academic years yet'),
      A.el('p', hasYears
        ? 'Try another search or clear the status filter.'
        : 'Create an academic year to start organizing your school data.')
    );

    if (hasYears) {
      const clear = A.button('Clear filters', () => {
        query = '';
        status = '';
        render();
      });
      clear.classList.add('secondary-button');
      empty.append(clear);
    } else {
      const add = A.permissionButton('ADD_ACADEMIC_YEAR', 'Add your first year', () => edit(), true);
      add.classList.add('primary-button');
      add.prepend(icon('add-copy'));
      empty.append(add);
    }
    host.append(empty);
  }

  function renderYearCard(year) {
    const current = Boolean(year.is_current);
    const state = yearStatus(year);
    const card = A.el('article', null, `academic-year-card${current ? ' current' : ''}`);

    const calendar = A.el('span', null, `academic-year-icon${current ? ' active' : ''}`);
    calendar.append(icon('calendar-1-copy'));

    const copy = A.el('div', null, 'academic-year-copy');
    const title = A.el('div', null, 'academic-year-title');
    title.append(
      A.el('strong', yearName(year)),
      A.el('span', displayStatus(year), `academic-year-status ${state}`)
    );
    const period = A.el('span', null, 'academic-year-period');
    period.append(icon('calendar-1-copy'), A.el('span', `${dateLabel(year.start_date)} – ${dateLabel(year.end_date)}`));
    copy.append(title, period);

    const actions = A.el('div', null, 'academic-year-actions');
    if (!current && state !== 'closed') {
      actions.append(actionButton('EDIT_ACADEMIC_YEAR', 'calendar-1-copy', 'Set as current', () => act(() => setCurrent(year))));
    }
    actions.append(actionButton('EDIT_ACADEMIC_YEAR', 'edit-copy', 'Edit year', () => edit(year)));
    if (!current) {
      actions.append(actionButton('DELETE_ACADEMIC_YEAR', 'trash-copy', 'Delete year', () => act(() => remove(year))));
    }
    actions.append(actionButton(null, 'arrow-right-copy', 'View year overview', () => act(() => showStatistics(year))));

    card.append(calendar, copy, actions);
    return card;
  }

  function renderList() {
    const host = ui.content.querySelector('[data-academic-year-list]');
    if (!host) return;
    host.replaceChildren();

    if (loading) {
      host.append(A.el('p', 'Loading academic years…', 'admin-empty academic-years-loading'));
      return;
    }

    const filtered = years.filter(year =>
      (!status || yearStatus(year) === status.toLowerCase())
      && yearName(year).toLowerCase().includes(query.trim().toLowerCase())
    );
    if (!filtered.length) {
      renderEmptyState(host, years.length > 0);
      return;
    }

    filtered.forEach(year => host.append(renderYearCard(year)));
  }

  function render() {
    ui.content.replaceChildren();
    const toolbar = renderToolbar();
    const current = years.find(year => Boolean(year.is_current));
    const list = A.el('div', null, 'academic-year-list');
    list.dataset.academicYearList = '';

    ui.content.append(toolbar);
    if (current) ui.content.append(renderCurrentYear(current));
    ui.content.append(list);
    renderList();
  }

  async function load() {
    loading = true;
    render();
    try {
      const rows = await A.request('/academic-years/list');
      if (!Array.isArray(rows)) {
        throw new Error('Academic years could not be loaded.');
      }
      years = rows;
    } finally {
      loading = false;
      render();
    }
  }

  ui.panel.classList.add('academic-years-page');
  ui.heading.remove();
  void act(load);
})();
