(() => {
  const root = document.querySelector('[data-api-path]');
  if (!root) return;

  const $ = (selector, scope = root) => scope.querySelector(selector);
  const loading = $('[data-module-loading]');
  const empty = $('[data-module-empty]');
  const emptyTitle = $('[data-module-empty-title]');
  const emptyCopy = $('[data-module-empty-copy]');
  const dataView = $('[data-module-data-view]');
  const wrap = $('[data-module-table-wrap]');
  const head = $('[data-module-head]');
  const body = $('[data-module-body]');
  const feedback = $('[data-module-feedback]');
  const search = $('[data-module-search]');
  const pageSizeInput = $('[data-module-page-size]');
  const addButton = $('[data-module-add]');
  const pagination = $('[data-module-pagination]');
  const formDialog = document.querySelector('[data-module-dialog]');
  const form = $('[data-module-form]', formDialog);
  const formFields = $('[data-module-dialog-fields]', formDialog);
  const formError = $('[data-module-dialog-error]', formDialog);
  const detailsDialog = document.querySelector('[data-module-details-dialog]');
  const detailsBody = $('[data-module-details-body]', detailsDialog);

  const field = (name, label, type = 'text', options = {}) => ({ name, label, type, ...options });
  const commonModules = [
    {
      paths: ['/homework'], resource: '/homework', title: 'Homework',
      fields: [
        field('standard_id', 'Class ID', 'number', { required: true }),
        field('subject_id', 'Subject ID', 'number', { required: true }),
        field('title', 'Title', 'text', { required: true }),
        field('description', 'Description', 'textarea'),
        field('due_date', 'Due date', 'date'),
        field('total_marks', 'Total marks', 'number'),
        field('submission_type', 'Submission type', 'select', { options: ['SOFT_SUBMISSION', 'HARD_SUBMISSION'] }),
        field('status', 'Status', 'select', { options: ['DRAFT', 'PUBLISHED', 'CLOSED'] }),
      ],
      actions: [
        { label: 'Submissions', method: 'GET', path: (row) => `/homework/${row.id}/submissions`, details: true },
        { label: 'Send reminder', method: 'POST', path: (row) => `/homework/${row.id}/send-reminder`, confirm: 'Send a reminder for this homework?' },
      ],
    },
    {
      paths: ['/study-materials'], resource: '/study-materials', title: 'Study material',
      fields: [
        field('standard_id', 'Class ID', 'number'), field('subject_id', 'Subject ID', 'number'),
        field('title', 'Title', 'text', { required: true }), field('description', 'Description', 'textarea'),
        field('material_type', 'Material type'), field('link_url', 'Link URL'),
        field('file', 'Upload file', 'file', { uploadPath: '/study-materials/upload' }),
        field('file_url', 'Existing file URL'), field('file_name', 'File name'),
      ],
    },
    {
      paths: ['/lesson-plans'], resource: '/lesson-plans', title: 'Lesson plan',
      fields: [
        field('standard_id', 'Class ID', 'number', { required: true }), field('section_id', 'Section ID', 'number'),
        field('subject_id', 'Subject ID', 'number'), field('teacher_id', 'Teacher ID', 'number'),
        field('title', 'Title', 'text', { required: true }), field('description', 'Description', 'textarea'),
        field('learning_objectives', 'Learning objectives', 'textarea'), field('learning_outcomes', 'Learning outcomes', 'textarea'),
        field('planned_date', 'Planned date', 'date', { required: true }), field('start_time', 'Start time', 'time'),
        field('end_time', 'End time', 'time'), field('planned_duration_minutes', 'Duration (minutes)', 'number'),
        field('items', 'Lesson items (JSON)', 'json', { hint: 'Enter a JSON array. Leave blank when no items are needed.' }),
      ],
      actions: [
        { label: 'Publish', method: 'POST', path: (row) => `/lesson-plans/${row.id}/publish`, confirm: 'Publish this lesson plan?' },
        { label: 'Mark complete', method: 'POST', path: (row) => `/lesson-plans/${row.id}/complete`, confirm: 'Mark this lesson plan complete?' },
      ],
    },
    {
      paths: ['/exams'], resource: '/exams', title: 'Exam',
      fields: [
        field('academic_year_id', 'Academic year ID', 'number'), field('standard_id', 'Class ID', 'number', { required: true }),
        field('subject_id', 'Subject ID', 'number', { required: true }), field('title', 'Title', 'text', { required: true }),
        field('exam_code', 'Exam code'), field('exam_type', 'Exam type', 'select', { required: true, options: ['UNIT_TEST', 'MONTHLY', 'QUARTERLY', 'HALF_YEARLY', 'ANNUAL', 'CUSTOM'] }),
        field('description', 'Description', 'textarea'), field('max_marks', 'Maximum marks', 'number', { required: true, step: '0.01' }),
        field('start_date', 'Start date', 'date', { required: true }), field('end_date', 'End date', 'date', { required: true }),
        field('result_publish_date', 'Result publish date', 'date'), field('status', 'Status', 'select', { options: ['DRAFT', 'ACTIVE', 'COMPLETED', 'PUBLISHED'] }),
      ],
      actions: [{ label: 'Publish results', method: 'POST', path: (row) => `/exams/${row.id}/publish-results`, confirm: 'Publish results for this exam?' }],
    },
    {
      paths: ['/events', '/academic-planner/list'], resource: '/academic-planner', title: 'Event or announcement',
      fields: [
        field('type', 'Type', 'select', { required: true, options: ['Event', 'Announcement', 'Holiday', 'Other'] }),
        field('title', 'Title', 'text', { required: true }), field('body', 'Details', 'textarea'),
        field('start_date', 'Start date', 'date'), field('end_date', 'End date', 'date'), field('location', 'Location'),
        field('priority', 'Priority'), field('status', 'Status'), field('color_code', 'Color code'),
        field('is_recurring', 'Recurring', 'checkbox'), field('recurrence_rule', 'Recurrence rule (JSON)', 'json'),
        field('target_audience', 'Target audience IDs (JSON array)', 'json'), field('attachments', 'Attachments (JSON)', 'json'),
      ],
      delete: (row) => ({ method: 'DELETE', path: `/academic-planner/delete?ids=${encodeURIComponent(row.id)}` }),
    },
    {
      paths: ['/holidays'], resource: '/academic-planner', title: 'Holiday',
      fixed: { type: 'Holiday' },
      fields: [field('title', 'Holiday name', 'text', { required: true }), field('body', 'Details', 'textarea'), field('start_date', 'Start date', 'date'), field('end_date', 'End date', 'date'), field('location', 'Location'), field('status', 'Status')],
      delete: (row) => ({ method: 'DELETE', path: `/academic-planner/delete?ids=${encodeURIComponent(row.id)}` }),
    },
    {
      paths: ['/enquiries'], resource: '/enquiries', title: 'Enquiry',
      fields: [
        field('first_name', 'First name', 'text', { required: true }), field('last_name', 'Last name', 'text', { required: true }),
        field('phone', 'Phone', 'tel', { required: true }), field('email', 'Email', 'email'), field('student_name', 'Student name'),
        field('enquiry_for_class', 'Enquiry for class'), field('source', 'Source'), field('status', 'Status'),
        field('notes', 'Notes', 'textarea'), field('form_data', 'Additional form data (JSON)', 'json'),
      ],
      actions: [{ label: 'Convert to admission', method: 'POST', path: (row) => `/enquiries/${row.id}/convert-to-admission`, confirm: 'Convert this enquiry to an admission?' }],
    },
    {
      paths: ['/admissions'], resource: '/admissions', title: 'Admission',
      fields: [
        field('first_name', 'First name', 'text', { required: true }), field('last_name', 'Last name', 'text', { required: true }),
        field('phone', 'Phone', 'tel', { required: true }), field('email', 'Email', 'email'), field('date_of_birth', 'Date of birth', 'date'),
        field('gender', 'Gender'), field('class_applied', 'Class applied'), field('status', 'Status'),
        field('standard_id', 'Class ID', 'number'), field('source_enquiry_id', 'Source enquiry ID', 'number'),
        field('notes', 'Notes', 'textarea'), field('form_data', 'Additional form data (JSON)', 'json'),
      ],
      actions: [{ label: 'Convert to student', method: 'POST', path: (row) => `/admissions/${row.id}/convert-to-student`, confirm: 'Convert this admission to a student?' }],
    },
    {
      paths: ['/skills'], resource: '/skills', title: 'Skill',
      fields: [field('name', 'Name', 'text', { required: true }), field('type', 'Type', 'select', { options: ['Alphabetic', 'Behavior', 'Numeric'] }), field('level', 'Level', 'select', { options: ['School', 'Class', 'Subject'] }), field('standard_id', 'Class ID', 'number'), field('subject_id', 'Subject ID', 'number'), field('description', 'Description', 'textarea'), field('is_active', 'Active', 'checkbox'), field('is_published', 'Published', 'checkbox'), field('options', 'Options (JSON array)', 'json')],
    },
    {
      paths: ['/online-tests'], resource: '/online-tests', title: 'Online test',
      fields: [field('standard_id', 'Class ID', 'number', { required: true }), field('subject_id', 'Subject ID', 'number', { required: true }), field('title', 'Title', 'text', { required: true }), field('instructions', 'Instructions', 'textarea'), field('duration_minutes', 'Duration (minutes)', 'number'), field('questions', 'Questions (JSON array)', 'json', { required: true, hint: 'Use question objects accepted by the existing online test API.' })],
      actions: [{ label: 'View results', method: 'GET', path: (row) => `/online-tests/${row.id}/results`, details: true }],
    },
    {
      paths: ['/transport/vehicles'], resource: '/transport/vehicles', title: 'Transport vehicle',
      fields: [field('vehicle_number', 'Vehicle number'), field('name', 'Name'), field('vehicle_type', 'Vehicle type'), field('capacity', 'Capacity', 'number'), field('driver_id', 'Driver ID', 'number'), field('helper_name', 'Helper name'), field('helper_phone', 'Helper phone', 'tel'), field('is_active', 'Active', 'checkbox')],
    },
    {
      paths: ['/transport/routes'], resource: '/transport/routes', title: 'Transport route',
      fields: [field('name', 'Name', 'text', { required: true }), field('code', 'Code'), field('description', 'Description', 'textarea'), field('vehicle_id', 'Vehicle ID', 'number'), field('driver_id', 'Driver ID', 'number'), field('is_active', 'Active', 'checkbox'), field('stops', 'Stops (JSON array)', 'json')],
    },
    {
      paths: ['/organization/academic-year'], resource: '/academic-years', title: 'Academic year',
      fields: [field('name', 'Name (YYYY-YYYY)', 'text', { required: true }), field('start_date', 'Start date', 'date', { required: true }), field('end_date', 'End date', 'date', { required: true }), field('is_current', 'Current year', 'checkbox'), field('status', 'Status'), field('extra_data', 'Extra data (JSON)', 'json')],
      actions: [
        { label: 'Set current', method: 'PUT', path: (row) => `/academic-years/${row.id}/set-current`, confirm: 'Set this as the current academic year?' },
        { label: 'Clone next year', method: 'POST', path: (row) => `/academic-years/${row.id}/clone-next`, confirm: 'Clone this year into the next academic year?' },
      ],
    },
    {
      paths: ['/fee/fee-structures'], resource: '/fee/structure', title: 'Fee structure',
      fields: [field('fee_name', 'Fee name', 'text', { required: true }), field('amount', 'Amount', 'number', { required: true, step: '0.01' }), field('rule', 'Rule'), field('is_active', 'Active', 'checkbox')],
    },
    {
      paths: ['/fee/assign'], resource: '/fee/assign/bulk', title: 'Bulk fee assignment', allowEdit: false, allowDelete: false,
      fields: [field('fee_structure_id', 'Fee structure ID', 'number', { required: true }), field('student_ids', 'Student IDs (JSON array)', 'json', { required: true }), field('amount', 'Amount', 'number', { step: '0.01' }), field('custom_amount', 'Custom amount', 'number', { step: '0.01' }), field('start_date', 'Start date', 'date'), field('due_date', 'Due date', 'date'), field('installment_name', 'Installment name'), field('remarks', 'Remarks', 'textarea')],
    },
    {
      paths: ['/fee/collection'], resource: '/fee/payment', title: 'Fee payment', allowEdit: false, allowDelete: false,
      fields: [field('student_fee_id', 'Student fee ID', 'number', { required: true }), field('amount', 'Amount', 'number', { required: true, step: '0.01' }), field('payment_date', 'Payment date', 'date', { required: true }), field('payment_mode', 'Payment mode', 'select', { required: true, options: ['cash', 'upi', 'bank_transfer', 'cheque', 'card', 'pg', 'waive_off'] }), field('transaction_reference', 'Transaction reference'), field('notes', 'Notes', 'textarea')],
    },
    {
      paths: ['/transport/students'], resource: '/transport/assignments', title: 'Transport assignment', allowEdit: false,
      fields: [field('student_ids', 'Student IDs (JSON array)', 'json'), field('student_id', 'Student ID', 'number'), field('route_id', 'Route ID', 'number', { required: true }), field('stop_id', 'Stop ID', 'number'), field('trip_type', 'Trip type')],
    },
    {
      paths: ['/transport/trips', '/transport/live'], exact: true, resource: '/transport/trips/start', title: 'Transport trip', allowEdit: false, allowDelete: false,
      fields: [field('route_id', 'Route ID', 'number', { required: true }), field('trip_type', 'Trip type', 'select', { options: ['PICKUP', 'DROP'] })],
      actions: [
        { label: 'End trip', method: 'POST', path: (row) => `/transport/trips/${row.id}/end`, confirm: 'End this trip?' },
        { label: 'Cancel trip', method: 'POST', path: (row) => `/transport/trips/${row.id}/cancel`, confirm: 'Cancel this trip?' },
      ],
    },
    {
      paths: ['/organization/configs'], resource: '/configs', title: 'Organization configuration',
      fields: [field('config_type', 'Configuration type', 'text', { required: true }), field('config_data', 'Configuration data (JSON)', 'json', { required: true }), field('description', 'Description', 'textarea'), field('is_active', 'Active', 'checkbox'), field('id', 'Configuration ID', 'number', { required: true })],
    },
    {
      paths: ['/syllabus-library', '/syllabus'], resource: '/syllabi/mappings', title: 'Syllabus mapping',
      fields: [
        field('syllabus_id', 'Syllabus ID', 'number', { required: true }),
        field('assignments', 'Class and subject assignments (JSON array)', 'json', { required: true, hint: 'Each item must include standard_id and subject_id.' }),
        field('notes', 'Notes', 'textarea'),
      ],
      updateResource: '/syllabi/mappings',
      delete: (row) => ({ method: 'POST', path: `/syllabi/mappings/${encodeURIComponent(idOf(row))}/retire?confirm=true` }),
      allowDelete: true,
    },
    {
      paths: ['/templates'], exact: true, resource: '/templates', title: 'Document template',
      fields: [
        field('title', 'Title', 'text', { required: true }), field('type', 'Type', 'text', { required: true }),
        field('category', 'Category', 'text', { required: true }), field('description', 'Description', 'textarea'),
        field('image_url', 'Image URL'), field('display_name', 'Display name'),
        field('status', 'Status'), field('tags', 'Tags (JSON array)', 'json'),
        field('schema_data', 'Template schema (JSON)', 'json'),
        field('is_favorite', 'Favorite', 'checkbox'), field('is_premium', 'Premium', 'checkbox'),
      ],
      actions: [{ label: 'Toggle favorite', method: 'PATCH', path: (row) => `/templates/${idOf(row)}/favorite` }],
    },
    {
      paths: ['/reports'], resource: '/reports/list', title: 'Report', allowCreate: false, allowEdit: false, allowDelete: false,
      actions: [{
        label: 'Download Excel', download: true,
        path: (row) => `/reports/download/${encodeURIComponent(row.key ?? row.report_key ?? row.reportKey ?? '')}`,
      }],
    },
    {
      paths: ['/team'], resource: '/users', title: 'Team member', updateResource: '/users',
      updateMethod: 'POST',
      fields: [
        field('first_name', 'First name', 'text', { required: true }), field('last_name', 'Last name', 'text', { required: true }),
        field('email', 'Email', 'email', { required: true }), field('phone', 'Phone', 'tel'),
        field('role', 'Role', 'text', { required: true }), field('password', 'Temporary password', 'password'),
        field('is_active', 'Active', 'checkbox'), field('permissions', 'Permissions (JSON)', 'json'),
      ],
      editFields: [
        field('first_name', 'First name', 'text', { required: true }), field('last_name', 'Last name', 'text', { required: true }),
        field('email', 'Email', 'email', { required: true }), field('phone', 'Phone', 'tel'),
        field('role', 'Role', 'text', { required: true }), field('password', 'New password (optional)', 'password'),
        field('is_active', 'Active', 'checkbox'), field('permissions', 'Permissions (JSON)', 'json'),
      ],
      actions: [{
        label: 'Reset user permissions', method: 'PUT',
        path: (row) => `/users/${encodeURIComponent(idOf(row))}/permissions/reset`,
        confirm: 'Reset this user to the default permissions for their role?',
      }],
      delete: (row) => ({ method: 'DELETE', path: `/users/delete?id=${encodeURIComponent(idOf(row))}` }),
    },
    {
      paths: ['/organization/organization-page'], resource: '/organizations',
      updateResource: '/organizations/update', updateMethod: 'POST',
      title: 'Organization profile', allowCreate: false, allowDelete: false,
      fields: [
        field('name', 'School name'), field('email', 'Email', 'email'), field('phone', 'Phone', 'tel'),
        field('website', 'Website', 'url'), field('address', 'Address', 'textarea'),
        field('city', 'City'), field('state', 'State'), field('country', 'Country'),
        field('postal_code', 'Postal code'), field('organization_type', 'Organization type'),
        field('udise_code', 'UDISE code'), field('affiliation_number', 'Affiliation number'),
        field('gst_number', 'GST number'), field('pan_number', 'PAN number'),
        field('description', 'Description', 'textarea'),
      ],
    },
    {
      paths: ['/organization/migration'], resource: '/migration/history', title: 'Migration run',
      allowCreate: false, allowEdit: false, allowDelete: false,
      actions: [
        { label: 'Status', method: 'GET', path: (row) => `/migration/${idOf(row)}/status`, details: true },
        { label: 'Report', method: 'GET', path: (row) => `/migration/${idOf(row)}/report`, details: true },
        { label: 'Rollback', method: 'POST', path: (row) => `/migration/${idOf(row)}/rollback`, confirm: 'Roll back this migration run?' },
      ],
    },
  ];

  const pagePath = (root.dataset.pagePath || '').split('?')[0];
  const config = commonModules.find((item) => item.paths.some((path) => item.exact ? pagePath === path : (pagePath === path || pagePath.startsWith(`${path}/`))));
  const state = { records: [], filtered: [], page: 1, size: Number(pageSizeInput?.value || 10), sortKey: '', sortDirection: 1, editing: null };

  const readable = (key) => key.replace(/([a-z])([A-Z])/g, '$1 $2').replace(/[_-]+/g, ' ').replace(/^./, (c) => c.toUpperCase());
  const format = (value) => {
    if (value == null || value === '') return '—';
    if (typeof value === 'object') return Array.isArray(value) ? `${value.length} items` : '[Details]';
    if (typeof value === 'boolean') return value ? 'Yes' : 'No';
    return String(value);
  };
  const findRows = (value) => {
    if (Array.isArray(value)) return value;
    if (!value || typeof value !== 'object') return [];
    for (const key of ['data', 'items', 'content', 'results', 'records', 'rows']) {
      if (Array.isArray(value[key])) return value[key];
      if (value[key] && typeof value[key] === 'object') {
        const found = findRows(value[key]);
        if (found.length) return found;
      }
    }
    for (const child of Object.values(value)) {
      if (Array.isArray(child) && child.every((item) => item && typeof item === 'object')) return child;
    }
    return Object.keys(value).length ? [value] : [];
  };
  const findFieldValue = (record, name) => {
    if (Object.hasOwn(record, name)) return record[name];
    const camel = name.replace(/_([a-z])/g, (_, c) => c.toUpperCase());
    if (Object.hasOwn(record, camel)) return record[camel];
    return '';
  };
  const showFeedback = (message, isError = false) => {
    feedback.textContent = message;
    feedback.classList.toggle('error', isError);
    feedback.hidden = false;
  };
  const showEmpty = (title, copy, keepTools = false) => {
    emptyTitle.textContent = title;
    emptyCopy.textContent = copy;
    empty.hidden = false;
    if (wrap) wrap.hidden = true;
    if (dataView) dataView.hidden = !keepTools;
    if (pagination) pagination.hidden = true;
  };
  function idOf(record) {
    return record.id ?? record.mapping_id ?? record.syllabus_mapping_id ?? record.student_id ?? record.user_id ?? record.payment_id;
  }
  const apiUrl = (path) => `/api${path.startsWith('/') ? path : `/${path}`}`;
  async function request(path, options = {}) {
    const headers = new Headers(options.headers || {});
    headers.set('Accept', 'application/json');
    if (options.body && !(options.body instanceof FormData)) headers.set('Content-Type', 'application/json');
    const response = await fetch(apiUrl(path), { credentials: 'same-origin', ...options, headers });
    const payload = await response.json().catch(() => ({}));
    if (!response.ok || payload.success === false) throw new Error(payload.message || `Request failed (${response.status}).`);
    return payload;
  }

  function render() {
    const query = (search?.value || '').trim().toLocaleLowerCase();
    state.filtered = state.records.filter((record) => !query || Object.entries(record).some(([key, value]) => `${readable(key)} ${format(value)}`.toLocaleLowerCase().includes(query)));
    if (state.sortKey) {
      state.filtered.sort((a, b) => format(a[state.sortKey]).localeCompare(format(b[state.sortKey]), undefined, { numeric: true }) * state.sortDirection);
    }
    const pageCount = Math.max(1, Math.ceil(state.filtered.length / state.size));
    state.page = Math.min(state.page, pageCount);
    const start = (state.page - 1) * state.size;
    const pageRows = state.filtered.slice(start, start + state.size);
    head.replaceChildren();
    body.replaceChildren();
    const keys = [...new Set(state.records.flatMap(Object.keys))].filter((key) => !['extra_data', 'schema_data'].includes(key));
    const preferred = ['id', 'name', 'title', 'code', 'status', 'start_date', 'date', 'created_at'];
    keys.sort((a, b) => (preferred.indexOf(a) < 0 ? 100 : preferred.indexOf(a)) - (preferred.indexOf(b) < 0 ? 100 : preferred.indexOf(b)));
    const columns = keys.slice(0, 7);
    for (const key of columns) {
      const th = document.createElement('th');
      const sort = document.createElement('button');
      sort.type = 'button';
      sort.className = 'module-sort';
      sort.textContent = `${readable(key)}${state.sortKey === key ? (state.sortDirection > 0 ? ' ↑' : ' ↓') : ''}`;
      sort.addEventListener('click', () => {
        state.sortDirection = state.sortKey === key ? -state.sortDirection : 1;
        state.sortKey = key;
        render();
      });
      th.append(sort);
      head.append(th);
    }
    const actionHead = document.createElement('th');
    actionHead.textContent = 'Actions';
    head.append(actionHead);
    for (const record of pageRows) {
      const row = document.createElement('tr');
      for (const key of columns) {
        const cell = document.createElement('td');
        cell.textContent = format(record[key]);
        row.append(cell);
      }
      const actions = document.createElement('td');
      actions.className = 'module-row-actions';
      const view = document.createElement('button');
      view.type = 'button'; view.className = 'secondary-button'; view.textContent = 'Details';
      view.addEventListener('click', () => showDetails(record));
      actions.append(view);
      if (config && idOf(record) != null) {
        if (config.allowEdit !== false) {
          const edit = document.createElement('button');
          edit.type = 'button'; edit.className = 'secondary-button'; edit.textContent = 'Edit';
          edit.addEventListener('click', () => openForm(record));
          actions.append(edit);
        }
        for (const action of config.actions || []) {
          const button = document.createElement('button');
          button.type = 'button'; button.className = 'secondary-button'; button.textContent = action.label;
          button.addEventListener('click', () => runAction(action, record));
          actions.append(button);
        }
        if (config.allowDelete !== false) {
          const remove = document.createElement('button');
          remove.type = 'button'; remove.className = 'secondary-button danger'; remove.textContent = 'Delete';
          remove.addEventListener('click', () => removeRecord(record));
          actions.append(remove);
        }
      }
      row.append(actions);
      body.append(row);
    }
    empty.hidden = state.filtered.length > 0;
    if (!state.filtered.length) {
      emptyTitle.textContent = state.records.length ? 'No matching records' : 'No records yet';
      emptyCopy.textContent = state.records.length ? 'Change the search text and try again.' : 'There are no records for the current account.';
    }
    wrap.hidden = state.filtered.length === 0;
    dataView.hidden = false;
    pagination.hidden = state.filtered.length === 0;
    $('[data-module-page-summary]').textContent = state.filtered.length
      ? `Showing ${start + 1}–${Math.min(start + state.size, state.filtered.length)} of ${state.filtered.length}`
      : 'Showing 0 records';
    $('[data-module-page-label]').textContent = `Page ${state.page} of ${pageCount}`;
    $('[data-module-previous]').disabled = state.page <= 1;
    $('[data-module-next]').disabled = state.page >= pageCount;
  }

  function showDetails(record) {
    $('[data-module-details-title]', detailsDialog).textContent = `${config?.title || 'Record'} ${idOf(record) ?? ''}`.trim();
    detailsBody.textContent = JSON.stringify(record, null, 2);
    detailsDialog.showModal();
  }

  function appendFormField(definition, record) {
    const label = document.createElement('label');
    label.className = 'module-form-field';
    const caption = document.createElement('span');
    caption.textContent = definition.label;
    label.append(caption);
    const value = findFieldValue(record || {}, definition.name);
    let input;
    if (definition.type === 'textarea' || definition.type === 'json') {
      input = document.createElement('textarea');
      input.rows = definition.type === 'json' ? 5 : 3;
      if (definition.type === 'json' && value && typeof value === 'object') input.value = JSON.stringify(value, null, 2);
      else input.value = value == null ? '' : String(value);
    } else if (definition.type === 'select') {
      input = document.createElement('select');
      const blank = document.createElement('option'); blank.value = ''; blank.textContent = 'Select'; input.append(blank);
      for (const option of definition.options || []) {
        const item = document.createElement('option'); item.value = option; item.textContent = readable(option); input.append(item);
      }
      input.value = value == null ? '' : String(value);
    } else {
      input = document.createElement('input');
      input.type = definition.type || 'text';
      if (definition.type === 'file') input.accept = definition.accept || '';
      else if (definition.type === 'checkbox') input.checked = value === true || value === 1 || value === 'true';
      else if (definition.type === 'date' && value) input.value = String(value).slice(0, 10);
      else input.value = value == null ? '' : String(value);
      if (definition.step) input.step = definition.step;
    }
    input.name = definition.name;
    if (definition.required) input.required = true;
    label.append(input);
    if (definition.hint) {
      const hint = document.createElement('small'); hint.textContent = definition.hint; label.append(hint);
    }
    formFields.append(label);
  }

  function openForm(record = null) {
    if (!config) return;
    state.editing = record;
    form.reset();
    formFields.replaceChildren();
    formError.hidden = true;
    $('[data-module-dialog-title]', formDialog).textContent = `${record ? 'Edit' : 'Add'} ${config.title}`;
    $('[data-module-dialog-save]', formDialog).textContent = record ? 'Save changes' : 'Create';
    for (const definition of (record && config.editFields ? config.editFields : config.fields)) {
      if (config.fixed && Object.hasOwn(config.fixed, definition.name)) continue;
      appendFormField(definition, record);
    }
    formDialog.showModal();
  }

  function formPayload() {
    const data = { ...(config.fixed || {}) };
    for (const definition of (state.editing && config.editFields ? config.editFields : config.fields)) {
      if (config.fixed && Object.hasOwn(config.fixed, definition.name)) continue;
      const input = form.elements.namedItem(definition.name);
      if (!input) continue;
      if (definition.type === 'file') continue;
      let value;
      if (definition.type === 'checkbox') value = input.checked;
      else if (definition.type === 'json') {
        if (!input.value.trim()) continue;
        try { value = JSON.parse(input.value); }
        catch { throw new Error(`${definition.label} must contain valid JSON.`); }
      } else if (definition.type === 'number') value = input.value.trim() === '' ? null : Number(input.value);
      else value = input.value.trim() === '' ? null : input.value.trim();
      if (value !== null || definition.required || definition.type === 'checkbox') data[definition.name] = value;
    }
    return data;
  }

  async function uploadFormFiles(data) {
    for (const definition of (state.editing && config.editFields ? config.editFields : config.fields)) {
      if (definition.type !== 'file') continue;
      const input = form.elements.namedItem(definition.name);
      const file = input?.files?.[0];
      if (!file) continue;
      const body = new FormData();
      body.append(definition.fileField || 'file', file);
      const result = await request(definition.uploadPath, { method: 'POST', body });
      const uploaded = result.data?.data ?? result.data ?? result;
      for (const key of ['file_url', 'file_name', 'file_type', 'file_size']) {
        if (uploaded[key] != null) data[key] = uploaded[key];
      }
    }
    return data;
  }

  async function saveRecord(event) {
    event.preventDefault();
    if (!form.reportValidity()) return;
    const button = $('[data-module-dialog-save]', formDialog);
    button.disabled = true;
    formError.hidden = true;
    try {
      const data = await uploadFormFiles(formPayload());
      const recordId = state.editing ? idOf(state.editing) : null;
      const path = recordId == null
        ? (typeof config.createResource === 'function' ? config.createResource(data) : (config.createResource || config.resource))
        : `${config.updateResource || config.resource}/${encodeURIComponent(recordId)}`;
      if (recordId != null && config.updateMethod === 'POST') data.id = recordId;
      await request(recordId != null && config.updateMethod === 'POST' ? (config.updateResource || config.resource) : path, {
        method: recordId == null ? (config.createMethod || 'POST') : (config.updateMethod || 'PUT'),
        body: JSON.stringify(data),
      });
      formDialog.close();
      await load();
      showFeedback(`${config.title} ${recordId == null ? 'created' : 'updated'} successfully.`);
    } catch (error) {
      formError.textContent = error.message || 'Could not save this record.';
      formError.hidden = false;
    } finally {
      button.disabled = false;
    }
  }

  async function removeRecord(record) {
    if (!confirm(`Delete this ${config.title.toLowerCase()}? This cannot be undone.`)) return;
    try {
      const operation = config.delete ? config.delete(record) : { method: 'DELETE', path: `${config.resource}/${encodeURIComponent(idOf(record))}` };
      await request(operation.path, { method: operation.method });
      await load();
      showFeedback(`${config.title} deleted.`);
    } catch (error) {
      showFeedback(error.message || 'Could not delete this record.', true);
    }
  }

  async function runAction(action, record) {
    if (action.confirm && !confirm(action.confirm)) return;
    try {
      const path = action.path(record);
      if (action.download) {
        const response = await fetch(apiUrl(path), { credentials: 'same-origin', headers: { Accept: '*/*' } });
        if (!response.ok) {
          const payload = await response.json().catch(() => ({}));
          throw new Error(payload.message || `Download failed (${response.status}).`);
        }
        const blob = await response.blob();
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.download = `${(record.key ?? record.report_key ?? record.reportKey ?? 'report').toString().replace(/[^a-z0-9_-]+/gi, '-')}.xlsx`;
        document.body.append(link); link.click(); link.remove(); URL.revokeObjectURL(url);
        showFeedback(`${action.label} started.`);
        return;
      }
      const payload = await request(path, { method: action.method });
      if (action.details) showDetails(payload.data ?? payload);
      else {
        await load();
        showFeedback(`${action.label} completed.`);
      }
    } catch (error) {
      showFeedback(error.message || `${action.label} failed.`, true);
    }
  }

  async function exportExcel() {
    const records = state.filtered;
    if (!records.length) return;
    const keys = [...new Set(records.flatMap(Object.keys))].filter((key) => !['extra_data', 'schema_data'].includes(key));
    const table = document.createElement('table');
    const header = document.createElement('tr');
    for (const key of keys) { const cell = document.createElement('th'); cell.textContent = readable(key); header.append(cell); }
    table.append(header);
    for (const record of records) {
      const row = document.createElement('tr');
      for (const key of keys) { const cell = document.createElement('td'); cell.textContent = format(record[key]); row.append(cell); }
      table.append(row);
    }
    const html = `<html><head><meta charset="utf-8"></head><body>${table.outerHTML}</body></html>`;
    const blob = new Blob([`\ufeff${html}`], { type: 'application/vnd.ms-excel;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `${(config?.title || 'records').toLowerCase().replace(/[^a-z0-9]+/g, '-')}.xls`;
    document.body.append(link); link.click(); link.remove(); URL.revokeObjectURL(url);
  }

  async function load() {
    const unavailableReason = root.dataset.unavailableReason;
    if (unavailableReason) {
      showEmpty('Feature unavailable', unavailableReason);
      loading.hidden = true;
      return;
    }
    loading.hidden = false;
    empty.hidden = true;
    dataView.hidden = true;
    feedback.hidden = true;
    try {
      const response = await fetch(apiUrl(root.dataset.apiPath), { headers: { Accept: 'application/json' }, credentials: 'same-origin' });
      const payload = await response.json().catch(() => ({}));
      if (!response.ok || payload.success === false) throw new Error(payload.message || `Could not load records (${response.status}).`);
      const data = payload.data ?? payload;
      state.records = findRows(data).filter((item) => item && typeof item === 'object' && !Array.isArray(item));
      state.page = 1;
      addButton.hidden = !config || config.allowCreate === false;
      render();
    } catch (error) {
      showEmpty('Could not load this page', error.message || 'The data service is unavailable. Try again.');
      showFeedback(error.message || 'Request failed.', true);
    } finally {
      loading.hidden = true;
    }
  }

  search?.addEventListener('input', () => { state.page = 1; render(); });
  pageSizeInput?.addEventListener('change', () => { state.size = Math.max(1, Number(pageSizeInput.value) || 10); state.page = 1; render(); });
  $('[data-module-previous]')?.addEventListener('click', () => { state.page = Math.max(1, state.page - 1); render(); });
  $('[data-module-next]')?.addEventListener('click', () => { state.page += 1; render(); });
  $('[data-module-refresh]')?.addEventListener('click', load);
  $('[data-module-export]')?.addEventListener('click', exportExcel);
  addButton?.addEventListener('click', () => openForm());
  form?.addEventListener('submit', saveRecord);
  $('[data-module-dialog-close]')?.addEventListener('click', () => formDialog.close());
  $('[data-module-dialog-cancel]')?.addEventListener('click', () => formDialog.close());
  $('[data-module-details-close]')?.addEventListener('click', () => detailsDialog.close());
  $('[data-module-details-dismiss]')?.addEventListener('click', () => detailsDialog.close());
  [formDialog, detailsDialog].forEach((dialog) => dialog?.addEventListener('click', (event) => {
    if (event.target === dialog) dialog.close();
  }));
  load();
})();
