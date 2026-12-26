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
  const coverageDialog = document.querySelector('[data-module-coverage-dialog]');
  const coverageForm = $('[data-module-coverage-form]', coverageDialog);
  const coverageError = $('[data-module-coverage-error]', coverageDialog);
  const gradeDialog = document.querySelector('[data-module-grade-dialog]');
  const gradeForm = $('[data-module-grade-form]', gradeDialog);
  const gradeError = $('[data-module-grade-error]', gradeDialog);
  let coverageTarget = null;
  let gradeSubmissionId = null;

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
        { label: 'Submissions and grading', submissions: true },
        { label: 'Change due date', dueDate: true },
        { label: 'Send reminder', method: 'POST', path: (row) => `/homework/${row.id}/send-reminder`, confirm: 'Send a reminder for this homework?' },
      ],
    },
    {
      paths: ['/study-materials'], resource: '/study-materials', title: 'Study material',
      serverPagination: true,
      filters: [
        field('standard_id', 'Class', 'lookup', { lookupPath: '/standards', lookupLabel: (row) => [row.class_name ?? row.className ?? row.name, row.section].filter(Boolean).join(' - ') }),
        field('subject_id', 'Subject', 'lookup', { lookupPath: '/subjects', lookupLabel: (row) => row.name ?? row.title ?? `Subject ${row.id}` }),
      ],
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
      serverPagination: true,
      filters: [
        field('academic_year_id', 'Academic year ID', 'number'),
        field('standard_id', 'Class', 'lookup', { lookupPath: '/standards', lookupLabel: (row) => [row.class_name ?? row.className ?? row.name, row.section].filter(Boolean).join(' - ') }),
        field('subject_id', 'Subject', 'lookup', { lookupPath: '/subjects', lookupLabel: (row) => row.name ?? row.title ?? `Subject ${row.id}` }),
        field('teacher_id', 'Teacher ID', 'number'),
        field('status', 'Status', 'select', { options: ['DRAFT', 'PUBLISHED', 'COMPLETED'] }),
        field('start_date', 'From', 'date'), field('end_date', 'To', 'date'),
      ],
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
      filters: [
        field('academic_year_id', 'Academic year ID', 'number'),
        field('standard_id', 'Class', 'lookup', { lookupPath: '/standards', lookupLabel: (row) => [row.class_name ?? row.className ?? row.name, row.section].filter(Boolean).join(' - ') }),
      ],
      fields: [
        field('academic_year_id', 'Academic year ID', 'number'), field('standard_id', 'Class ID', 'number', { required: true }),
        field('subject_id', 'Subject ID', 'number', { required: true }), field('title', 'Title', 'text', { required: true }),
        field('exam_code', 'Exam code'), field('exam_type', 'Exam type', 'select', { required: true, options: ['UNIT_TEST', 'MONTHLY', 'QUARTERLY', 'HALF_YEARLY', 'ANNUAL', 'CUSTOM'] }),
        field('description', 'Description', 'textarea'), field('max_marks', 'Maximum marks', 'number', { required: true, step: '0.01' }),
        field('start_date', 'Start date', 'date', { required: true }), field('end_date', 'End date', 'date', { required: true }),
        field('result_publish_date', 'Result publish date', 'date'), field('status', 'Status', 'select', { options: ['DRAFT', 'ACTIVE', 'COMPLETED', 'PUBLISHED'] }),
      ],
      actions: [
        { label: 'Enter marks', results: true },
        { label: 'Calculate results', method: 'POST', path: (row) => `/exam-results/calculate/${row.id}`, confirm: 'Calculate result totals for this exam?', details: true },
        { label: 'Publish results', method: 'POST', path: (row) => `/exams/${row.id}/publish-results`, confirm: 'Publish results for this exam?' },
      ],
    },
    {
      paths: ['/events', '/academic-planner', '/academic-planner/list', '/academic-planner/form', '/academic-planner/detail'], resource: '/academic-planner', title: 'Event or announcement',
      fields: [
        field('type', 'Type', 'select', { required: true, options: ['Event', 'Announcement', 'Holiday', 'Other'] }),
        field('title', 'Title', 'text', { required: true }), field('body', 'Details', 'textarea'),
        field('start_date', 'Start date', 'date'), field('end_date', 'End date', 'date'), field('location', 'Location'),
        field('priority', 'Priority'), field('status', 'Status'), field('color_code', 'Color code'),
        field('is_recurring', 'Recurring', 'checkbox'), field('recurrence_rule', 'Recurrence rule (JSON)', 'json'),
        field('target_audience', 'Target audience IDs (JSON array)', 'json'),
        field('attachments', 'Add attachments', 'files', { uploadPath: '/academic-planner/attachments/upload', fileField: 'files', accept: '.pdf,.png,.jpg,.jpeg,.doc,.docx' }),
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
      paths: ['/transport/routes', '/transport/routes/form', '/transport/routes/detail'], resource: '/transport/routes', title: 'Transport route',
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
      paths: ['/transport/trips', '/transport/live', '/transport/trips/detail'], exact: true, resource: '/transport/trips/start', title: 'Transport trip', allowEdit: false, allowDelete: false,
      fields: [field('route_id', 'Route ID', 'number', { required: true }), field('trip_type', 'Trip type', 'select', { options: ['PICKUP', 'DROP'] })],
      actions: [
        { label: 'End trip', method: 'POST', path: (row) => `/transport/trips/${row.id}/end`, confirm: 'End this trip?' },
        { label: 'Cancel trip', method: 'POST', path: (row) => `/transport/trips/${row.id}/cancel`, confirm: 'Cancel this trip?' },
      ],
    },
    {
      paths: ['/transport/my-bus'], resource: '/transport/my-transport', title: 'My transport',
      allowCreate: false, allowEdit: false, allowDelete: false, fields: [],
    },
    {
      paths: ['/organization/configs', '/settings'], resource: '/configs', title: 'Organization configuration',
      fields: [field('config_type', 'Configuration type', 'text', { required: true }), field('config_data', 'Configuration data (JSON)', 'json', { required: true }), field('description', 'Description', 'textarea'), field('is_active', 'Active', 'checkbox'), field('id', 'Configuration ID', 'number', { required: true })],
    },
    {
      paths: ['/syllabus-library', '/syllabus-library/assignments', '/syllabus'], resource: '/syllabi/mappings', title: 'Syllabus mapping',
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
      paths: ['/my-syllabus'], resource: '/syllabi/viewer/mappings', title: 'My syllabus',
      allowCreate: false, allowEdit: false, allowDelete: false, fields: [],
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
      paths: ['/templates/report-cards', '/templates/certificates', '/templates/id-cards', '/templates/leaving-certificates', '/templates/bonafide'],
      resource: '/pdf-generation/organization/documents', title: 'Generated document',
      allowCreate: false, allowEdit: false, allowDelete: false, fields: [],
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
      paths: ['/access-control'], resource: '/users/permissions/structure', title: 'Permission structure',
      allowCreate: false, allowEdit: false, allowDelete: false, fields: [],
    },
    {
      paths: ['/profile'], resource: '/users/me', title: 'My profile',
      allowCreate: false, allowEdit: false, allowDelete: false, fields: [],
    },
    {
      paths: ['/organization', '/organization/organization-page'], resource: '/organizations',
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
  const state = { records: [], filtered: [], page: 1, size: config?.serverPagination ? 20 : Number(pageSizeInput?.value || 10), total: 0, sortKey: '', sortDirection: 1, editing: null };
  if (config?.serverPagination && pageSizeInput) pageSizeInput.value = '20';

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
  const filtersRoot = $('[data-module-filters]');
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
    state.filtered = config?.serverPagination ? [...state.records] : state.records.filter((record) => !query || Object.entries(record).some(([key, value]) => `${readable(key)} ${format(value)}`.toLocaleLowerCase().includes(query)));
    if (state.sortKey) {
      state.filtered.sort((a, b) => format(a[state.sortKey]).localeCompare(format(b[state.sortKey]), undefined, { numeric: true }) * state.sortDirection);
    }
    const resultCount = config?.serverPagination ? state.total : state.filtered.length;
    const pageCount = Math.max(1, Math.ceil(resultCount / state.size));
    state.page = Math.min(state.page, pageCount);
    const start = config?.serverPagination ? (state.page - 1) * state.size : (state.page - 1) * state.size;
    const pageRows = config?.serverPagination ? state.filtered : state.filtered.slice(start, start + state.size);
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
    empty.hidden = resultCount > 0;
    if (!resultCount) {
      emptyTitle.textContent = state.records.length ? 'No matching records' : 'No records yet';
      emptyCopy.textContent = state.records.length ? 'Change the search text and try again.' : 'There are no records for the current account.';
    }
    wrap.hidden = resultCount === 0;
    dataView.hidden = false;
    pagination.hidden = resultCount === 0;
    $('[data-module-page-summary]').textContent = resultCount
      ? `Showing ${start + 1}–${Math.min(start + (config?.serverPagination ? pageRows.length : state.size), resultCount)} of ${resultCount}`
      : 'Showing 0 records';
    $('[data-module-page-label]').textContent = `Page ${state.page} of ${pageCount}`;
    $('[data-module-previous]').disabled = state.page <= 1;
    $('[data-module-next]').disabled = state.page >= pageCount;
  }

  function renderFilters() {
    if (!filtersRoot) return;
    filtersRoot.replaceChildren();
    for (const definition of config?.filters || []) {
      const label = document.createElement('label');
      label.className = 'module-filter';
      const caption = document.createElement('span');
      caption.textContent = definition.label;
      let control;
      if (definition.type === 'select' || definition.type === 'lookup') {
        control = document.createElement('select');
        const blank = document.createElement('option'); blank.value = ''; blank.textContent = 'All'; control.append(blank);
        for (const option of definition.options || []) {
          const item = document.createElement('option'); item.value = option; item.textContent = readable(option); control.append(item);
        }
      } else {
        control = document.createElement('input');
        control.type = definition.type || 'text';
      }
      control.dataset.moduleFilter = definition.name;
      control.setAttribute('aria-label', definition.label);
      label.append(caption, control);
      filtersRoot.append(label);
      if (definition.type === 'lookup') {
        request(definition.lookupPath).then((payload) => {
          const rows = findRows(payload.data ?? payload);
          for (const row of rows) {
            const id = row.id ?? row.standard_id ?? row.subject_id;
            if (id == null) continue;
            const option = document.createElement('option');
            option.value = String(id);
            option.textContent = definition.lookupLabel(row) || `${definition.label} ${id}`;
            control.append(option);
          }
        }).catch(() => {
          control.disabled = true;
          control.title = `${definition.label} filter is unavailable for this role.`;
        });
      }
    }
  }

  async function showDetails(record, forceFetch = false) {
    let details = record;
    if ((forceFetch || config?.title === 'Lesson plan') && idOf(record) != null) {
      try {
        const response = await request(`${config.resource}/${encodeURIComponent(idOf(record))}`);
        details = response.data ?? response;
      } catch (error) {
        showFeedback(error.message || 'Could not load lesson plan details.', true);
        return;
      }
    }
    $('[data-module-details-title]', detailsDialog).textContent = `${config?.title || 'Record'} ${idOf(details) ?? ''}`.trim();
    detailsBody.replaceChildren();
    if (config?.title === 'Lesson plan') renderLessonPlanDetails(details);
    else {
      const pre = document.createElement('pre');
      pre.textContent = JSON.stringify(details, null, 2);
      detailsBody.append(pre);
    }
    detailsDialog.showModal();
  }

  async function showExamResults(exam) {
    try {
      const [rosterResponse, resultsResponse] = await Promise.all([
        request(`/exam-results/roster/${encodeURIComponent(idOf(exam))}`),
        request(`/exam-results/by-exam/${encodeURIComponent(idOf(exam))}`),
      ]);
      const roster = findRows(rosterResponse.data ?? rosterResponse);
      const results = findRows(resultsResponse.data ?? resultsResponse);
      const byStudent = new Map(results.map((result) => [String(result.student_id ?? result.studentId), result]));
      $('[data-module-details-title]', detailsDialog).textContent = `Marks · ${exam.title || `Exam ${idOf(exam)}`}`;
      detailsBody.replaceChildren();
      const maxMarks = Number(exam.max_marks ?? exam.maxMarks ?? 0);
      const note = document.createElement('p'); note.className = 'module-results-note';
      note.textContent = maxMarks > 0 ? `Maximum marks: ${maxMarks}. Blank marks are left unchanged.` : 'Enter marks for students in this exam roster.';
      detailsBody.append(note);
      const tableWrap = document.createElement('div'); tableWrap.className = 'module-results-wrap';
      const table = document.createElement('table'); table.className = 'module-results-table';
      const head = document.createElement('thead'); head.innerHTML = '<tr><th>Student</th><th>Marks</th><th>Absent</th><th>Comment</th></tr>';
      const body = document.createElement('tbody');
      for (const student of roster) {
        const studentId = student.id ?? student.student_id ?? student.studentId;
        if (studentId == null) continue;
        const saved = byStudent.get(String(studentId)) || {};
        const name = [student.first_name ?? student.firstName, student.last_name ?? student.lastName].filter(Boolean).join(' ') || student.name || `Student ${studentId}`;
        const row = document.createElement('tr'); row.dataset.studentId = String(studentId);
        const studentCell = document.createElement('td'); studentCell.textContent = name;
        const marksCell = document.createElement('td'); const marks = document.createElement('input');
        marks.className = 'form-control'; marks.type = 'number'; marks.min = '0'; if (maxMarks > 0) marks.max = String(maxMarks);
        marks.step = '0.01'; marks.value = saved.marks ?? ''; marks.dataset.resultMarks = '';
        marksCell.append(marks);
        const absentCell = document.createElement('td'); const absent = document.createElement('input');
        absent.type = 'checkbox'; absent.checked = Boolean(saved.is_absent ?? saved.isAbsent); absent.dataset.resultAbsent = '';
        absentCell.append(absent);
        const commentCell = document.createElement('td'); const comment = document.createElement('input');
        comment.className = 'form-control'; comment.type = 'text'; comment.value = saved.comment ?? ''; comment.dataset.resultComment = '';
        commentCell.append(comment);
        row.append(studentCell, marksCell, absentCell, commentCell); body.append(row);
      }
      table.append(head, body); tableWrap.append(table); detailsBody.append(tableWrap);
      const save = document.createElement('button'); save.type = 'button'; save.className = 'btn btn-primary primary-button module-results-save';
      save.textContent = 'Save marks';
      save.addEventListener('click', async () => {
        const entries = [];
        for (const row of body.querySelectorAll('tr')) {
          const marksInput = row.querySelector('[data-result-marks]');
          const absentInput = row.querySelector('[data-result-absent]');
          const commentInput = row.querySelector('[data-result-comment]');
          if (!absentInput.checked && !marksInput.value.trim()) continue;
          const marksValue = absentInput.checked ? 0 : marksInput.valueAsNumber;
          if (!Number.isFinite(marksValue) || marksValue < 0 || (maxMarks > 0 && marksValue > maxMarks)) {
            marksInput.setCustomValidity(`Enter marks between 0 and ${maxMarks}.`);
            marksInput.reportValidity();
            return;
          }
          marksInput.setCustomValidity('');
          entries.push({ exam_id: Number(idOf(exam)), student_id: Number(row.dataset.studentId),
            marks: marksValue, max_marks: maxMarks,
            is_absent: absentInput.checked, comment: commentInput.value.trim() || null });
        }
        if (!entries.length) { showFeedback('Enter marks or mark a student absent before saving.', true); return; }
        if (!maxMarks) { showFeedback('This exam does not have a valid maximum mark value.', true); return; }
        save.disabled = true;
        try {
          await request('/exam-results/bulk', { method: 'POST', body: JSON.stringify({ results: entries }) });
          detailsDialog.close();
          await load();
          showFeedback(`Saved marks for ${entries.length} student${entries.length === 1 ? '' : 's'}.`);
        } catch (error) { showFeedback(error.message || 'Could not save exam marks.', true); }
        finally { save.disabled = false; }
      });
      detailsBody.append(save);
      detailsDialog.showModal();
    } catch (error) {
      showFeedback(error.message || 'Could not load the exam roster and results.', true);
    }
  }

  async function showHomeworkSubmissions(homework) {
    try {
      const response = await request(`/homework/${encodeURIComponent(idOf(homework))}/submissions`);
      const rows = findRows(response.data ?? response);
      $('[data-module-details-title]', detailsDialog).textContent = `Submissions · ${homework.title || 'Homework'}`;
      detailsBody.replaceChildren();
      const statistics = response.statistics ?? {};
      const summary = document.createElement('p'); summary.className = 'module-results-note';
      summary.textContent = `Submitted ${statistics.submitted ?? rows.length} of ${statistics.total_students ?? '—'} · Graded ${statistics.graded ?? 0}`;
      detailsBody.append(summary);
      if (!rows.length) {
        const emptyCopy = document.createElement('p'); emptyCopy.className = 'module-results-note';
        emptyCopy.textContent = 'No students have submitted this homework yet.';
        detailsBody.append(emptyCopy);
      }
      for (const submission of rows) {
        const card = document.createElement('article'); card.className = 'module-detail-item';
        const name = document.createElement('strong'); name.textContent = submission.student_name ?? submission.Student?.first_name ?? `Student ${submission.student_id}`;
        const status = document.createElement('span'); status.className = 'module-detail-status'; status.textContent = readable(submission.status || 'SUBMITTED');
        card.append(name, status);
        if (submission.submission_date) { const date = document.createElement('p'); date.textContent = `Submitted ${format(submission.submission_date)}`; card.append(date); }
        if (submission.marks_obtained != null) { const marks = document.createElement('p'); marks.textContent = `Marks: ${submission.marks_obtained}`; card.append(marks); }
        const fileDetails = submission.file_details;
        if (Array.isArray(fileDetails)) {
          for (const file of fileDetails) {
            const key = file.file_id ?? file.file_key ?? file.id;
            if (key == null) continue;
            const download = document.createElement('button'); download.type = 'button'; download.className = 'btn btn-outline-secondary secondary-button';
            download.textContent = `Download ${file.file_name ?? file.name ?? 'submission file'}`;
            download.addEventListener('click', () => downloadHomeworkFile(key, file.file_name ?? file.name));
            card.append(download);
          }
        }
        if (submission.id != null) {
          const grade = document.createElement('button'); grade.type = 'button'; grade.className = 'btn btn-outline-secondary secondary-button';
          grade.textContent = 'Grade submission'; grade.addEventListener('click', () => openGrade(submission));
          card.append(grade);
        }
        detailsBody.append(card);
      }
      detailsDialog.showModal();
    } catch (error) {
      showFeedback(error.message || 'Could not load homework submissions.', true);
    }
  }

  function openGrade(submission) {
    gradeSubmissionId = idOf(submission);
    $('[data-module-grade-title]', gradeDialog).textContent = `Grade · ${submission.student_name || 'Student submission'}`;
    gradeForm.elements.namedItem('marks_obtained').value = submission.marks_obtained ?? '';
    gradeForm.elements.namedItem('status').value = ['APPROVED', 'REWORK', 'REJECTED'].includes(submission.status) ? submission.status : 'APPROVED';
    gradeForm.elements.namedItem('feedback').value = submission.feedback ?? '';
    gradeError.hidden = true;
    gradeDialog.showModal();
  }

  async function saveGrade(event) {
    event.preventDefault();
    if (gradeSubmissionId == null || !gradeForm.reportValidity()) return;
    const marks = gradeForm.elements.namedItem('marks_obtained').valueAsNumber;
    if (!Number.isFinite(marks) || marks < 0) {
      gradeError.textContent = 'Marks must be zero or greater.';
      gradeError.hidden = false;
      return;
    }
    const button = $('[data-module-grade-save]', gradeDialog); button.disabled = true; gradeError.hidden = true;
    try {
      await request('/homework/grade', { method: 'PUT', body: JSON.stringify({
        submission_id: Number(gradeSubmissionId), marks_obtained: marks,
        feedback: gradeForm.elements.namedItem('feedback').value.trim(),
        status: gradeForm.elements.namedItem('status').value,
      }) });
      gradeDialog.close(); detailsDialog.close(); await load(); showFeedback('Homework submission graded.');
    } catch (error) {
      gradeError.textContent = error.message || 'Could not save the grade.'; gradeError.hidden = false;
    } finally { button.disabled = false; }
  }

  async function changeHomeworkDueDate(homework) {
    const currentDate = String(homework.due_date ?? homework.dueDate ?? '').slice(0, 10);
    const value = prompt('Enter the new due date (YYYY-MM-DD):', currentDate);
    if (value == null) return;
    if (!/^\d{4}-\d{2}-\d{2}$/.test(value.trim()) || Number.isNaN(Date.parse(`${value.trim()}T00:00:00`))) {
      showFeedback('Enter a valid date in YYYY-MM-DD format.', true);
      return;
    }
    try {
      await request(`/homework/${encodeURIComponent(idOf(homework))}/due-date`, {
        method: 'PATCH', body: JSON.stringify({ due_date: `${value.trim()}T23:59:00` }),
      });
      await load(); showFeedback('Homework due date updated.');
    } catch (error) { showFeedback(error.message || 'Could not update the due date.', true); }
  }

  async function downloadHomeworkFile(fileId, fileName) {
    try {
      const response = await fetch(apiUrl(`/homework/files/${encodeURIComponent(fileId)}`), { credentials: 'same-origin' });
      if (!response.ok) throw new Error(`Download failed (${response.status}).`);
      const url = URL.createObjectURL(await response.blob());
      const link = document.createElement('a'); link.href = url; link.download = fileName || 'homework-submission';
      document.body.append(link); link.click(); link.remove(); URL.revokeObjectURL(url);
    } catch (error) { showFeedback(error.message || 'Could not download the submission.', true); }
  }

  function renderLessonPlanDetails(plan) {
    const summary = document.createElement('dl');
    summary.className = 'module-detail-summary';
    for (const [label, value] of [
      ['Status', plan.status], ['Planned date', plan.planned_date ?? plan.plannedDate],
      ['Class', plan.class_name ?? plan.className], ['Subject', plan.subject_name ?? plan.subjectName],
      ['Teacher', plan.teacher_name ?? plan.teacherName], ['Description', plan.description],
    ]) {
      if (value == null || value === '') continue;
      const term = document.createElement('dt'); term.textContent = label;
      const description = document.createElement('dd'); description.textContent = format(value);
      summary.append(term, description);
    }
    detailsBody.append(summary);
    const items = plan.items ?? [];
    if (items.length) {
      const heading = document.createElement('h3'); heading.className = 'module-detail-heading'; heading.textContent = 'Lesson items';
      detailsBody.append(heading);
      for (const item of items) {
        const card = document.createElement('article'); card.className = 'module-detail-item';
        const title = document.createElement('strong'); title.textContent = item.title || 'Lesson item';
        const status = document.createElement('span'); status.className = 'module-detail-status'; status.textContent = readable(item.coverage_status ?? item.coverageStatus ?? 'NOT_STARTED');
        card.append(title, status);
        if (item.description) { const copy = document.createElement('p'); copy.textContent = item.description; card.append(copy); }
        const itemId = idOf(item);
        if (itemId != null) {
          const action = document.createElement('button'); action.type = 'button';
          action.className = 'btn btn-outline-secondary secondary-button'; action.textContent = 'Record coverage';
          action.addEventListener('click', () => openCoverage(plan, item));
          card.append(action);
        }
        detailsBody.append(card);
      }
    }
    const attachments = plan.attachments ?? [];
    if (attachments.length) {
      const heading = document.createElement('h3'); heading.className = 'module-detail-heading'; heading.textContent = 'Attachments';
      detailsBody.append(heading);
      for (const attachment of attachments) {
        const row = document.createElement('div'); row.className = 'module-detail-attachment';
        const name = document.createElement('span'); name.textContent = attachment.file_name ?? attachment.title ?? attachment.url ?? 'Attachment';
        row.append(name);
        if (attachment.id != null && attachment.file_key) {
          const download = document.createElement('button'); download.type = 'button'; download.className = 'btn btn-outline-secondary secondary-button';
          download.textContent = 'Download';
          download.addEventListener('click', () => downloadAttachment(plan.id, attachment));
          row.append(download);
        } else if (attachment.url) {
          const open = document.createElement('a'); open.className = 'btn btn-outline-secondary secondary-button'; open.href = attachment.url;
          open.target = '_blank'; open.rel = 'noopener noreferrer'; open.textContent = 'Open'; row.append(open);
        }
        detailsBody.append(row);
      }
    }
  }

  function openCoverage(plan, item) {
    coverageTarget = { planId: idOf(plan), itemId: idOf(item) };
    $('[data-module-coverage-title]', coverageDialog).textContent = `Coverage: ${item.title || 'Lesson item'}`;
    coverageForm.elements.namedItem('coverage_status').value = item.coverage_status ?? item.coverageStatus ?? 'NOT_STARTED';
    coverageForm.elements.namedItem('covered_minutes').value = item.covered_minutes ?? item.coveredMinutes ?? '';
    coverageForm.elements.namedItem('coverage_notes').value = item.coverage_notes ?? item.coverageNotes ?? '';
    coverageError.hidden = true;
    coverageDialog.showModal();
  }

  async function saveCoverage(event) {
    event.preventDefault();
    if (!coverageTarget || !coverageForm.reportValidity()) return;
    const button = $('[data-module-coverage-save]', coverageDialog);
    button.disabled = true;
    coverageError.hidden = true;
    const minutesText = coverageForm.elements.namedItem('covered_minutes').value.trim();
    const body = {
      coverage_status: coverageForm.elements.namedItem('coverage_status').value,
      covered_minutes: minutesText ? Number(minutesText) : null,
      coverage_notes: coverageForm.elements.namedItem('coverage_notes').value.trim() || null,
      covered_at: new Date().toISOString(),
    };
    try {
      await request(`${config.resource}/${coverageTarget.planId}/items/${coverageTarget.itemId}/coverage`, {
        method: 'POST', body: JSON.stringify(body),
      });
      coverageDialog.close();
      detailsDialog.close();
      await load();
      showFeedback('Lesson coverage saved.');
    } catch (error) {
      coverageError.textContent = error.message || 'Could not save lesson coverage.';
      coverageError.hidden = false;
    } finally {
      button.disabled = false;
    }
  }

  async function downloadAttachment(planId, attachment) {
    try {
      const response = await fetch(apiUrl(`${config.resource}/${planId}/attachments/${attachment.id}/file`), {
        credentials: 'same-origin', headers: { Accept: '*/*' },
      });
      if (!response.ok) {
        const payload = await response.json().catch(() => ({}));
        throw new Error(payload.message || `Download failed (${response.status}).`);
      }
      const url = URL.createObjectURL(await response.blob());
      const link = document.createElement('a');
      link.href = url; link.download = attachment.file_name || 'lesson-plan-attachment';
      document.body.append(link); link.click(); link.remove(); URL.revokeObjectURL(url);
    } catch (error) {
      showFeedback(error.message || 'Could not download the attachment.', true);
    }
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
      input.type = definition.type === 'files' ? 'file' : (definition.type || 'text');
      if (definition.type === 'file' || definition.type === 'files') input.accept = definition.accept || '';
      if (definition.type === 'files') { input.multiple = true; input.dataset.maxFiles = '10'; }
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
      if (definition.type === 'file' || definition.type === 'files') continue;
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
      if (definition.type === 'files') {
        const input = form.elements.namedItem(definition.name);
        const files = [...(input?.files || [])];
        if (files.length > 10) throw new Error('Choose no more than 10 attachments.');
        const existing = findFieldValue(state.editing || {}, definition.name);
        data[definition.name] = Array.isArray(existing) ? [...existing] : [];
        if (!files.length) continue;
        const body = new FormData();
        files.forEach((file) => body.append(definition.fileField || 'files', file));
        const result = await request(definition.uploadPath, { method: 'POST', body });
        const uploaded = result.data?.data ?? result.data ?? [];
        if (!Array.isArray(uploaded)) throw new Error('The server returned an invalid attachment response.');
        data[definition.name].push(...uploaded);
        continue;
      }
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
      const saved = await request(recordId != null && config.updateMethod === 'POST' ? (config.updateResource || config.resource) : path, {
        method: recordId == null ? (config.createMethod || 'POST') : (config.updateMethod || 'PUT'),
        body: JSON.stringify(data),
      });
      formDialog.close();
      await load();
      showFeedback(`${config.title} ${recordId == null ? 'created' : 'updated'} successfully.`);
      if (config.title === 'Fee payment') {
        const receiptUrl = saved.data?.receipt_pdf_url ?? saved.data?.receiptPdfUrl;
        if (receiptUrl) {
          const link = document.createElement('a');
          link.href = receiptUrl;
          link.target = '_blank';
          link.rel = 'noopener';
          link.className = 'module-receipt-link';
          link.textContent = 'Open fee receipt PDF';
          feedback.append(' ', link);
        } else {
          showFeedback('Payment was recorded, but the API did not return a receipt URL.', true);
        }
      }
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
      if (action.results) {
        await showExamResults(record);
        return;
      }
      if (action.submissions) {
        await showHomeworkSubmissions(record);
        return;
      }
      if (action.dueDate) {
        await changeHomeworkDueDate(record);
        return;
      }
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
      let requestPath = root.dataset.apiPath;
      if (config?.serverPagination || config?.filters?.length) {
        const [path, existingQuery = ''] = requestPath.split('?', 2);
        const params = new URLSearchParams(existingQuery);
        if (config.serverPagination) {
          params.set('page', String(state.page));
          params.set('limit', String(state.size));
          if (search?.value.trim()) params.set('search', search.value.trim());
          else params.delete('search');
        }
        for (const control of filtersRoot?.querySelectorAll('[data-module-filter]') || []) {
          if (control.value) params.set(control.dataset.moduleFilter, control.value);
          else params.delete(control.dataset.moduleFilter);
        }
        requestPath = `${path}?${params.toString()}`;
      }
      const response = await fetch(apiUrl(requestPath), { headers: { Accept: 'application/json' }, credentials: 'same-origin' });
      const payload = await response.json().catch(() => ({}));
      if (!response.ok || payload.success === false) throw new Error(payload.message || `Could not load records (${response.status}).`);
      const data = payload.data ?? payload;
      state.records = findRows(data).filter((item) => item && typeof item === 'object' && !Array.isArray(item));
      const totalValue = payload.pagination?.total ?? data?.pagination?.total ?? payload.meta?.total;
      state.total = Number.isFinite(Number(totalValue)) ? Number(totalValue) : state.records.length;
      addButton.hidden = !config || config.allowCreate === false;
      render();
      const pagePath = root.dataset.pagePath;
      const formRoute = pagePath === '/academic-planner/form' || pagePath === '/transport/routes/form';
      const detailRoute = pagePath === '/academic-planner/detail' || pagePath === '/transport/routes/detail' || pagePath === '/transport/trips/detail';
      if (formRoute && !root.dataset.routeHandled) {
        root.dataset.routeHandled = 'true';
        const recordId = root.dataset.recordId;
        if (!recordId) openForm();
        else {
          try {
            const record = state.records.find((item) => String(idOf(item)) === recordId);
            if (record) openForm(record);
            else if (pagePath === '/academic-planner/form') {
              const result = await request(`/academic-planner/${encodeURIComponent(recordId)}`);
              openForm(result.data ?? result);
            } else showFeedback('That transport route could not be found in the current school account.', true);
          } catch (error) { showFeedback(error.message || 'Could not load this event or announcement.', true); }
        }
      } else if (detailRoute && !root.dataset.routeHandled) {
        root.dataset.routeHandled = 'true';
        const recordId = root.dataset.recordId;
        const record = state.records.find((item) => String(idOf(item)) === recordId) || state.records[0];
        if (record && pagePath === '/academic-planner/detail') await showDetails({ id: Number(recordId) }, true);
        else if (record) await showDetails(record);
        else showFeedback('Choose an event or announcement to view.', true);
      }
    } catch (error) {
      showEmpty('Could not load this page', error.message || 'The data service is unavailable. Try again.');
      showFeedback(error.message || 'Request failed.', true);
    } finally {
      loading.hidden = true;
    }
  }

  let searchTimer;
  search?.addEventListener('input', () => {
    state.page = 1;
    if (config?.serverPagination) {
      clearTimeout(searchTimer);
      searchTimer = setTimeout(load, 250);
    } else render();
  });
  filtersRoot?.addEventListener('change', () => { state.page = 1; load(); });
  pageSizeInput?.addEventListener('change', () => { state.size = Math.max(1, Number(pageSizeInput.value) || 10); state.page = 1; config?.serverPagination ? load() : render(); });
  $('[data-module-previous]')?.addEventListener('click', () => { state.page = Math.max(1, state.page - 1); config?.serverPagination ? load() : render(); });
  $('[data-module-next]')?.addEventListener('click', () => { state.page += 1; config?.serverPagination ? load() : render(); });
  $('[data-module-refresh]')?.addEventListener('click', () => { if (config?.serverPagination) state.page = 1; load(); });
  $('[data-module-export]')?.addEventListener('click', exportExcel);
  addButton?.addEventListener('click', () => openForm());
  form?.addEventListener('submit', saveRecord);
  $('[data-module-dialog-close]')?.addEventListener('click', () => formDialog.close());
  $('[data-module-dialog-cancel]')?.addEventListener('click', () => formDialog.close());
  $('[data-module-details-close]')?.addEventListener('click', () => detailsDialog.close());
  $('[data-module-details-dismiss]')?.addEventListener('click', () => detailsDialog.close());
  coverageForm?.addEventListener('submit', saveCoverage);
  gradeForm?.addEventListener('submit', saveGrade);
  $('[data-module-grade-close]')?.addEventListener('click', () => gradeDialog.close());
  $('[data-module-grade-cancel]')?.addEventListener('click', () => gradeDialog.close());
  $('[data-module-coverage-close]')?.addEventListener('click', () => coverageDialog.close());
  $('[data-module-coverage-cancel]')?.addEventListener('click', () => coverageDialog.close());
  [formDialog, detailsDialog, coverageDialog, gradeDialog].forEach((dialog) => dialog?.addEventListener('click', (event) => {
    if (event.target === dialog) dialog.close();
  }));
  renderFilters();
  load();
})();
