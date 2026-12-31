/* Group real DOM nodes (rather than only changing CSS order), preserving each
   control's event listeners, field names, values, and keyboard navigation. */
(() => {
  // One calendar for every native date field, including dynamically added forms.
  let activeDateInput = null;
  let calendarMonth;
  let calendarYear;
  const calendar = document.createElement('div');
  calendar.className = 'ellifo-date-calendar';
  calendar.hidden = true;
  calendar.setAttribute('role', 'dialog');
  calendar.setAttribute('aria-label', 'Choose date');
  const dateKey = (date) => `${String(date.getFullYear()).padStart(4, '0')}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;
  const parseDate = (value) => {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(value || '')) return null;
    const [year, month, day] = value.split('-').map(Number);
    const date = new Date(2000, month - 1, day, 12);
    date.setFullYear(year);
    return Number.isNaN(date.getTime()) ? null : date;
  };
  const allowedDate = (value) => (!activeDateInput.min || value >= activeDateInput.min)
    && (!activeDateInput.max || value <= activeDateInput.max);
  const closeCalendar = (restoreFocus = false) => {
    const input = activeDateInput;
    calendar.hidden = true;
    if (input) input.setAttribute('aria-expanded', 'false');
    activeDateInput = null;
    if (restoreFocus && input?.isConnected) input.focus();
  };
  const chooseDate = (value) => {
    if (!activeDateInput || activeDateInput.matches(':disabled') || activeDateInput.readOnly) return closeCalendar();
    if (value && !allowedDate(value)) return;
    const input = activeDateInput;
    const changed = input.value !== value;
    input.value = value;
    closeCalendar(true);
    if (changed) {
      input.dispatchEvent(new Event('input', { bubbles: true }));
      input.dispatchEvent(new Event('change', { bubbles: true }));
    }
  };
  const positionCalendar = () => {
    if (!activeDateInput?.isConnected) return closeCalendar();
    const rect = activeDateInput.getBoundingClientRect();
    const width = calendar.offsetWidth, height = calendar.offsetHeight;
    calendar.style.left = `${Math.max(8, Math.min(rect.left, window.innerWidth - width - 8))}px`;
    const below = rect.bottom + 6;
    calendar.style.top = `${Math.max(8, Math.min(below + height <= window.innerHeight ? below : rect.top - height - 6, window.innerHeight - height - 8))}px`;
  };
  const renderCalendar = () => {
    calendar.replaceChildren();
    const button = (text, label, handler) => {
      const node = document.createElement('button');
      node.type = 'button'; node.textContent = text;
      node.setAttribute('aria-label', label); node.addEventListener('click', handler);
      return node;
    };
    const header = document.createElement('div'); header.className = 'ellifo-date-header';
    const moveMonth = (delta) => {
      const date = new Date(calendarYear, calendarMonth + delta, 1, 12);
      calendarMonth = date.getMonth(); calendarYear = date.getFullYear(); renderCalendar();
    };
    const month = document.createElement('select'); month.dataset.nativeDropdown = 'true'; month.setAttribute('aria-label', 'Month');
    for (let i = 0; i < 12; i++) month.add(new Option(new Date(2000, i, 1).toLocaleString(undefined, { month: 'long' }), i));
    month.value = calendarMonth;
    month.addEventListener('change', () => { calendarMonth = Number(month.value); renderCalendar(); });
    const year = document.createElement('input'); year.type = 'number'; year.min = '1'; year.max = '9999'; year.value = calendarYear;
    year.setAttribute('aria-label', 'Year');
    year.addEventListener('change', () => { if (year.checkValidity() && year.value) { calendarYear = Number(year.value); renderCalendar(); } });
    header.append(button('‹', 'Previous month', () => moveMonth(-1)), month, year, button('›', 'Next month', () => moveMonth(1)));
    calendar.append(header);
    const grid = document.createElement('div'); grid.className = 'ellifo-date-grid';
    ['Su', 'Mo', 'Tu', 'We', 'Th', 'Fr', 'Sa'].forEach((day) => {
      const label = document.createElement('span'); label.textContent = day; label.className = 'ellifo-date-weekday'; grid.append(label);
    });
    const first = new Date(2000, calendarMonth, 1, 12); first.setFullYear(calendarYear);
    const today = dateKey(new Date());
    for (let i = 0; i < 42; i++) {
      const date = new Date(first); date.setDate(1 - first.getDay() + i);
      const value = dateKey(date);
      const day = button(String(date.getDate()), date.toLocaleDateString(undefined, { dateStyle: 'full' }), () => chooseDate(value));
      day.classList.toggle('outside-month', date.getMonth() !== calendarMonth);
      day.classList.toggle('selected', value === activeDateInput.value);
      if (value === today) day.setAttribute('aria-current', 'date');
      day.disabled = !allowedDate(value);
      grid.append(day);
    }
    calendar.append(grid);
    const footer = document.createElement('div'); footer.className = 'ellifo-date-footer';
    const todayButton = button('Today', 'Select today', () => chooseDate(today)); todayButton.disabled = !allowedDate(today);
    footer.append(button('Clear', 'Clear date', () => chooseDate('')), todayButton, button('Close', 'Close calendar', () => closeCalendar(true)));
    calendar.append(footer);
    positionCalendar();
  };
  const openCalendar = (input) => {
    if (input.matches(':disabled') || input.readOnly) return;
    if (activeDateInput && activeDateInput !== input) closeCalendar();
    activeDateInput = input;
    const date = parseDate(input.value) || parseDate(input.min) || new Date();
    calendarMonth = date.getMonth(); calendarYear = date.getFullYear();
    // A calendar inside a modal must share its top layer.
    (input.closest('dialog[open]') || document.body).append(calendar);
    calendar.hidden = false;
    input.setAttribute('aria-haspopup', 'dialog'); input.setAttribute('aria-expanded', 'true');
    renderCalendar();
  };
  document.addEventListener('click', (event) => {
    const input = event.target;
    if (input instanceof HTMLInputElement && input.type === 'date') {
      event.preventDefault(); openCalendar(input);
    } else if (!calendar.contains(input)) closeCalendar();
  }, true);
  document.addEventListener('keydown', (event) => {
    if (event.key === 'Escape' && activeDateInput) {
      event.preventDefault(); event.stopPropagation(); closeCalendar(true);
    } else if (event.target instanceof HTMLInputElement && event.target.type === 'date'
        && (event.key === ' ' || (event.altKey && event.key === 'ArrowDown'))) {
      event.preventDefault(); openCalendar(event.target); calendar.querySelector('select').focus();
    }
  }, true);
  document.addEventListener('focusin', (event) => {
    if (activeDateInput && event.target !== activeDateInput && !calendar.contains(event.target)) closeCalendar();
  });
  document.addEventListener('close', () => closeCalendar(), true);
  window.addEventListener('resize', () => { if (activeDateInput) positionCalendar(); });
  document.addEventListener('scroll', () => { if (activeDateInput) positionCalendar(); }, true);

  let academicOptionsRequest;
  const academicRows = (value) => {
    if (Array.isArray(value)) return value;
    if (!value || typeof value !== 'object') return [];
    for (const key of ['data', 'items', 'content', 'results', 'records', 'rows']) {
      if (value[key]) { const found = academicRows(value[key]); if (found.length) return found; }
    }
    return [];
  };
  const academicRequest = async (path) => {
    const response = await fetch(`/api${path}`, { credentials: 'same-origin', headers: { Accept: 'application/json' } });
    const payload = await response.json();
    if (!response.ok || payload.success === false) throw new Error(payload.message || 'Unable to load selection options. Please try again.');
    return academicRows(payload);
  };
  const loadAcademicOptions = () => {
    if (!academicOptionsRequest) academicOptionsRequest = Promise.all([
      academicRequest('/standards/list'), academicRequest('/subjects/list'),
    ]).then(([classes, subjects]) => ({ classes, subjects })).catch((error) => { academicOptionsRequest = null; throw error; });
    return academicOptionsRequest;
  };
  const className = (item) => item.display_name || item.displayName || [item.class_name || item.className || item.name, item.section, item.stream].filter(Boolean).join(' · ') || 'Unnamed class';
  const fillAcademicSelect = (select, items, placeholder, selected, label) => {
    select.replaceChildren(new Option(placeholder, ''), ...items.map((item) => new Option(label(item), String(item.id))));
    select.value = items.some((item) => String(item.id) === String(selected)) ? String(selected) : '';
  };
  window.EllifoAcademicSelections = {
    async prepare(form, record = {}) {
      const classSelect = form.querySelector('[data-academic-class]');
      const subjectSelect = form.querySelector('[data-academic-subject]');
      if (!classSelect) return;
      classSelect.disabled = true; subjectSelect.disabled = true;
      const { classes, subjects } = await loadAcademicOptions();
      fillAcademicSelect(classSelect, classes, classes.length ? 'Select class' : 'No classes available', record.standard_id ?? record.standardId, className);
      const fillSubjects = (selected = '') => {
        const options = subjects.filter((item) => String(item.standard_id ?? item.standardId) === classSelect.value && item.is_active !== false);
        fillAcademicSelect(subjectSelect, options, !classSelect.value ? 'Select a class first' : options.length ? 'Select subject' : 'No subjects available for this class', selected, (item) => item.name || item.subject_name || 'Unnamed subject');
        // Leave an empty required select enabled so validation prevents saving.
        subjectSelect.disabled = !classSelect.value;
      };
      classSelect.disabled = false;
      fillSubjects(record.subject_id ?? record.subjectId);
      classSelect.onchange = () => fillSubjects();

    },
    async chooseClass() {
      const classes = await academicRequest('/standards/list');
      if (!classes.length) throw new Error('No classes available. Add a class first.');
      return new Promise((resolve) => {
        const dialog = document.createElement('dialog'); dialog.className = 'module-dialog';
        const form = document.createElement('form'); form.method = 'dialog';
        const heading = document.createElement('h2'); heading.textContent = 'Select class';
        const label = document.createElement('label'); label.className = 'module-form-field'; label.append('Class');
        const select = document.createElement('select'); select.required = true; select.setAttribute('aria-label', 'Class');
        fillAcademicSelect(select, classes, 'Select class', '', className); label.append(select);
        const fields = document.createElement('div'); fields.className = 'module-dialog-fields'; fields.append(label);
        const header = document.createElement('header'); header.append(heading);
        const footer = document.createElement('footer');
        const cancel = document.createElement('button'); cancel.type = 'button'; cancel.className = 'secondary-button'; cancel.textContent = 'Cancel'; cancel.onclick = () => dialog.close();
        const confirm = document.createElement('button'); confirm.type = 'submit'; confirm.className = 'primary-button'; confirm.textContent = 'Continue';
        footer.append(cancel, confirm); form.append(header, fields, footer); dialog.append(form); document.body.append(dialog);
        form.addEventListener('submit', (event) => { event.preventDefault(); if (form.reportValidity()) dialog.close(select.value); });
        dialog.addEventListener('close', () => { resolve(dialog.returnValue || null); dialog.remove(); }, { once: true });
        dialog.showModal();
      });
    },
  };

  // Sidebar transitions and hidden views resize containers without a window
  // resize. FullCalendar must measure its columns again after those changes.
  window.EllifoCalendarLayout = {
    observe(calendar, element) {
      if (typeof ResizeObserver !== 'function' || !element) return;
      let previousWidth = -1;
      let frame = null;
      const observer = new ResizeObserver(([entry]) => {
        const width = entry.contentRect.width;
        if (Math.abs(width - previousWidth) < 1) return;
        previousWidth = width;
        if (frame !== null) cancelAnimationFrame(frame);
        if (width <= 0) { frame = null; return; }
        frame = requestAnimationFrame(() => {
          frame = null;
          if (!element.isConnected) { observer.disconnect(); return; }
          calendar.updateSize();
        });
      });
      observer.observe(element);
      window.addEventListener('pagehide', () => {
        observer.disconnect();
        if (frame !== null) cancelAnimationFrame(frame);
      }, { once: true });
    },
  };

  const searchSelector = 'input[type="search"],input[placeholder^="Search"],input[placeholder^="search"]';
  const searchParents = '.enrollment-search,.product-search,.module-search,.flutter-search-container,.calendar-search,.holidays-search,.document-search,.attendance-search,.exam-results-search,.homework-detail-search,.enrollment-config-search,.syllabus-mapping-search,.skill-eval-search,.ellifo-dropdown-search-wrap';
  const prepareSearch = (input) => {
    if (input.closest('.ui-search-field')) return;
    let wrapper = input.parentElement;
    if (!wrapper.matches(searchParents)) {
      wrapper = document.createElement('span');
      input.before(wrapper);
      wrapper.append(input);
    }
    wrapper.classList.add('ui-search-field');
  };
  const toolbarSelector = '.module-toolbar,.subject-toolbar-row,.roster-tools,.toolbar-search-filter-row,.leave-toolbar-row,.calendar-toolbar,.study-material-toolbar,.holidays-toolbar,.online-test-toolbar';
  const movePageSizes = () => {
    if (!window.document) return;
    document.querySelectorAll('.module-page-size,.student-page-size-label,.enrollment-page-size').forEach((field) => {
      if (field.closest('.module-pagination,.student-pagination')) return;
      let container = field.parentElement;
      while (container && container !== document.body) {
        const footer = container.querySelector('.module-pagination,.student-pagination');
        if (footer) { footer.prepend(field); break; }
        container = container.parentElement;
      }
    });
  };
  const normalize = (toolbar) => {
    const search = [...toolbar.children].find((child) => child.matches('.module-search,.ui-search-field'));
    if (!search) return;
    toolbar.classList.add('ui-standard-toolbar');
    let controls = [...toolbar.children].find((child) => child.matches('.toolbar-controls,.enrollment-toolbar-controls'));
    if (!controls) {
      controls = document.createElement('div');
      controls.className = 'toolbar-controls';
      toolbar.append(controls);
    }
    controls.classList.add('toolbar-controls');
    if (toolbar.firstElementChild !== search) toolbar.prepend(search);
    [...toolbar.children].forEach((child) => {
      if (child !== search && child !== controls) controls.append(child);
    });
  };
  document.querySelectorAll(searchSelector).forEach(prepareSearch);
  document.querySelectorAll(toolbarSelector).forEach(normalize);
  movePageSizes();
  // Enquiries and Admissions build their toolbars after their page script loads.
  new MutationObserver((changes) => {
    const toolbars = new Set();
    changes.forEach(({ target, addedNodes }) => {
      if (target instanceof Element && target.matches(toolbarSelector)) toolbars.add(target);
      addedNodes.forEach((node) => {
        if (!(node instanceof Element)) return;
        if (node.matches(searchSelector)) prepareSearch(node);
        node.querySelectorAll(searchSelector).forEach(prepareSearch);
        if (node.matches(toolbarSelector)) toolbars.add(node);
        node.querySelectorAll(toolbarSelector).forEach((toolbar) => toolbars.add(toolbar));
      });
    });
    toolbars.forEach(normalize);
    movePageSizes();
  }).observe(document.body, { childList: true, subtree: true });
})();

/* Leading action icons are shared by static menus and menus built after loading. */
(() => {
  const menus = '.class-menu,.class-subject-menu,.subject-action-popover,.assessment-menu-panel,.enrollment-row-menu,.student-row-menu,.student-action-menu,.student-row-popover,.syllabus-popover,.settings-nav,.fee-structure-menu,.calendar-more-popover,.profile-logout,[role="menu"]';
  const paths = {
    download: '<path d="M12 3v12m-4-4 4 4 4-4M4 16v4h16v-4"/>',
    upload: '<path d="M12 16V4m-4 4 4-4 4 4M4 16v4h16v-4"/>',
    edit: '<path d="m15 4 5 5M4 20l4-1L20 7a2 2 0 0 0-5-5L3 15l-1 5Z"/>',
    delete: '<path d="M3 6h18M9 6V3h6v3M5 6l1 15h12l1-15M10 10v7m4-7v7"/>',
    people: '<circle cx="9" cy="7" r="3"/><path d="M3 21v-3a6 6 0 0 1 12 0v3M17 4a3 3 0 0 1 0 6m2 11v-3a6 6 0 0 0-3-5"/>',
    book: '<path d="M12 5c-3-2-6-2-10-1v15c4-1 7-1 10 1 3-2 6-2 10-1V4c-4-1-7-1-10 1Zm0 0v15"/>',
    copy: '<rect x="8" y="8" width="13" height="13" rx="2"/><path d="M16 8V3H3v13h5"/>',
    share: '<circle cx="18" cy="4" r="3"/><circle cx="5" cy="12" r="3"/><circle cx="18" cy="20" r="3"/><path d="m8 10 7-4M8 14l7 4"/>',
    chart: '<path d="M4 3v18h17M8 17v-5m5 5V7m5 10V3"/>',
    view: '<path d="M2 12s4-7 10-7 10 7 10 7-4 7-10 7-10-7-10-7Z"/><circle cx="12" cy="12" r="3"/>',
    lock: '<rect x="4" y="10" width="16" height="11" rx="2"/><path d="M8 10V6a4 4 0 0 1 8 0v4m-4 5v2"/>',
    unlock: '<rect x="4" y="10" width="16" height="11" rx="2"/><path d="M8 10V6a4 4 0 0 1 8 0m-4 9v2"/>',
    print: '<path d="M6 9V3h12v6M6 17H3V9h18v8h-3M6 14h12v7H6Z"/><path d="M17 11h1"/>',
    check: '<circle cx="12" cy="12" r="9"/><path d="m7 12 3 3 7-7"/>',
    close: '<circle cx="12" cy="12" r="9"/><path d="m8 8 8 8m0-8-8 8"/>',
    refresh: '<path d="M20 7V2m0 5h-5M4 17v5m0-5h5M4 9a8 8 0 0 1 14-5l2 3M4 17l2 3a8 8 0 0 0 14-5"/>',
    settings: '<path d="M4 6h16M4 12h16M4 18h16"/><circle cx="8" cy="6" r="2"/><circle cx="16" cy="12" r="2"/><circle cx="10" cy="18" r="2"/>',
    link: '<path d="m9 15 6-6M8 17l-2 2a4 4 0 0 1-5-5l5-5a4 4 0 0 1 5 0m2-2 2-2a4 4 0 0 1 5 5l-5 5a4 4 0 0 1-5 0"/>',
    calendar: '<rect x="3" y="5" width="18" height="16" rx="2"/><path d="M7 3v4m10-4v4M3 11h18M8 15h2m4 0h2"/>',
    up: '<path d="M12 20V4m-6 6 6-6 6 6"/>',
    down: '<path d="M12 4v16m-6-6 6 6 6-6"/>',
    arrow: '<path d="M4 12h16m-6-6 6 6-6 6"/>',
  };
  function iconFor(label) {
    if (/unpublish|reject|cancel|deactivat|disable|close test/.test(label)) return 'close';
    if (/unlock/.test(label)) return 'unlock';
    if (/lock|password/.test(label)) return 'lock';
    if (/move up/.test(label)) return 'up';
    if (/move down/.test(label)) return 'down';
    if (/delete|remove|archive/.test(label)) return 'delete';
    if (/download|export/.test(label)) return 'download';
    if (/upload|import/.test(label)) return 'upload';
    if (/duplicate|copy/.test(label)) return 'copy';
    if (/edit|rename/.test(label)) return 'edit';
    if (/result|report|analytics/.test(label)) return 'chart';
    if (/view|preview|detail/.test(label)) return 'view';
    if (/share/.test(label)) return 'share';
    if (/teacher|student|assign|member|enrol/.test(label)) return 'people';
    if (/subject|syllabus/.test(label)) return 'book';
    if (/publish|approve|activate|enable|complete/.test(label)) return 'check';
    if (/print/.test(label)) return 'print';
    if (/refresh|regenerate|retry/.test(label)) return 'refresh';
    if (/status|setting|configur|manage/.test(label)) return 'settings';
    if (/link/.test(label)) return 'link';
    if (/schedule|calendar|timetable/.test(label)) return 'calendar';
    return 'arrow';
  }
  function enhance(action) {
    if (!action.matches('button,a,[role="menuitem"]') || !action.closest(menus) || !action.textContent.trim()) return;
    action.classList.add('ui-menu-action');
    if (action.querySelector('svg,i.iconsax,img,.ui-menu-icon')) return;
    const icon = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
    icon.classList.add('ui-menu-icon');
    icon.setAttribute('viewBox', '0 0 24 24'); icon.setAttribute('fill', 'none');
    icon.setAttribute('stroke', 'currentColor'); icon.setAttribute('stroke-width', '1.7');
    icon.setAttribute('stroke-linecap', 'round'); icon.setAttribute('stroke-linejoin', 'round');
    icon.setAttribute('aria-hidden', 'true'); icon.setAttribute('focusable', 'false');
    icon.innerHTML = paths[iconFor(action.textContent.trim().toLowerCase())];
    action.prepend(icon);
  }
  function scan(root) {
    if (!(root instanceof Element)) return;
    enhance(root);
    if (root.matches(menus) || root.closest(menus)) root.querySelectorAll('button,a,[role="menuitem"]').forEach(enhance);
    else root.querySelectorAll(menus).forEach(menu => menu.querySelectorAll('button,a,[role="menuitem"]').forEach(enhance));
  }
  scan(document.body);
  new MutationObserver(changes => {
    const roots = new Set();
    changes.forEach(change => {
      if (change.target instanceof Element && change.target.closest(menus)) roots.add(change.target);
      change.addedNodes.forEach(node => { if (node instanceof Element && !node.closest('.ui-menu-icon')) roots.add(node); });
    });
    roots.forEach(scan);
  }).observe(document.body, { childList: true, subtree: true });
})();
