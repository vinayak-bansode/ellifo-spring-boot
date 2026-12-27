(() => {
  const root = document.querySelector("[data-api-path]");
  if (!root) return;

  const $ = (selector, scope = root) => scope.querySelector(selector);
  const loading = $("[data-module-loading]");
  const empty = $("[data-module-empty]");
  const emptyTitle = $("[data-module-empty-title]");
  const emptyCopy = $("[data-module-empty-copy]");
  const dataView = $("[data-module-data-view]");
  const onlineSummary = $("[data-online-test-summary]");
  const wrap = $("[data-module-table-wrap]");
  const head = $("[data-module-head]");
  const body = $("[data-module-body]");
  const feedback = $("[data-module-feedback]");
  const search = $("[data-module-search]");
  const pageSizeInput = $("[data-module-page-size]");
  const addButton = $("[data-module-add]");
  const pagination = $("[data-module-pagination]");
  const homeworkControls = $("[data-homework-controls]");
  const examControls = $("[data-exam-controls]");
  const homeworkCalendar = $("[data-homework-calendar]");
  const homeworkCalendarGrid = $("[data-homework-calendar-grid]");
  const formDialog = document.querySelector("[data-module-dialog]");
  const form = $("[data-module-form]", formDialog);
  const formFields = $("[data-module-dialog-fields]", formDialog);
  const formError = $("[data-module-dialog-error]", formDialog);
  const detailsDialog = document.querySelector("[data-module-details-dialog]");
  const detailsBody = $("[data-module-details-body]", detailsDialog);
  const coverageDialog = document.querySelector(
    "[data-module-coverage-dialog]",
  );
  const coverageForm = $("[data-module-coverage-form]", coverageDialog);
  const coverageError = $("[data-module-coverage-error]", coverageDialog);
  const gradeDialog = document.querySelector("[data-module-grade-dialog]");
  const gradeForm = $("[data-module-grade-form]", gradeDialog);
  const gradeError = $("[data-module-grade-error]", gradeDialog);
  let coverageTarget = null;
  let gradeSubmissionId = null;
  const lookupLabels = { standard_id: new Map(), subject_id: new Map() };

  const field = (name, label, type = "text", options = {}) => ({
    name,
    label,
    type,
    ...options,
  });
  const commonModules = [
    {
      paths: ["/homework"],
      resource: "/homework/class",
      createResource: "/homework/create",
      title: "Homework",
      fields: [
        field("standard_id", "Class", "homework-class", { required: true }),
        field("subject_id", "Subject", "homework-subject", { required: true }),
        field("title", "Title", "text", { required: true }),
        field("description", "Description", "textarea"),
        field("due_date", "Due date", "date", { required: true }),
        field("total_marks", "Total marks", "number"),
        field("submission_type", "Submission type", "select", {
          options: ["SOFT_SUBMISSION", "HARD_SUBMISSION"],
        }),
        field("status", "Status", "select", {
          options: ["DRAFT", "PUBLISHED", "CLOSED"],
        }),
      ],
      actions: [
        { label: "Submissions and grading", submissions: true },
        { label: "Change due date", dueDate: true },
        {
          label: "Send reminder",
          method: "POST",
          path: (row) => `/homework/${row.id}/send-reminder`,
          confirm: "Send a reminder for this homework?",
        },
      ],
    },
    {
      paths: ["/study-materials"],
      resource: "/study-materials/list",
      createResource: "/study-materials/create",
      title: "Study material",
      serverPagination: true,
      filters: [
        field("standard_id", "Class", "lookup", {
          lookupPath: "/standards/list",
          lookupLabel: (row) =>
            [row.class_name ?? row.className ?? row.name, row.section]
              .filter(Boolean)
              .join(" - "),
        }),
        field("subject_id", "Subject", "lookup", {
          lookupPath: "/subjects/list",
          lookupLabel: (row) => row.name ?? row.title ?? `Subject ${row.id}`,
        }),
      ],
      fields: [
        field("standard_id", "Class", "lookup", {
          lookupPath: "/standards/list",
          lookupLabel: (row) =>
            [row.class_name ?? row.className ?? row.name, row.section]
              .filter(Boolean)
              .join(" - "),
          required: true,
        }),
        field("subject_id", "Subject", "lookup", {
          lookupPath: "/subjects/list",
          lookupLabel: (row) => row.name ?? row.title ?? `Subject ${row.id}`,
          required: true,
        }),
        field("title", "Title", "text", { required: true }),
        field("description", "Description", "textarea"),
        field("material_type", "Material type"),
        field("link_url", "Link URL"),
        field("file", "Upload file", "file", {
          uploadPath: "/study-materials/upload",
        }),
        field("file_url", "Existing file URL"),
        field("file_name", "File name"),
      ],
    },
    {
      paths: ["/lesson-plans"],
      resource: "/lesson-plans/list",
      createResource: "/lesson-plans/create",
      title: "Lesson plan",
      filters: [
        field("standard_id", "Class", "lookup", {
          lookupPath: "/standards/list",
          lookupLabel: (row) =>
            [row.class_name ?? row.className ?? row.name, row.section]
              .filter(Boolean)
              .join(" - "),
        }),
        field("subject_id", "Subject", "lookup", {
          lookupPath: "/subjects/list",
          lookupLabel: (row) => row.name ?? row.title ?? `Subject ${row.id}`,
        }),
        field("status", "Status", "select", {
          options: ["DRAFT", "PUBLISHED", "COMPLETED"],
        }),
        field("start_date", "From", "date"),
        field("end_date", "To", "date"),
      ],
      fields: [
        field("standard_id", "Class", "lookup", {
          lookupPath: "/standards/list",
          lookupLabel: (row) =>
            [row.class_name ?? row.className ?? row.name, row.section]
              .filter(Boolean)
              .join(" - "),
          required: true,
        }),
        field("section_id", "Section ID", "number"),
        field("subject_id", "Subject", "lookup", {
          lookupPath: "/subjects/list",
          lookupLabel: (row) => row.name ?? row.title ?? `Subject ${row.id}`,
        }),
        field("teacher_id", "Teacher", "lookup", {
          lookupPath: "/teachers/list",
          lookupLabel: (row) =>
            [row.first_name ?? row.firstName, row.last_name ?? row.lastName]
              .filter(Boolean)
              .join(" ") ||
            row.name ||
            row.email ||
            `Teacher ${row.id}`,
        }),
        field("title", "Title", "text", { required: true }),
        field("description", "Description", "textarea"),
        field("learning_objectives", "Learning objectives", "textarea"),
        field("learning_outcomes", "Learning outcomes", "textarea"),
        field("planned_date", "Planned date", "date", { required: true }),
        field("start_time", "Start time", "time"),
        field("end_time", "End time", "time"),
        field("planned_duration_minutes", "Duration (minutes)", "number"),
        field("items", "Lesson items (JSON)", "json", {
          hint: "Enter a JSON array. Leave blank when no items are needed.",
        }),
      ],
      actions: [
        {
          label: "Publish",
          method: "POST",
          path: (row) => `/lesson-plans/${row.id}/publish`,
          confirm: "Publish this lesson plan?",
        },
        {
          label: "Mark complete",
          method: "POST",
          path: (row) => `/lesson-plans/${row.id}/complete`,
          confirm: "Mark this lesson plan complete?",
        },
      ],
    },
    {
      paths: ["/exams"],
      resource: "/exams/list",
      createResource: "/exams/create",
      title: "Exam",
      filters: [
        field("standard_id", "Class", "lookup", {
          lookupPath: "/standards/list",
          lookupLabel: (row) =>
            [row.class_name ?? row.className ?? row.name, row.section]
              .filter(Boolean)
              .join(" - "),
        }),
        field("subject_id", "Subject", "lookup", {
          lookupPath: "/subjects/list",
          lookupLabel: (row) => row.name ?? row.title ?? `Subject ${row.id}`,
        }),
      ],
      fields: [
        field("academic_year_id", "Academic year ID", "number"),
        field("standard_id", "Class", "lookup", {
          lookupPath: "/standards/list",
          lookupLabel: (row) =>
            [row.class_name ?? row.className ?? row.name, row.section]
              .filter(Boolean)
              .join(" - "),
          required: true,
        }),
        field("subject_id", "Subject", "lookup", {
          lookupPath: "/subjects/list",
          lookupLabel: (row) => row.name ?? row.title ?? `Subject ${row.id}`,
          required: true,
        }),
        field("title", "Title", "text", { required: true }),
        field("exam_code", "Exam code"),
        field("exam_type", "Exam type", "select", {
          required: true,
          options: [
            "UNIT_TEST",
            "MONTHLY",
            "QUARTERLY",
            "HALF_YEARLY",
            "ANNUAL",
            "CUSTOM",
          ],
        }),
        field("description", "Description", "textarea"),
        field("max_marks", "Maximum marks", "number", {
          required: true,
          step: "0.01",
        }),
        field("start_date", "Start date", "date", { required: true }),
        field("end_date", "End date", "date", { required: true }),
        field("result_publish_date", "Result publish date", "date"),
        field("status", "Status", "select", {
          options: ["DRAFT", "ACTIVE", "COMPLETED", "PUBLISHED"],
        }),
      ],
      actions: [
        { label: "Enter marks", results: true },
        {
          label: "Calculate results",
          method: "POST",
          path: (row) => `/exam-results/calculate/${row.id}`,
          confirm: "Calculate result totals for this exam?",
          details: true,
        },
        {
          label: "Publish results",
          method: "POST",
          path: (row) => `/exams/${row.id}/publish-results`,
          confirm: "Publish results for this exam?",
        },
      ],
    },
    {
      paths: [
        "/events",
        "/academic-planner",
        "/academic-planner/list",
        "/academic-planner/form",
        "/academic-planner/detail",
      ],
      resource: "/academic-planner/list",
      createResource: "/academic-planner/create",
      title: "Event or announcement",
      fields: [
        field("type", "Type", "select", {
          required: true,
          options: ["Event", "Announcement", "Holiday", "Other"],
        }),
        field("title", "Title", "text", { required: true }),
        field("body", "Details", "textarea"),
        field("start_date", "Start date", "date"),
        field("end_date", "End date", "date"),
        field("location", "Location"),
        field("priority", "Priority"),
        field("status", "Status"),
        field("color_code", "Color code"),
        field("is_recurring", "Recurring", "checkbox"),
        field("recurrence_rule", "Recurrence rule (JSON)", "json"),
        field("target_audience", "Target audience IDs (JSON array)", "json"),
        field("attachments", "Add attachments", "files", {
          uploadPath: "/academic-planner/attachments/upload",
          fileField: "files",
          accept: ".pdf,.png,.jpg,.jpeg,.doc,.docx",
        }),
      ],
      delete: (row) => ({
        method: "DELETE",
        path: `/academic-planner/delete?ids=${encodeURIComponent(row.id)}`,
      }),
    },
    {
      paths: ["/holidays"],
      resource: "/academic-planner/list",
      createResource: "/academic-planner/create",
      title: "Holiday",
      fixed: { type: "Holiday" },
      fields: [
        field("title", "Holiday name", "text", { required: true }),
        field("body", "Details", "textarea"),
        field("start_date", "Start date", "date"),
        field("end_date", "End date", "date"),
        field("location", "Location"),
        field("status", "Status"),
      ],
      delete: (row) => ({
        method: "DELETE",
        path: `/academic-planner/delete?ids=${encodeURIComponent(row.id)}`,
      }),
    },
    {
      paths: ["/enquiries"],
      resource: "/enquiries/list",
      createResource: "/enquiries/create",
      title: "Enquiry",
      fields: [
        field("first_name", "First name", "text", { required: true }),
        field("last_name", "Last name", "text", { required: true }),
        field("phone", "Phone", "tel", { required: true }),
        field("email", "Email", "email"),
        field("student_name", "Student name"),
        field("enquiry_for_class", "Enquiry for class"),
        field("source", "Source"),
        field("status", "Status"),
        field("notes", "Notes", "textarea"),
        field("form_data", "Additional form data (JSON)", "json"),
      ],
      actions: [
        {
          label: "Convert to admission",
          method: "POST",
          path: (row) => `/enquiries/${row.id}/convert-to-admission`,
          confirm: "Convert this enquiry to an admission?",
        },
      ],
    },
    {
      paths: ["/admissions"],
      resource: "/admissions/list",
      createResource: "/admissions/create",
      title: "Admission",
      fields: [
        field("first_name", "First name", "text", { required: true }),
        field("last_name", "Last name", "text", { required: true }),
        field("phone", "Phone", "tel", { required: true }),
        field("email", "Email", "email"),
        field("date_of_birth", "Date of birth", "date"),
        field("gender", "Gender"),
        field("class_applied", "Class applied"),
        field("status", "Status"),
        field("standard_id", "Class ID", "number"),
        field("source_enquiry_id", "Source enquiry ID", "number"),
        field("notes", "Notes", "textarea"),
        field("form_data", "Additional form data (JSON)", "json"),
      ],
      actions: [
        {
          label: "Convert to student",
          method: "POST",
          path: (row) => `/admissions/${row.id}/convert-to-student`,
          confirm: "Convert this admission to a student?",
        },
      ],
    },
    {
      paths: ["/skills"],
      resource: "/skills/list",
      createResource: "/skills/create",
      title: "Skill",
      filters: [
        field("standard_id", "Class", "lookup", {
          lookupPath: "/standards/list",
          lookupLabel: (row) =>
            [row.class_name ?? row.className ?? row.name, row.section]
              .filter(Boolean)
              .join(" - "),
        }),
        field("subject_id", "Subject", "lookup", {
          lookupPath: "/subjects/list",
          lookupLabel: (row) => row.name ?? row.title ?? `Subject ${row.id}`,
        }),
        field("type", "Type", "select", {
          options: ["Alphabetic", "Behavior", "Numeric"],
        }),
        field("level", "Level", "select", {
          options: ["School", "Class", "Subject"],
        }),
        field("is_active", "Active", "select", { options: ["true", "false"] }),
      ],
      fields: [
        field("name", "Name", "text", { required: true }),
        field("type", "Type", "select", {
          options: ["Alphabetic", "Behavior", "Numeric"],
        }),
        field("level", "Level", "select", {
          options: ["School", "Class", "Subject"],
        }),
        field("standard_id", "Class", "lookup", {
          lookupPath: "/standards/list",
          lookupLabel: (row) =>
            [row.class_name ?? row.className ?? row.name, row.section]
              .filter(Boolean)
              .join(" - "),
        }),
        field("subject_id", "Subject", "lookup", {
          lookupPath: "/subjects/list",
          lookupLabel: (row) => row.name ?? row.title ?? `Subject ${row.id}`,
        }),
        field("description", "Description", "textarea"),
        field("is_active", "Active", "checkbox"),
        field("is_published", "Published", "checkbox"),
        field("options", "Options (JSON array)", "json"),
      ],
      actions: [
        {
          label: "View results",
          method: "GET",
          path: (row) =>
            `/skill-results/list?skill_id=${encodeURIComponent(row.id)}`,
          details: true,
        },
      ],
    },
    {
      paths: ["/online-tests"],
      resource: "/online-tests/list",
      createResource: "/online-tests/create",
      title: "Online test",
      fields: [
        field("standard_id", "Class", "lookup", {
          lookupPath: "/standards/list",
          lookupLabel: (row) =>
            [row.class_name ?? row.className ?? row.name, row.section]
              .filter(Boolean)
              .join(" - "),
          required: true,
        }),
        field("subject_id", "Subject", "lookup", {
          lookupPath: "/subjects/list",
          lookupLabel: (row) => row.name ?? row.title ?? `Subject ${row.id}`,
          required: true,
        }),
        field("title", "Title", "text", { required: true }),
        field("instructions", "Instructions", "textarea"),
        field("duration_minutes", "Duration (minutes)", "number"),
        field("questions", "Questions", "question-builder", { required: true }),
      ],
      filters: [
        field("standard_id", "Class", "lookup", {
          lookupPath: "/standards/list",
          lookupLabel: (row) =>
            [row.class_name ?? row.className ?? row.name, row.section]
              .filter(Boolean)
              .join(" - "),
        }),
        field("subject_id", "Subject", "lookup", {
          lookupPath: "/subjects/list",
          lookupLabel: (row) => row.name ?? row.title ?? `Subject ${row.id}`,
        }),
        field("status", "Status", "select", {
          options: ["DRAFT", "ACTIVE", "CLOSED"],
        }),
      ],
      actions: [
        { label: "Copy share link", copyShareLink: true },
        {
          label: "View results",
          method: "GET",
          path: (row) => `/online-tests/${row.id}/results`,
          details: true,
        },
        { label: "Change test status", statusCycle: true },
      ],
    },
    {
      paths: ["/transport/vehicles"],
      resource: "/transport/vehicles",
      title: "Transport vehicle",
      fields: [
        field("vehicle_number", "Vehicle number"),
        field("name", "Name"),
        field("vehicle_type", "Vehicle type"),
        field("capacity", "Capacity", "number"),
        field("driver_id", "Driver ID", "number"),
        field("helper_name", "Helper name"),
        field("helper_phone", "Helper phone", "tel"),
        field("is_active", "Active", "checkbox"),
      ],
    },
    {
      paths: [
        "/transport/routes",
        "/transport/routes/form",
        "/transport/routes/detail",
      ],
      resource: "/transport/routes",
      title: "Transport route",
      fields: [
        field("name", "Name", "text", { required: true }),
        field("code", "Code"),
        field("description", "Description", "textarea"),
        field("vehicle_id", "Vehicle ID", "number"),
        field("driver_id", "Driver ID", "number"),
        field("is_active", "Active", "checkbox"),
        field("stops", "Stops (JSON array)", "json"),
      ],
    },
    {
      paths: ["/organization/academic-year"],
      resource: "/academic-years/list",
      createResource: "/academic-years/create",
      title: "Academic year",
      fields: [
        field("name", "Name (YYYY-YYYY)", "text", { required: true }),
        field("start_date", "Start date", "date", { required: true }),
        field("end_date", "End date", "date", { required: true }),
        field("is_current", "Current year", "checkbox"),
        field("status", "Status"),
        field("extra_data", "Extra data (JSON)", "json"),
      ],
      actions: [
        {
          label: "Set current",
          method: "PUT",
          path: (row) => `/academic-years/${row.id}/set-current`,
          confirm: "Set this as the current academic year?",
        },
        {
          label: "Clone next year",
          method: "POST",
          path: (row) => `/academic-years/${row.id}/clone-next`,
          confirm: "Clone this year into the next academic year?",
        },
      ],
    },
    {
      paths: ["/fee/fee-structures"],
      resource: "/fee/structure",
      title: "Fee structure",
      fields: [
        field("fee_name", "Fee name", "text", { required: true }),
        field("amount", "Amount", "number", { required: true, step: "0.01" }),
        field("rule", "Rule"),
        field("is_active", "Active", "checkbox"),
      ],
    },
    {
      paths: ["/fee/assign"],
      resource: "/fee/assign/bulk",
      title: "Bulk fee assignment",
      allowEdit: false,
      allowDelete: false,
      fields: [
        field("fee_structure_id", "Fee structure ID", "number", {
          required: true,
        }),
        field("student_ids", "Student IDs (JSON array)", "json", {
          required: true,
        }),
        field("amount", "Amount", "number", { step: "0.01" }),
        field("custom_amount", "Custom amount", "number", { step: "0.01" }),
        field("start_date", "Start date", "date"),
        field("due_date", "Due date", "date"),
        field("installment_name", "Installment name"),
        field("remarks", "Remarks", "textarea"),
      ],
    },
    {
      paths: ["/fee/collection"],
      resource: "/fee/payment",
      title: "Fee payment",
      allowEdit: false,
      allowDelete: false,
      fields: [
        field("student_fee_id", "Student fee ID", "number", { required: true }),
        field("amount", "Amount", "number", { required: true, step: "0.01" }),
        field("payment_date", "Payment date", "date", { required: true }),
        field("payment_mode", "Payment mode", "select", {
          required: true,
          options: [
            "cash",
            "upi",
            "bank_transfer",
            "cheque",
            "card",
            "pg",
            "waive_off",
          ],
        }),
        field("transaction_reference", "Transaction reference"),
        field("notes", "Notes", "textarea"),
      ],
    },
    {
      paths: ["/transport/students"],
      resource: "/transport/assignments",
      title: "Transport assignment",
      allowEdit: false,
      fields: [
        field("student_ids", "Student IDs (JSON array)", "json"),
        field("student_id", "Student ID", "number"),
        field("route_id", "Route ID", "number", { required: true }),
        field("stop_id", "Stop ID", "number"),
        field("trip_type", "Trip type"),
      ],
    },
    {
      paths: ["/transport/trips", "/transport/live", "/transport/trips/detail"],
      exact: true,
      resource: "/transport/trips/start",
      title: "Transport trip",
      allowEdit: false,
      allowDelete: false,
      fields: [
        field("route_id", "Route ID", "number", { required: true }),
        field("trip_type", "Trip type", "select", {
          options: ["PICKUP", "DROP"],
        }),
      ],
      actions: [
        {
          label: "End trip",
          method: "POST",
          path: (row) => `/transport/trips/${row.id}/end`,
          confirm: "End this trip?",
        },
        {
          label: "Cancel trip",
          method: "POST",
          path: (row) => `/transport/trips/${row.id}/cancel`,
          confirm: "Cancel this trip?",
        },
      ],
    },
    {
      paths: ["/transport/my-bus"],
      resource: "/transport/my-transport",
      title: "My transport",
      allowCreate: false,
      allowEdit: false,
      allowDelete: false,
      fields: [],
    },
    {
      paths: ["/organization/configs", "/settings"],
      resource: "/configs/list",
      createResource: "/configs/create",
      title: "Organization configuration",
      fields: [
        field("config_type", "Configuration type", "text", { required: true }),
        field("config_data", "Configuration data (JSON)", "json", {
          required: true,
        }),
        field("description", "Description", "textarea"),
        field("is_active", "Active", "checkbox"),
        field("id", "Configuration ID", "number", { required: true }),
      ],
    },
    {
      paths: ["/syllabus-library", "/syllabus"],
      exact: true,
      resource: "/syllabi/list",
      title: "Syllabus library",
      allowEdit: false,
      allowDelete: false,
      fields: [],
    },
    {
      paths: ["/syllabus-library/assignments"],
      exact: true,
      resource: "/syllabi/mappings/options",
      title: "Syllabus assignments",
      allowEdit: false,
      allowDelete: false,
      fields: [],
    },
    {
      paths: ["/my-syllabus"],
      resource: "/syllabi/viewer/mappings",
      title: "My syllabus",
      allowCreate: false,
      allowEdit: false,
      allowDelete: false,
      fields: [],
    },
    {
      paths: ["/templates"],
      exact: true,
      resource: "/templates/list",
      createResource: "/templates/create",
      title: "Document template",
      fields: [
        field("title", "Title", "text", { required: true }),
        field("type", "Type", "text", { required: true }),
        field("category", "Category", "text", { required: true }),
        field("description", "Description", "textarea"),
        field("image_url", "Image URL"),
        field("display_name", "Display name"),
        field("status", "Status"),
        field("tags", "Tags (JSON array)", "json"),
        field("schema_data", "Template schema (JSON)", "json"),
        field("is_favorite", "Favorite", "checkbox"),
        field("is_premium", "Premium", "checkbox"),
      ],
      actions: [
        {
          label: "Toggle favorite",
          method: "PATCH",
          path: (row) => `/templates/${idOf(row)}/favorite`,
        },
      ],
    },
    {
      paths: [
        "/templates/report-cards",
        "/templates/certificates",
        "/templates/id-cards",
        "/templates/leaving-certificates",
        "/templates/bonafide",
      ],
      resource: "/pdf-generation/organization/documents",
      title: "Generated document",
      allowCreate: false,
      allowEdit: false,
      allowDelete: false,
      fields: [],
    },
    {
      paths: ["/reports"],
      resource: "/reports/list",
      title: "Report",
      allowCreate: false,
      allowEdit: false,
      allowDelete: false,
      actions: [
        {
          label: "Download Excel",
          download: true,
          path: (row) =>
            `/reports/download/${encodeURIComponent(row.key ?? row.report_key ?? row.reportKey ?? "")}`,
        },
      ],
    },
    {
      paths: ["/team"],
      resource: "/users/list",
      createResource: "/users/create",
      title: "Team member",
      updateResource: "/users/update",
      updateMethod: "POST",
      fields: [
        field("first_name", "First name", "text", { required: true }),
        field("last_name", "Last name", "text", { required: true }),
        field("email", "Email", "email", { required: true }),
        field("phone", "Phone", "tel"),
        field("role", "Role", "text", { required: true }),
        field("password", "Temporary password", "password"),
        field("is_active", "Active", "checkbox"),
        field("permissions", "Permissions (JSON)", "json"),
      ],
      editFields: [
        field("first_name", "First name", "text", { required: true }),
        field("last_name", "Last name", "text", { required: true }),
        field("email", "Email", "email", { required: true }),
        field("phone", "Phone", "tel"),
        field("role", "Role", "text", { required: true }),
        field("password", "New password (optional)", "password"),
        field("is_active", "Active", "checkbox"),
        field("permissions", "Permissions (JSON)", "json"),
      ],
      actions: [
        {
          label: "Reset user permissions",
          method: "PUT",
          path: (row) =>
            `/users/${encodeURIComponent(idOf(row))}/permissions/reset`,
          confirm: "Reset this user to the default permissions for their role?",
        },
      ],
      delete: (row) => ({
        method: "DELETE",
        path: `/users/delete?id=${encodeURIComponent(idOf(row))}`,
      }),
    },
    {
      paths: ["/access-control"],
      resource: "/users/permissions/structure",
      title: "Permission structure",
      allowCreate: false,
      allowEdit: false,
      allowDelete: false,
      fields: [],
    },
    {
      paths: ["/profile"],
      resource: "/users/me",
      title: "My profile",
      allowCreate: false,
      allowEdit: false,
      allowDelete: false,
      fields: [],
    },
    {
      paths: ["/organization", "/organization/organization-page"],
      resource: "/organizations",
      updateResource: "/organizations/update",
      updateMethod: "POST",
      title: "Organization profile",
      allowCreate: false,
      allowDelete: false,
      fields: [
        field("name", "School name"),
        field("email", "Email", "email"),
        field("phone", "Phone", "tel"),
        field("website", "Website", "url"),
        field("address", "Address", "textarea"),
        field("city", "City"),
        field("state", "State"),
        field("country", "Country"),
        field("postal_code", "Postal code"),
        field("organization_type", "Organization type"),
        field("udise_code", "UDISE code"),
        field("affiliation_number", "Affiliation number"),
        field("gst_number", "GST number"),
        field("pan_number", "PAN number"),
        field("description", "Description", "textarea"),
      ],
    },
    {
      paths: ["/organization/migration"],
      resource: "/migration/history",
      title: "Migration run",
      allowCreate: false,
      allowEdit: false,
      allowDelete: false,
      actions: [
        {
          label: "Status",
          method: "GET",
          path: (row) => `/migration/${idOf(row)}/status`,
          details: true,
        },
        {
          label: "Report",
          method: "GET",
          path: (row) => `/migration/${idOf(row)}/report`,
          details: true,
        },
        {
          label: "Rollback",
          method: "POST",
          path: (row) => `/migration/${idOf(row)}/rollback`,
          confirm: "Roll back this migration run?",
        },
      ],
    },
  ];

  const pagePath = (root.dataset.pagePath || "").split("?")[0];
  const config = commonModules.find((item) =>
    item.paths.some((path) =>
      item.exact
        ? pagePath === path
        : pagePath === path || pagePath.startsWith(`${path}/`),
    ),
  );
  const state = {
    records: [],
    filtered: [],
    page: 1,
    size: config?.serverPagination ? 20 : Number(pageSizeInput?.value || 10),
    total: 0,
    sortKey: "",
    sortDirection: 1,
    editing: null,
    homeworkView: "calendar",
    homeworkCalendarMode: "month",
    homeworkSelectedDate: new Date(),
    homeworkMonth: new Date(new Date().getFullYear(), new Date().getMonth(), 1),
    homeworkStandardId: "",
    homeworkSubjectId: "",
    homeworkClasses: [],
    homeworkSubjects: [],
  };
  if (config?.serverPagination && pageSizeInput) pageSizeInput.value = "20";
  if (config?.title === "Homework") {
    homeworkControls.hidden = false;
    homeworkControls
      .closest(".module-toolbar")
      ?.classList.add("homework-toolbar");
    homeworkControls.append(addButton);
    $("[data-module-filters]")?.setAttribute("hidden", "");
    if (pageSizeInput) pageSizeInput.closest(".module-page-size").hidden = true;
    const exportButton = $("[data-module-export]");
    if (exportButton) exportButton.hidden = true;
    if (search)
      search.placeholder = "Search by title, class, subject, or description…";
    if (addButton)
      addButton.innerHTML =
        '<i class="iconsax icon-add-copy" aria-hidden="true"></i><span>Create homework</span>';
  }
  if (config?.title === "Exam") {
    state.homeworkView = "calendar";
    examControls.hidden = false;
    examControls.closest(".module-toolbar")?.classList.add("exam-toolbar");
    if (pageSizeInput) pageSizeInput.closest(".module-page-size").hidden = true;
    if (search)
      search.placeholder = "Search exams by title, class, subject, or type…";
    if (addButton)
      addButton.innerHTML =
        '<i class="iconsax icon-add-copy" aria-hidden="true"></i><span>Create exam</span>';
  }

  const readable = (key) =>
    key
      .replace(/([a-z])([A-Z])/g, "$1 $2")
      .replace(/[_-]+/g, " ")
      .replace(/^./, (c) => c.toUpperCase());
  const format = (value) => {
    if (value == null || value === "") return "—";
    if (typeof value === "object")
      return Array.isArray(value) ? `${value.length} items` : "[Details]";
    if (typeof value === "boolean") return value ? "Yes" : "No";
    return String(value);
  };
  const findRows = (value) => {
    if (Array.isArray(value)) return value;
    if (!value || typeof value !== "object") return [];
    for (const key of [
      "data",
      "items",
      "content",
      "results",
      "records",
      "rows",
    ]) {
      if (Array.isArray(value[key])) return value[key];
      if (value[key] && typeof value[key] === "object") {
        const found = findRows(value[key]);
        if (found.length) return found;
      }
    }
    for (const child of Object.values(value)) {
      if (
        Array.isArray(child) &&
        child.every((item) => item && typeof item === "object")
      )
        return child;
    }
    return Object.keys(value).length ? [value] : [];
  };
  const findFieldValue = (record, name) => {
    if (Object.hasOwn(record, name)) return record[name];
    const camel = name.replace(/_([a-z])/g, (_, c) => c.toUpperCase());
    if (Object.hasOwn(record, camel)) return record[camel];
    return "";
  };
  const showFeedback = (message, isError = false) => {
    feedback.textContent = message;
    feedback.classList.toggle("error", isError);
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
    return (
      record.id ??
      record.mapping_id ??
      record.syllabus_mapping_id ??
      record.student_id ??
      record.user_id ??
      record.payment_id
    );
  }
  const apiUrl = (path) => `/api${path.startsWith("/") ? path : `/${path}`}`;
  const filtersRoot = $("[data-module-filters]");
  async function request(path, options = {}) {
    const headers = new Headers(options.headers || {});
    headers.set("Accept", "application/json");
    if (options.body && !(options.body instanceof FormData))
      headers.set("Content-Type", "application/json");
    const response = await fetch(apiUrl(path), {
      credentials: "same-origin",
      ...options,
      headers,
    });
    const payload = await response.json().catch(() => ({}));
    if (!response.ok || payload.success === false)
      throw new Error(
        payload.message || `Request failed (${response.status}).`,
      );
    return payload;
  }

  const isHomework = () => config?.title === "Homework";
  const isExam = () => config?.title === "Exam";
  const classLabel = (item) =>
    [
      item.class_name || item.className || item.name || `Class ${item.id}`,
      item.section,
    ]
      .filter(Boolean)
      .join(" - ");
  const subjectLabel = (item) =>
    item.name || item.subject_name || item.subjectName || `Subject ${item.id}`;
  async function loadHomeworkOptions() {
    if (
      !isHomework() ||
      (state.homeworkClasses.length && state.homeworkSubjects.length)
    )
      return;
    const [classResult, subjectResult] = await Promise.allSettled([
      request("/standards/list"),
      request("/subjects/list"),
    ]);
    if (classResult.status === "fulfilled")
      state.homeworkClasses = findRows(
        classResult.value.data ?? classResult.value,
      )
        .filter((item) => item?.id != null)
        .map((item) => ({ id: String(item.id), label: classLabel(item) }));
    if (subjectResult.status === "fulfilled")
      state.homeworkSubjects = findRows(
        subjectResult.value.data ?? subjectResult.value,
      )
        .filter((item) => item?.id != null)
        .map((item) => ({
          id: String(item.id),
          standardId: item.standard_id ?? item.standardId,
          label: subjectLabel(item),
        }));
    populateHomeworkFilters();
  }
  function populateHomeworkFilters() {
    if (!isHomework()) return;
    const classFilter = $("[data-homework-standard-filter]");
    const subjectFilter = $("[data-homework-subject-filter]");
    if (!classFilter || !subjectFilter) return;
    classFilter.replaceChildren(new Option("All classes", ""));
    state.homeworkClasses.forEach((item) =>
      classFilter.add(new Option(item.label, item.id)),
    );
    classFilter.value = state.homeworkStandardId;
    const chosen = Boolean(state.homeworkStandardId);
    const subjects = state.homeworkSubjects.filter(
      (item) =>
        !chosen ||
        item.standardId == null ||
        String(item.standardId) === state.homeworkStandardId,
    );
    subjectFilter.replaceChildren(
      new Option(chosen ? "All subjects" : "Select a class first", ""),
    );
    subjects.forEach((item) =>
      subjectFilter.add(new Option(item.label, item.id)),
    );
    subjectFilter.disabled = !chosen;
    subjectFilter.value = subjects.some(
      (item) => item.id === state.homeworkSubjectId,
    )
      ? state.homeworkSubjectId
      : "";
  }
  function homeworkStatus(record) {
    const status = String(record.status || "").toUpperCase();
    if (status === "DRAFT") return { label: "Draft", kind: "draft" };
    if (status === "CLOSED") return { label: "Closed", kind: "closed" };
    if (Number(record.submitted_count || 0) > 0)
      return { label: "Submitted", kind: "submitted" };
    const due = new Date(record.due_date || record.dueDate || "");
    if (!Number.isNaN(due.valueOf()) && due.valueOf() < Date.now())
      return { label: "Overdue", kind: "overdue" };
    return { label: "Published", kind: "published" };
  }
  function homeworkDate(
    value,
    options = { month: "short", day: "2-digit", year: "numeric" },
  ) {
    const date = value instanceof Date ? value : new Date(value || "");
    return Number.isNaN(date.valueOf())
      ? "No due date"
      : new Intl.DateTimeFormat(undefined, options).format(date);
  }
  function homeworkTime(value) {
    const raw = String(value || "");
    const date = /^\d{4}-\d{2}-\d{2}$/.test(raw)
      ? new Date(`${raw}T00:00:00`)
      : new Date(raw);
    return Number.isNaN(date.valueOf())
      ? ""
      : new Intl.DateTimeFormat(undefined, {
          hour: "2-digit",
          minute: "2-digit",
        }).format(date);
  }
  function renderHomework() {
    dataView.hidden = false;
    const pageCount = Math.max(
      1,
      Math.ceil(state.filtered.length / state.size),
    );
    state.page = Math.min(state.page, pageCount);
    const start = (state.page - 1) * state.size;
    const rows = state.filtered.slice(start, start + state.size);
    empty.hidden =
      state.filtered.length > 0 || state.homeworkView === "calendar";
    emptyTitle.textContent = state.records.length
      ? "No matching homework"
      : "No homework yet";
    emptyCopy.textContent = state.records.length
      ? "Change the search or class filters and try again."
      : "Create an assignment to add the first homework item.";
    homeworkCalendar.hidden = state.homeworkView !== "calendar";
    wrap.hidden = state.homeworkView !== "list" || !state.filtered.length;
    pagination.hidden = state.homeworkView !== "list" || !state.filtered.length;
    $("[data-module-page-summary]").textContent = state.filtered.length
      ? `Showing ${start + 1}–${Math.min(start + state.size, state.filtered.length)} of ${state.filtered.length}`
      : "Showing 0 homework items";
    $("[data-module-page-label]").textContent =
      `Page ${state.page} of ${pageCount}`;
    $("[data-module-previous]").disabled = state.page <= 1;
    $("[data-module-next]").disabled = state.page >= pageCount;
    document.querySelectorAll("[data-homework-view]").forEach((button) => {
      const active = button.dataset.homeworkView === state.homeworkView;
      button.classList.toggle("active", active);
      button.setAttribute("aria-pressed", String(active));
    });
    head.replaceChildren();
    body.replaceChildren();
    [
      "Title",
      "Class",
      "Subject",
      "Due date",
      "Total marks",
      "Status",
      "Actions",
    ].forEach((label) => {
      const th = document.createElement("th");
      th.textContent = label;
      head.append(th);
    });
    rows.forEach((record) => {
      const row = document.createElement("tr");
      const titleCell = document.createElement("td");
      titleCell.className = "homework-title-cell";
      const title = document.createElement("strong");
      title.textContent = record.title || "Untitled homework";
      titleCell.append(title);
      if (record.description) {
        const description = document.createElement("small");
        description.textContent = record.description;
        titleCell.append(description);
      }
      row.append(titleCell);
      const classCell = document.createElement("td");
      classCell.textContent =
        record.standard_name || record.standardName || "—";
      row.append(classCell);
      const subjectCell = document.createElement("td");
      subjectCell.textContent =
        record.subject_name || record.subjectName || "—";
      row.append(subjectCell);
      const dueCell = document.createElement("td");
      dueCell.textContent = homeworkDate(record.due_date || record.dueDate);
      row.append(dueCell);
      const marksCell = document.createElement("td");
      marksCell.textContent = format(record.total_marks ?? record.totalMarks);
      row.append(marksCell);
      const statusCell = document.createElement("td");
      const status = homeworkStatus(record);
      const badge = document.createElement("span");
      badge.className = `homework-status ${status.kind}`;
      badge.textContent = status.label;
      statusCell.append(badge);
      row.append(statusCell);
      const actions = document.createElement("td");
      actions.className = "module-row-actions homework-row-actions";
      const view = document.createElement("button");
      view.type = "button";
      view.className = "homework-icon-action";
      view.title = "View submissions";
      view.setAttribute("aria-label", "View submissions");
      view.innerHTML =
        '<i class="iconsax icon-eye-copy" aria-hidden="true"></i>';
      view.addEventListener("click", () => showHomeworkSubmissions(record));
      actions.append(view);
      if (config.allowEdit !== false) {
        const edit = document.createElement("button");
        edit.type = "button";
        edit.className = "homework-icon-action";
        edit.title = "Edit homework";
        edit.setAttribute("aria-label", "Edit homework");
        edit.innerHTML =
          '<i class="iconsax icon-edit-copy" aria-hidden="true"></i>';
        edit.addEventListener("click", () => openForm(record));
        actions.append(edit);
      }
      for (const action of config.actions || []) {
        const button = document.createElement("button");
        button.type = "button";
        button.className = "homework-icon-action";
        button.title = action.label;
        button.setAttribute("aria-label", action.label);
        button.textContent = action.submissions
          ? "⋯"
          : action.dueDate
            ? "↻"
            : "↗";
        button.addEventListener("click", () => runAction(action, record));
        actions.append(button);
      }
      if (config.allowDelete !== false) {
        const remove = document.createElement("button");
        remove.type = "button";
        remove.className = "homework-icon-action danger";
        remove.title = "Delete homework";
        remove.setAttribute("aria-label", "Delete homework");
        remove.innerHTML =
          '<i class="iconsax icon-trash-copy" aria-hidden="true"></i>';
        remove.addEventListener("click", () => removeRecord(record));
        actions.append(remove);
      }
      row.append(actions);
      body.append(row);
    });
    if (state.homeworkView === "calendar") renderHomeworkCalendar();
  }
  let homeworkCalendarInstance = null;
  function renderHomeworkCalendar() {
    const heading = $("[data-homework-month]");
    const viewNames = {
      month: "dayGridMonth",
      week: "timeGridWeek",
      day: "timeGridDay",
    };
    const makeEvent = (record) => {
      const rawDate = isExam()
        ? record.end_date ||
          record.endDate ||
          record.start_date ||
          record.startDate
        : record.due_date || record.dueDate;
      const date = rawDate instanceof Date ? rawDate : new Date(rawDate || "");
      if (Number.isNaN(date.valueOf())) return null;
      const status = isExam()
        ? examCalendarStatus(record)
        : homeworkStatus(record);
      return {
        id: String(idOf(record) ?? `${record.title}-${date.toISOString()}`),
        title:
          record.title || (isExam() ? "Untitled exam" : "Untitled homework"),
        start: date,
        allDay: true,
        classNames: [`homework-event-${status.kind}`],
        extendedProps: { record, status },
      };
    };
    const eventContent = (arg) => {
      const record = arg.event.extendedProps.record;
      const status = arg.event.extendedProps.status;
      const card = document.createElement("article");
      card.className = `homework-calendar-card ${status.kind}${isExam() ? " exam-calendar-card" : ""}`;
      const top = document.createElement("div");
      top.className = "homework-calendar-card-top";
      const time = document.createElement("span");
      time.className = "homework-calendar-time";
      time.textContent = isExam()
        ? record.exam_type || record.examType || status.label
        : arg.timeText ||
          homeworkTime(record.due_date || record.dueDate) ||
          "12:00 AM";
      top.append(time);
      const submittedCount = record.submitted_count ?? record.submittedCount;
      const classSize = record.class_size ?? record.classSize;
      if (submittedCount != null) {
        const count = document.createElement("span");
        count.className = "homework-submission-count";
        count.textContent = classSize
          ? `${submittedCount}/${classSize}`
          : String(submittedCount);
        count.title = `${submittedCount} students submitted`;
        top.append(count);
      }
      if (!isExam() && config.allowEdit !== false) {
        const edit = document.createElement("button");
        edit.type = "button";
        edit.className = "homework-pill-action";
        edit.title = "Edit homework";
        edit.setAttribute("aria-label", "Edit homework");
        edit.innerHTML =
          '<i class="iconsax icon-edit-copy" aria-hidden="true"></i>';
        edit.addEventListener("click", (event) => {
          event.stopPropagation();
          openForm(record);
        });
        top.append(edit);
      }
      if (!isExam() && config.allowDelete !== false) {
        const remove = document.createElement("button");
        remove.type = "button";
        remove.className = "homework-pill-action";
        remove.title = "Delete homework";
        remove.setAttribute("aria-label", "Delete homework");
        remove.innerHTML =
          '<i class="iconsax icon-trash-copy" aria-hidden="true"></i>';
        remove.addEventListener("click", (event) => {
          event.stopPropagation();
          removeRecord(record);
        });
        top.append(remove);
      }
      const className = document.createElement("strong");
      className.className = "homework-calendar-class";
      className.textContent =
        record.standard_name ||
        record.standardName ||
        record.class_name ||
        record.className ||
        "Class";
      const title = document.createElement("span");
      title.className = "homework-calendar-title";
      title.textContent = `${record.subject_name || record.subjectName ? `${record.subject_name || record.subjectName} · ` : ""}${record.title || (isExam() ? "Untitled exam" : "Untitled homework")}`;
      title.title = title.textContent;
      card.append(top, className, title);
      return { domNodes: [card] };
    };
    if (!homeworkCalendarInstance) {
      if (!window.FullCalendar?.Calendar) {
        heading.textContent = "Calendar library unavailable";
        homeworkCalendarGrid.replaceChildren();
        return;
      }
      homeworkCalendarInstance = new FullCalendar.Calendar(
        homeworkCalendarGrid,
        {
          initialView: viewNames[state.homeworkCalendarMode] || "dayGridMonth",
          initialDate: state.homeworkSelectedDate,
          firstDay: 1,
          height: "auto",
          headerToolbar: false,
          dayMaxEvents: false,
          expandRows: false,
          fixedWeekCount: false,
          eventDisplay: "block",
          eventContent,
          eventClick: (info) => {
            const record = info.event.extendedProps.record;
            if (isHomework())
              window.location.assign(
                `/homework/detail/${encodeURIComponent(idOf(record))}`,
              );
            else showDetails(record);
          },
          datesSet: (info) => {
            const currentDate = info.view.currentStart;
            state.homeworkSelectedDate = new Date(info.view.calendar.getDate());
            state.homeworkMonth = new Date(
              currentDate.getFullYear(),
              currentDate.getMonth(),
              1,
            );
            state.homeworkCalendarMode =
              info.view.type === "timeGridDay"
                ? "day"
                : info.view.type === "timeGridWeek"
                  ? "week"
                  : "month";
            heading.textContent =
              state.homeworkCalendarMode === "day"
                ? homeworkDate(state.homeworkSelectedDate, {
                    weekday: "long",
                    month: "long",
                    day: "numeric",
                    year: "numeric",
                  })
                : state.homeworkCalendarMode === "week"
                  ? `${homeworkDate(info.view.activeStart, { month: "short", day: "numeric" })} – ${homeworkDate(new Date(info.view.activeEnd.valueOf() - 86400000), { month: "short", day: "numeric", year: "numeric" })}`
                  : new Intl.DateTimeFormat(undefined, {
                      month: "long",
                      year: "numeric",
                    }).format(currentDate);
            document
              .querySelectorAll("[data-homework-calendar-mode]")
              .forEach((button) => {
                const active =
                  button.dataset.homeworkCalendarMode ===
                  state.homeworkCalendarMode;
                button.classList.toggle("active", active);
                button.setAttribute("aria-pressed", String(active));
              });
          },
        },
      );
      homeworkCalendarInstance.render();
    }
    const desiredView = viewNames[state.homeworkCalendarMode] || "dayGridMonth";
    if (homeworkCalendarInstance.view.type !== desiredView)
      homeworkCalendarInstance.changeView(desiredView);
    homeworkCalendarInstance.gotoDate(state.homeworkSelectedDate);
    homeworkCalendarInstance.removeAllEvents();
    homeworkCalendarInstance.addEventSource(
      state.filtered.map(makeEvent).filter(Boolean),
    );
  }

  function examCalendarStatus(record) {
    const value = String(record.status || "").toUpperCase();
    if (value === "DRAFT") return { label: "Draft", kind: "draft" };
    if (value === "COMPLETED" || value === "PUBLISHED")
      return {
        label: value === "PUBLISHED" ? "Results published" : "Completed",
        kind: "submitted",
      };
    return { label: value ? readable(value) : "Scheduled", kind: "published" };
  }

  function render() {
    if (isHomework()) {
      const query = (search?.value || "").trim().toLocaleLowerCase();
      state.filtered = state.records.filter((record) => {
        if (
          state.homeworkStandardId &&
          String(record.standard_id ?? record.standardId) !==
            state.homeworkStandardId
        )
          return false;
        if (
          state.homeworkSubjectId &&
          String(record.subject_id ?? record.subjectId) !==
            state.homeworkSubjectId
        )
          return false;
        const searchable = [
          record.title,
          record.description,
          record.standard_name,
          record.standardName,
          record.subject_name,
          record.subjectName,
          homeworkDate(record.due_date || record.dueDate),
          homeworkStatus(record).label,
        ]
          .join(" ")
          .toLocaleLowerCase();
        return !query || searchable.includes(query);
      });
      renderHomework();
      return;
    }
    if (isExam()) {
      const query = (search?.value || "").trim().toLocaleLowerCase();
      const classValue = $('[data-module-filter="standard_id"]')?.value || "";
      const subjectValue = $('[data-module-filter="subject_id"]')?.value || "";
      state.filtered = state.records.filter((record) => {
        if (
          classValue &&
          String(record.standard_id ?? record.standardId) !== classValue
        )
          return false;
        if (
          subjectValue &&
          String(record.subject_id ?? record.subjectId) !== subjectValue
        )
          return false;
        return (
          !query ||
          [
            record.title,
            record.exam_code,
            record.examCode,
            record.exam_type,
            record.examType,
            record.standard_name,
            record.standardName,
            record.subject_name,
            record.subjectName,
            record.status,
          ]
            .join(" ")
            .toLocaleLowerCase()
            .includes(query)
        );
      });
      const calendarView = state.homeworkView === "calendar";
      homeworkCalendar.hidden = !calendarView;
      wrap.hidden = calendarView || !state.filtered.length;
      pagination.hidden = calendarView || !state.filtered.length;
      empty.hidden = state.filtered.length > 0 || calendarView;
      emptyTitle.textContent = state.records.length
        ? "No matching exams"
        : "No exams scheduled";
      emptyCopy.textContent = state.records.length
        ? "Adjust the filters or search to see exams."
        : "Create an exam to add the first item to the calendar.";
      document.querySelectorAll("[data-homework-view]").forEach((button) => {
        const active = button.dataset.homeworkView === state.homeworkView;
        button.classList.toggle("active", active);
        button.setAttribute("aria-pressed", String(active));
      });
      if (calendarView) {
        dataView.hidden = false;
        renderHomeworkCalendar();
        return;
      }
    }
    if (config?.title === "Online test" && onlineSummary) {
      const count = (status) =>
        state.records.filter(
          (record) => String(record.status || "").toUpperCase() === status,
        ).length;
      onlineSummary.hidden = false;
      onlineSummary.replaceChildren();
      [
        ["All tests", state.records.length],
        ["Active", count("ACTIVE")],
        ["Drafts", count("DRAFT")],
        ["Closed", count("CLOSED")],
      ].forEach(([label, value]) => {
        const card = document.createElement("div");
        card.className = "online-test-stat";
        const number = document.createElement("strong");
        number.textContent = String(value);
        const caption = document.createElement("span");
        caption.textContent = label;
        card.append(number, caption);
        onlineSummary.append(card);
      });
    } else if (onlineSummary) onlineSummary.hidden = true;
    const query = (search?.value || "").trim().toLocaleLowerCase();
    state.filtered = config?.serverPagination
      ? [...state.records]
      : state.records.filter((record) => {
          const matchesFilters = [
            ...(filtersRoot?.querySelectorAll("[data-module-filter]") || []),
          ].every((control) => {
            if (!control.value) return true;
            const recordValue = findFieldValue(
              record,
              control.dataset.moduleFilter,
            );
            return String(recordValue ?? "") === String(control.value);
          });
          const matchesSearch =
            !query ||
            Object.entries(record).some(([key, value]) =>
              `${readable(key)} ${format(value)}`
                .toLocaleLowerCase()
                .includes(query),
            );
          return matchesFilters && matchesSearch;
        });
    if (state.sortKey) {
      state.filtered.sort(
        (a, b) =>
          format(a[state.sortKey]).localeCompare(
            format(b[state.sortKey]),
            undefined,
            { numeric: true },
          ) * state.sortDirection,
      );
    }
    const resultCount = config?.serverPagination
      ? state.total
      : state.filtered.length;
    const pageCount = Math.max(1, Math.ceil(resultCount / state.size));
    state.page = Math.min(state.page, pageCount);
    const start = config?.serverPagination
      ? (state.page - 1) * state.size
      : (state.page - 1) * state.size;
    const pageRows = config?.serverPagination
      ? state.filtered
      : state.filtered.slice(start, start + state.size);
    head.replaceChildren();
    body.replaceChildren();
    const moduleColumns = {
      "Study material": [
        "title",
        "description",
        "standard_id",
        "subject_id",
        "material_type",
        "file_name",
        "link_url",
      ],
      Exam: [
        "title",
        "exam_code",
        "standard_name",
        "subject_name",
        "exam_type",
        "start_date",
        "end_date",
        "status",
        "max_marks",
      ],
      Skill: [
        "name",
        "type",
        "level",
        "standard_id",
        "subject_id",
        "is_active",
        "is_published",
      ],
      "Online test": [
        "title",
        "standard_id",
        "Subject",
        "duration_minutes",
        "status",
        "question_count",
        "total_marks",
      ],
    };
    const keys = [...new Set(state.records.flatMap(Object.keys))].filter(
      (key) => !["extra_data", "schema_data"].includes(key),
    );
    const preferred = [
      "id",
      "name",
      "title",
      "code",
      "status",
      "start_date",
      "date",
      "created_at",
    ];
    keys.sort(
      (a, b) =>
        (preferred.indexOf(a) < 0 ? 100 : preferred.indexOf(a)) -
        (preferred.indexOf(b) < 0 ? 100 : preferred.indexOf(b)),
    );
    const desiredColumns = moduleColumns[config?.title];
    const columns = desiredColumns
      ? desiredColumns.filter((key) =>
          state.records.some(
            (record) =>
              findFieldValue(record, key) !== "" &&
              findFieldValue(record, key) != null,
          ),
        )
      : keys.slice(0, 7);
    for (const key of columns) {
      const th = document.createElement("th");
      th.textContent =
        {
          standard_id: "Class",
          subject_id: "Subject",
          Standard: "Class",
          Subject: "Subject",
        }[key] || readable(key);
      if (!desiredColumns) {
        const sort = document.createElement("button");
        sort.type = "button";
        sort.className = "module-sort";
        sort.textContent = `${readable(key)}${state.sortKey === key ? (state.sortDirection > 0 ? " ↑" : " ↓") : ""}`;
        sort.addEventListener("click", () => {
          state.sortDirection =
            state.sortKey === key ? -state.sortDirection : 1;
          state.sortKey = key;
          render();
        });
        th.replaceChildren(sort);
      }
      head.append(th);
    }
    const actionHead = document.createElement("th");
    actionHead.textContent = "Actions";
    head.append(actionHead);
    for (const record of pageRows) {
      const row = document.createElement("tr");
      for (const key of columns) {
        const cell = document.createElement("td");
        let value = findFieldValue(record, key);
        if (key === "Standard" && value && typeof value === "object")
          value = [value.class_name ?? value.className, value.section]
            .filter(Boolean)
            .join(" - ");
        else if (key === "Subject" && value && typeof value === "object")
          value = value.name ?? value.title ?? "";
        else if (key === "standard_id") {
          const standard = record.Standard || record.standard;
          value =
            record.standard_name ||
            record.standardName ||
            (standard && typeof standard === "object"
              ? [
                  standard.class_name || standard.className || standard.name,
                  standard.section,
                ]
                  .filter(Boolean)
                  .join(" - ")
              : "") ||
            lookupLabels.standard_id.get(String(value)) ||
            (value == null ? "" : `Class ${value}`);
        } else if (key === "subject_id") {
          const subject = record.Subject || record.subject;
          value =
            record.subject_name ||
            record.subjectName ||
            (subject && typeof subject === "object"
              ? subject.name || subject.title || ""
              : "") ||
            lookupLabels.subject_id.get(String(value)) ||
            (value == null ? "" : `Subject ${value}`);
        }
        if (["file_url", "link_url"].includes(key) && value) {
          const link = document.createElement("a");
          link.href = String(value);
          link.target = "_blank";
          link.rel = "noopener noreferrer";
          link.textContent =
            key === "link_url"
              ? "Open link"
              : findFieldValue(record, "file_name") || "Open file";
          cell.append(link);
        } else cell.textContent = format(value);
        row.append(cell);
      }
      const actions = document.createElement("td");
      actions.className = "module-row-actions";
      const view = document.createElement("button");
      view.type = "button";
      view.className = "secondary-button";
      view.textContent = "Details";
      view.addEventListener("click", () => showDetails(record));
      actions.append(view);
      if (config && idOf(record) != null) {
        if (config.allowEdit !== false) {
          const edit = document.createElement("button");
          edit.type = "button";
          edit.className = "secondary-button";
          edit.textContent = "Edit";
          edit.addEventListener("click", () => openForm(record));
          actions.append(edit);
        }
        for (const action of config.actions || []) {
          const button = document.createElement("button");
          button.type = "button";
          button.className = "secondary-button";
          button.textContent = action.label;
          button.addEventListener("click", () => runAction(action, record));
          actions.append(button);
        }
        if (config.allowDelete !== false) {
          const remove = document.createElement("button");
          remove.type = "button";
          remove.className = "secondary-button danger";
          remove.textContent = "Delete";
          remove.addEventListener("click", () => removeRecord(record));
          actions.append(remove);
        }
      }
      row.append(actions);
      body.append(row);
    }
    empty.hidden = resultCount > 0;
    if (!resultCount) {
      emptyTitle.textContent = state.records.length
        ? "No matching records"
        : "No records yet";
      emptyCopy.textContent = state.records.length
        ? "Change the search text and try again."
        : "There are no records for the current account.";
    }
    wrap.hidden = resultCount === 0;
    dataView.hidden = false;
    pagination.hidden = resultCount === 0;
    $("[data-module-page-summary]").textContent = resultCount
      ? `Showing ${start + 1}–${Math.min(start + (config?.serverPagination ? pageRows.length : state.size), resultCount)} of ${resultCount}`
      : "Showing 0 records";
    $("[data-module-page-label]").textContent =
      `Page ${state.page} of ${pageCount}`;
    $("[data-module-previous]").disabled = state.page <= 1;
    $("[data-module-next]").disabled = state.page >= pageCount;
  }

  function renderFilters() {
    if (!filtersRoot) return;
    filtersRoot.replaceChildren();
    for (const definition of config?.filters || []) {
      const label = document.createElement("label");
      label.className = "module-filter";
      const caption = document.createElement("span");
      caption.textContent = definition.label;
      let control;
      if (definition.type === "select" || definition.type === "lookup") {
        control = document.createElement("select");
        const blank = document.createElement("option");
        blank.value = "";
        blank.textContent = "All";
        control.append(blank);
        for (const option of definition.options || []) {
          const item = document.createElement("option");
          item.value = option;
          item.textContent = readable(option);
          control.append(item);
        }
      } else {
        control = document.createElement("input");
        control.type = definition.type || "text";
      }
      control.dataset.moduleFilter = definition.name;
      control.setAttribute("aria-label", definition.label);
      label.append(caption, control);
      filtersRoot.append(label);
      if (definition.type === "lookup") {
        request(definition.lookupPath)
          .then((payload) => {
            const rows = findRows(payload.data ?? payload);
            for (const row of rows) {
              const id = row.id ?? row.standard_id ?? row.subject_id;
              if (id == null) continue;
              if (definition.name in lookupLabels)
                lookupLabels[definition.name].set(
                  String(id),
                  definition.lookupLabel(row) || `${definition.label} ${id}`,
                );
              const option = document.createElement("option");
              option.value = String(id);
              option.textContent =
                definition.lookupLabel(row) || `${definition.label} ${id}`;
              control.append(option);
            }
            if (!dataView.hidden) render();
          })
          .catch(() => {
            control.disabled = true;
            control.title = `${definition.label} filter is unavailable for this role.`;
          });
      }
    }
  }

  async function showDetails(record, forceFetch = false) {
    let details = record;
    if (
      (forceFetch || config?.title === "Lesson plan") &&
      idOf(record) != null
    ) {
      try {
        const response = await request(
          `${config.resource}/${encodeURIComponent(idOf(record))}`,
        );
        details = response.data ?? response;
      } catch (error) {
        showFeedback(
          error.message || "Could not load lesson plan details.",
          true,
        );
        return;
      }
    }
    $("[data-module-details-title]", detailsDialog).textContent =
      `${config?.title || "Record"} ${idOf(details) ?? ""}`.trim();
    detailsBody.replaceChildren();
    if (isHomework()) {
      $("[data-module-details-title]", detailsDialog).textContent =
        details.title || "Homework details";
      const grid = document.createElement("dl");
      grid.className = "homework-details-grid";
      const status = homeworkStatus(details);
      [
        ["Class", details.standard_name || details.standardName || "—"],
        ["Subject", details.subject_name || details.subjectName || "—"],
        ["Due date", homeworkDate(details.due_date || details.dueDate)],
        ["Total marks", format(details.total_marks ?? details.totalMarks)],
        ["Status", status.label],
        [
          "Submissions",
          `${details.submitted_count ?? 0} / ${details.class_size ?? 0}`,
        ],
        ["Description", details.description || "No description"],
      ].forEach(([label, value]) => {
        const group = document.createElement("div");
        const term = document.createElement("dt");
        term.textContent = label;
        const description = document.createElement("dd");
        description.textContent = value;
        group.append(term, description);
        grid.append(group);
      });
      detailsBody.append(grid);
    } else if (config?.title === "Lesson plan")
      renderLessonPlanDetails(details);
    else {
      const pre = document.createElement("pre");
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
      const byStudent = new Map(
        results.map((result) => [
          String(result.student_id ?? result.studentId),
          result,
        ]),
      );
      $("[data-module-details-title]", detailsDialog).textContent =
        `Marks · ${exam.title || `Exam ${idOf(exam)}`}`;
      detailsBody.replaceChildren();
      const maxMarks = Number(exam.max_marks ?? exam.maxMarks ?? 0);
      const note = document.createElement("p");
      note.className = "module-results-note";
      note.textContent =
        maxMarks > 0
          ? `Maximum marks: ${maxMarks}. Blank marks are left unchanged.`
          : "Enter marks for students in this exam roster.";
      detailsBody.append(note);
      const tableWrap = document.createElement("div");
      tableWrap.className = "module-results-wrap";
      const table = document.createElement("table");
      table.className = "module-results-table";
      const head = document.createElement("thead");
      head.innerHTML =
        "<tr><th>Student</th><th>Marks</th><th>Absent</th><th>Comment</th></tr>";
      const body = document.createElement("tbody");
      for (const student of roster) {
        const studentId = student.id ?? student.student_id ?? student.studentId;
        if (studentId == null) continue;
        const saved = byStudent.get(String(studentId)) || {};
        const name =
          [
            student.first_name ?? student.firstName,
            student.last_name ?? student.lastName,
          ]
            .filter(Boolean)
            .join(" ") ||
          student.name ||
          `Student ${studentId}`;
        const row = document.createElement("tr");
        row.dataset.studentId = String(studentId);
        const studentCell = document.createElement("td");
        studentCell.textContent = name;
        const marksCell = document.createElement("td");
        const marks = document.createElement("input");
        marks.className = "form-control";
        marks.type = "number";
        marks.min = "0";
        if (maxMarks > 0) marks.max = String(maxMarks);
        marks.step = "0.01";
        marks.value = saved.marks ?? "";
        marks.dataset.resultMarks = "";
        marksCell.append(marks);
        const absentCell = document.createElement("td");
        const absent = document.createElement("input");
        absent.type = "checkbox";
        absent.checked = Boolean(saved.is_absent ?? saved.isAbsent);
        absent.dataset.resultAbsent = "";
        absentCell.append(absent);
        const commentCell = document.createElement("td");
        const comment = document.createElement("input");
        comment.className = "form-control";
        comment.type = "text";
        comment.value = saved.comment ?? "";
        comment.dataset.resultComment = "";
        commentCell.append(comment);
        row.append(studentCell, marksCell, absentCell, commentCell);
        body.append(row);
      }
      table.append(head, body);
      tableWrap.append(table);
      detailsBody.append(tableWrap);
      const save = document.createElement("button");
      save.type = "button";
      save.className = "btn btn-primary primary-button module-results-save";
      save.textContent = "Save marks";
      save.addEventListener("click", async () => {
        const entries = [];
        for (const row of body.querySelectorAll("tr")) {
          const marksInput = row.querySelector("[data-result-marks]");
          const absentInput = row.querySelector("[data-result-absent]");
          const commentInput = row.querySelector("[data-result-comment]");
          if (!absentInput.checked && !marksInput.value.trim()) continue;
          const marksValue = absentInput.checked ? 0 : marksInput.valueAsNumber;
          if (
            !Number.isFinite(marksValue) ||
            marksValue < 0 ||
            (maxMarks > 0 && marksValue > maxMarks)
          ) {
            marksInput.setCustomValidity(
              `Enter marks between 0 and ${maxMarks}.`,
            );
            marksInput.reportValidity();
            return;
          }
          marksInput.setCustomValidity("");
          entries.push({
            exam_id: Number(idOf(exam)),
            student_id: Number(row.dataset.studentId),
            marks: marksValue,
            max_marks: maxMarks,
            is_absent: absentInput.checked,
            comment: commentInput.value.trim() || null,
          });
        }
        if (!entries.length) {
          showFeedback(
            "Enter marks or mark a student absent before saving.",
            true,
          );
          return;
        }
        if (!maxMarks) {
          showFeedback(
            "This exam does not have a valid maximum mark value.",
            true,
          );
          return;
        }
        save.disabled = true;
        try {
          await request("/exam-results/bulk", {
            method: "POST",
            body: JSON.stringify({ results: entries }),
          });
          detailsDialog.close();
          await load();
          showFeedback(
            `Saved marks for ${entries.length} student${entries.length === 1 ? "" : "s"}.`,
          );
        } catch (error) {
          showFeedback(error.message || "Could not save exam marks.", true);
        } finally {
          save.disabled = false;
        }
      });
      detailsBody.append(save);
      detailsDialog.showModal();
    } catch (error) {
      showFeedback(
        error.message || "Could not load the exam roster and results.",
        true,
      );
    }
  }

  function showHomeworkSubmissions(homework) {
    window.location.assign(
      `/homework/detail/${encodeURIComponent(idOf(homework))}`,
    );
  }

  function openGrade(submission) {
    gradeSubmissionId = idOf(submission);
    $("[data-module-grade-title]", gradeDialog).textContent =
      `Grade · ${submission.student_name || "Student submission"}`;
    gradeForm.elements.namedItem("marks_obtained").value =
      submission.marks_obtained ?? "";
    gradeForm.elements.namedItem("status").value = [
      "APPROVED",
      "REWORK",
      "REJECTED",
    ].includes(submission.status)
      ? submission.status
      : "APPROVED";
    gradeForm.elements.namedItem("feedback").value = submission.feedback ?? "";
    gradeError.hidden = true;
    gradeDialog.showModal();
  }

  async function saveGrade(event) {
    event.preventDefault();
    if (gradeSubmissionId == null || !gradeForm.reportValidity()) return;
    const marks = gradeForm.elements.namedItem("marks_obtained").valueAsNumber;
    if (!Number.isFinite(marks) || marks < 0) {
      gradeError.textContent = "Marks must be zero or greater.";
      gradeError.hidden = false;
      return;
    }
    const button = $("[data-module-grade-save]", gradeDialog);
    button.disabled = true;
    gradeError.hidden = true;
    try {
      await request("/homework/grade", {
        method: "PUT",
        body: JSON.stringify({
          submission_id: Number(gradeSubmissionId),
          marks_obtained: marks,
          feedback: gradeForm.elements.namedItem("feedback").value.trim(),
          status: gradeForm.elements.namedItem("status").value,
        }),
      });
      gradeDialog.close();
      detailsDialog.close();
      await load();
      showFeedback("Homework submission graded.");
    } catch (error) {
      gradeError.textContent = error.message || "Could not save the grade.";
      gradeError.hidden = false;
    } finally {
      button.disabled = false;
    }
  }

  async function changeHomeworkDueDate(homework) {
    const currentDate = String(
      homework.due_date ?? homework.dueDate ?? "",
    ).slice(0, 10);
    const value = prompt("Enter the new due date (YYYY-MM-DD):", currentDate);
    if (value == null) return;
    if (
      !/^\d{4}-\d{2}-\d{2}$/.test(value.trim()) ||
      Number.isNaN(Date.parse(`${value.trim()}T00:00:00`))
    ) {
      showFeedback("Enter a valid date in YYYY-MM-DD format.", true);
      return;
    }
    try {
      await request(
        `/homework/${encodeURIComponent(idOf(homework))}/due-date`,
        {
          method: "PATCH",
          body: JSON.stringify({ due_date: `${value.trim()}T23:59:00` }),
        },
      );
      await load();
      showFeedback("Homework due date updated.");
    } catch (error) {
      showFeedback(error.message || "Could not update the due date.", true);
    }
  }

  async function downloadHomeworkFile(fileId, fileName) {
    try {
      const response = await fetch(
        apiUrl(`/homework/files/${encodeURIComponent(fileId)}`),
        { credentials: "same-origin" },
      );
      if (!response.ok)
        throw new Error(`Download failed (${response.status}).`);
      const url = URL.createObjectURL(await response.blob());
      const link = document.createElement("a");
      link.href = url;
      link.download = fileName || "homework-submission";
      document.body.append(link);
      link.click();
      link.remove();
      URL.revokeObjectURL(url);
    } catch (error) {
      showFeedback(error.message || "Could not download the submission.", true);
    }
  }

  function renderLessonPlanDetails(plan) {
    const summary = document.createElement("dl");
    summary.className = "module-detail-summary";
    for (const [label, value] of [
      ["Status", plan.status],
      ["Planned date", plan.planned_date ?? plan.plannedDate],
      ["Class", plan.class_name ?? plan.className],
      ["Subject", plan.subject_name ?? plan.subjectName],
      ["Teacher", plan.teacher_name ?? plan.teacherName],
      ["Description", plan.description],
    ]) {
      if (value == null || value === "") continue;
      const term = document.createElement("dt");
      term.textContent = label;
      const description = document.createElement("dd");
      description.textContent = format(value);
      summary.append(term, description);
    }
    detailsBody.append(summary);
    const items = plan.items ?? [];
    if (items.length) {
      const heading = document.createElement("h3");
      heading.className = "module-detail-heading";
      heading.textContent = "Lesson items";
      detailsBody.append(heading);
      for (const item of items) {
        const card = document.createElement("article");
        card.className = "module-detail-item";
        const title = document.createElement("strong");
        title.textContent = item.title || "Lesson item";
        const status = document.createElement("span");
        status.className = "module-detail-status";
        status.textContent = readable(
          item.coverage_status ?? item.coverageStatus ?? "NOT_STARTED",
        );
        card.append(title, status);
        if (item.description) {
          const copy = document.createElement("p");
          copy.textContent = item.description;
          card.append(copy);
        }
        const itemId = idOf(item);
        if (itemId != null) {
          const action = document.createElement("button");
          action.type = "button";
          action.className = "btn btn-outline-secondary secondary-button";
          action.textContent = "Record coverage";
          action.addEventListener("click", () => openCoverage(plan, item));
          card.append(action);
        }
        detailsBody.append(card);
      }
    }
    const attachments = plan.attachments ?? [];
    if (attachments.length) {
      const heading = document.createElement("h3");
      heading.className = "module-detail-heading";
      heading.textContent = "Attachments";
      detailsBody.append(heading);
      for (const attachment of attachments) {
        const row = document.createElement("div");
        row.className = "module-detail-attachment";
        const name = document.createElement("span");
        name.textContent =
          attachment.file_name ??
          attachment.title ??
          attachment.url ??
          "Attachment";
        row.append(name);
        if (attachment.id != null && attachment.file_key) {
          const download = document.createElement("button");
          download.type = "button";
          download.className = "btn btn-outline-secondary secondary-button";
          download.textContent = "Download";
          download.addEventListener("click", () =>
            downloadAttachment(plan.id, attachment),
          );
          row.append(download);
        } else if (attachment.url) {
          const open = document.createElement("a");
          open.className = "btn btn-outline-secondary secondary-button";
          open.href = attachment.url;
          open.target = "_blank";
          open.rel = "noopener noreferrer";
          open.textContent = "Open";
          row.append(open);
        }
        detailsBody.append(row);
      }
    }
  }

  function openCoverage(plan, item) {
    coverageTarget = { planId: idOf(plan), itemId: idOf(item) };
    $("[data-module-coverage-title]", coverageDialog).textContent =
      `Coverage: ${item.title || "Lesson item"}`;
    coverageForm.elements.namedItem("coverage_status").value =
      item.coverage_status ?? item.coverageStatus ?? "NOT_STARTED";
    coverageForm.elements.namedItem("covered_minutes").value =
      item.covered_minutes ?? item.coveredMinutes ?? "";
    coverageForm.elements.namedItem("coverage_notes").value =
      item.coverage_notes ?? item.coverageNotes ?? "";
    coverageError.hidden = true;
    coverageDialog.showModal();
  }

  async function saveCoverage(event) {
    event.preventDefault();
    if (!coverageTarget || !coverageForm.reportValidity()) return;
    const button = $("[data-module-coverage-save]", coverageDialog);
    button.disabled = true;
    coverageError.hidden = true;
    const minutesText = coverageForm.elements
      .namedItem("covered_minutes")
      .value.trim();
    const body = {
      coverage_status: coverageForm.elements.namedItem("coverage_status").value,
      covered_minutes: minutesText ? Number(minutesText) : null,
      coverage_notes:
        coverageForm.elements.namedItem("coverage_notes").value.trim() || null,
      covered_at: new Date().toISOString(),
    };
    try {
      await request(
        `${config.resource}/${coverageTarget.planId}/items/${coverageTarget.itemId}/coverage`,
        {
          method: "POST",
          body: JSON.stringify(body),
        },
      );
      coverageDialog.close();
      detailsDialog.close();
      await load();
      showFeedback("Lesson coverage saved.");
    } catch (error) {
      coverageError.textContent =
        error.message || "Could not save lesson coverage.";
      coverageError.hidden = false;
    } finally {
      button.disabled = false;
    }
  }

  async function downloadAttachment(planId, attachment) {
    try {
      const response = await fetch(
        apiUrl(
          `${config.resource}/${planId}/attachments/${attachment.id}/file`,
        ),
        {
          credentials: "same-origin",
          headers: { Accept: "*/*" },
        },
      );
      if (!response.ok) {
        const payload = await response.json().catch(() => ({}));
        throw new Error(
          payload.message || `Download failed (${response.status}).`,
        );
      }
      const url = URL.createObjectURL(await response.blob());
      const link = document.createElement("a");
      link.href = url;
      link.download = attachment.file_name || "lesson-plan-attachment";
      document.body.append(link);
      link.click();
      link.remove();
      URL.revokeObjectURL(url);
    } catch (error) {
      showFeedback(error.message || "Could not download the attachment.", true);
    }
  }

  async function appendFormField(definition, record) {
    const label = document.createElement(
      definition.type === "question-builder" ? "div" : "label",
    );
    label.className = "module-form-field";
    const caption = document.createElement("span");
    caption.textContent = definition.label;
    label.append(caption);
    const value = findFieldValue(record || {}, definition.name);
    let input;
    if (definition.type === "question-builder") {
      input = document.createElement("div");
      input.className = "online-question-builder";
      input.dataset.questionBuilder = "";
      const addQuestion = document.createElement("button");
      addQuestion.type = "button";
      addQuestion.className = "btn btn-outline-secondary secondary-button";
      addQuestion.textContent = "Add question";
      addQuestion.addEventListener("click", () => addQuestionCard(input));
      input.append(addQuestion);
      (Array.isArray(value) ? value : []).forEach((question) =>
        addQuestionCard(input, question),
      );
    } else if (definition.type === "textarea" || definition.type === "json") {
      input = document.createElement("textarea");
      input.rows = definition.type === "json" ? 5 : 3;
      if (definition.type === "json" && value && typeof value === "object")
        input.value = JSON.stringify(value, null, 2);
      else input.value = value == null ? "" : String(value);
    } else if (definition.type === "homework-class") {
      input = document.createElement("select");
      input.append(new Option("Select class", ""));
      state.homeworkClasses.forEach((item) =>
        input.add(new Option(item.label, item.id)),
      );
      input.value = value == null ? "" : String(value);
    } else if (definition.type === "homework-subject") {
      input = document.createElement("select");
      input.append(new Option("Select subject", ""));
      const standardId = form.elements.namedItem("standard_id")?.value || "";
      state.homeworkSubjects
        .filter(
          (item) =>
            !standardId ||
            item.standardId == null ||
            String(item.standardId) === String(standardId),
        )
        .forEach((item) => input.add(new Option(item.label, item.id)));
      input.value = value == null ? "" : String(value);
    } else if (definition.type === "lookup") {
      input = document.createElement("select");
      input.append(new Option(`Select ${definition.label.toLowerCase()}`, ""));
      try {
        const payload = await request(definition.lookupPath);
        findRows(payload.data ?? payload).forEach((row) => {
          const id = row.id ?? row.standard_id ?? row.subject_id;
          if (id != null)
            input.add(
              new Option(
                definition.lookupLabel(row) || `${definition.label} ${id}`,
                String(id),
              ),
            );
        });
      } catch (error) {
        input.disabled = true;
        input.title = error.message || "Options are unavailable";
      }
      input.value = value == null ? "" : String(value);
    } else if (definition.type === "select") {
      input = document.createElement("select");
      const blank = document.createElement("option");
      blank.value = "";
      blank.textContent = "Select";
      input.append(blank);
      for (const option of definition.options || []) {
        const item = document.createElement("option");
        item.value = option;
        item.textContent = readable(option);
        input.append(item);
      }
      input.value = value == null ? "" : String(value);
    } else {
      input = document.createElement("input");
      input.type =
        definition.type === "files" ? "file" : definition.type || "text";
      if (definition.type === "file" || definition.type === "files")
        input.accept = definition.accept || "";
      if (definition.type === "files") {
        input.multiple = true;
        input.dataset.maxFiles = "10";
      } else if (definition.type === "checkbox")
        input.checked = value === true || value === 1 || value === "true";
      else if (definition.type === "date" && value)
        input.value = String(value).slice(0, 10);
      else input.value = value == null ? "" : String(value);
      if (definition.step) input.step = definition.step;
    }
    input.name = definition.name;
    if (
      definition.type === "homework-class" ||
      definition.type === "homework-subject"
    )
      input.dataset.homeworkField = definition.name;
    if (definition.required) input.required = true;
    label.append(input);
    if (definition.hint) {
      const hint = document.createElement("small");
      hint.textContent = definition.hint;
      label.append(hint);
    }
    formFields.append(label);
  }

  function addQuestionCard(container, question = {}) {
    const card = document.createElement("section");
    card.className = "online-question-card";
    const heading = document.createElement("strong");
    heading.textContent = `Question ${container.querySelectorAll(".online-question-card").length + 1}`;
    const remove = document.createElement("button");
    remove.type = "button";
    remove.className = "homework-icon-action danger";
    remove.textContent = "×";
    remove.title = "Remove question";
    remove.addEventListener("click", () => {
      card.remove();
      container
        .querySelectorAll(".online-question-card > strong")
        .forEach((item, index) => {
          item.textContent = `Question ${index + 1}`;
        });
    });
    const top = document.createElement("div");
    top.className = "online-question-card-head";
    top.append(heading, remove);
    const text = document.createElement("textarea");
    text.dataset.questionText = "";
    text.placeholder = "Write the question";
    text.required = true;
    text.value = question.question_text || question.questionText || "";
    const marks = document.createElement("input");
    marks.type = "number";
    marks.min = "1";
    marks.step = "1";
    marks.dataset.questionMarks = "";
    marks.placeholder = "Marks";
    marks.value = question.marks ?? 1;
    const explanation = document.createElement("input");
    explanation.type = "text";
    explanation.dataset.questionExplanation = "";
    explanation.placeholder = "Explanation (optional)";
    explanation.value = question.explanation || "";
    const options = document.createElement("div");
    options.className = "online-question-options";
    const addOption = document.createElement("button");
    addOption.type = "button";
    addOption.className = "btn btn-outline-secondary secondary-button";
    addOption.textContent = "Add option";
    const addOptionRow = (option = {}) => {
      const row = document.createElement("div");
      row.className = "online-question-option";
      const optionText = document.createElement("input");
      optionText.type = "text";
      optionText.placeholder = "Option text";
      optionText.dataset.optionText = "";
      optionText.required = true;
      optionText.value = option.option_text || option.optionText || "";
      const correct = document.createElement("input");
      correct.type = "checkbox";
      correct.dataset.optionCorrect = "";
      correct.checked = option.is_correct === true || option.isCorrect === true;
      const caption = document.createElement("span");
      caption.textContent = "Correct";
      const deleteOption = document.createElement("button");
      deleteOption.type = "button";
      deleteOption.textContent = "Remove";
      deleteOption.className = "online-option-remove";
      deleteOption.addEventListener("click", () => row.remove());
      row.append(optionText, correct, caption, deleteOption);
      options.insertBefore(row, addOption);
    };
    (Array.isArray(question.options) ? question.options : []).forEach(
      addOptionRow,
    );
    if (!question.options?.length) {
      addOptionRow();
      addOptionRow();
    }
    addOption.addEventListener("click", () => addOptionRow());
    card.append(top, text, marks, explanation, options, addOption);
    container.insertBefore(card, container.firstChild);
  }

  async function openForm(record = null) {
    if (!config) return;
    if (isHomework()) await loadHomeworkOptions();
    state.editing = record;
    form.reset();
    formFields.replaceChildren();
    formError.hidden = true;
    $("[data-module-dialog-title]", formDialog).textContent =
      `${record ? "Edit" : "Add"} ${config.title}`;
    $("[data-module-dialog-save]", formDialog).textContent = record
      ? "Save changes"
      : "Create";
    for (const definition of record && config.editFields
      ? config.editFields
      : config.fields) {
      if (config.fixed && Object.hasOwn(config.fixed, definition.name))
        continue;
      await appendFormField(definition, record);
    }
    if (isHomework()) {
      const classSelect = form.elements.namedItem("standard_id");
      const subjectSelect = form.elements.namedItem("subject_id");
      classSelect?.addEventListener("change", () => {
        subjectSelect.replaceChildren(new Option("Select subject", ""));
        state.homeworkSubjects
          .filter(
            (item) =>
              item.standardId == null ||
              String(item.standardId) === String(classSelect.value),
          )
          .forEach((item) =>
            subjectSelect.add(new Option(item.label, item.id)),
          );
        subjectSelect.value = "";
      });
    }
    formDialog.showModal();
  }

  function formPayload() {
    const data = { ...(config.fixed || {}) };
    for (const definition of state.editing && config.editFields
      ? config.editFields
      : config.fields) {
      if (config.fixed && Object.hasOwn(config.fixed, definition.name))
        continue;
      const input = form.elements.namedItem(definition.name);
      if (definition.type === "question-builder") {
        const editor = formFields.querySelector("[data-question-builder]");
        const cards = [
          ...(editor?.querySelectorAll(".online-question-card") || []),
        ];
        if (!cards.length)
          throw new Error("Add at least one question to the online test.");
        data.questions = cards.map((card, index) => {
          const options = [...card.querySelectorAll(".online-question-option")]
            .map((row) => ({
              option_text: row.querySelector("[data-option-text]").value.trim(),
              is_correct: row.querySelector("[data-option-correct]").checked,
            }))
            .filter((option) => option.option_text);
          if (options.length < 2)
            throw new Error(
              `Question ${index + 1} needs at least two options.`,
            );
          if (!options.some((option) => option.is_correct))
            throw new Error(
              `Choose a correct option for question ${index + 1}.`,
            );
          return {
            question_text: card
              .querySelector("[data-question-text]")
              .value.trim(),
            marks: Number(
              card.querySelector("[data-question-marks]").value || 1,
            ),
            explanation:
              card.querySelector("[data-question-explanation]").value.trim() ||
              null,
            options,
          };
        });
        continue;
      }
      if (!input) continue;
      if (definition.type === "file" || definition.type === "files") continue;
      let value;
      if (definition.type === "checkbox") value = input.checked;
      else if (definition.type === "json") {
        if (!input.value.trim()) continue;
        try {
          value = JSON.parse(input.value);
        } catch {
          throw new Error(`${definition.label} must contain valid JSON.`);
        }
      } else if (
        ["number", "lookup", "homework-class", "homework-subject"].includes(
          definition.type,
        )
      )
        value = input.value.trim() === "" ? null : Number(input.value);
      else value = input.value.trim() === "" ? null : input.value.trim();
      if (
        value !== null ||
        definition.required ||
        definition.type === "checkbox"
      )
        data[definition.name] = value;
    }
    return data;
  }

  async function uploadFormFiles(data) {
    for (const definition of state.editing && config.editFields
      ? config.editFields
      : config.fields) {
      if (definition.type === "files") {
        const input = form.elements.namedItem(definition.name);
        const files = [...(input?.files || [])];
        if (files.length > 10)
          throw new Error("Choose no more than 10 attachments.");
        const existing = findFieldValue(state.editing || {}, definition.name);
        data[definition.name] = Array.isArray(existing) ? [...existing] : [];
        if (!files.length) continue;
        const body = new FormData();
        files.forEach((file) =>
          body.append(definition.fileField || "files", file),
        );
        const result = await request(definition.uploadPath, {
          method: "POST",
          body,
        });
        const uploaded = result.data?.data ?? result.data ?? [];
        if (!Array.isArray(uploaded))
          throw new Error(
            "The server returned an invalid attachment response.",
          );
        data[definition.name].push(...uploaded);
        continue;
      }
      if (definition.type !== "file") continue;
      const input = form.elements.namedItem(definition.name);
      const file = input?.files?.[0];
      if (!file) continue;
      const body = new FormData();
      body.append(definition.fileField || "file", file);
      const result = await request(definition.uploadPath, {
        method: "POST",
        body,
      });
      const uploaded = result.data?.data ?? result.data ?? result;
      for (const key of ["file_url", "file_name", "file_type", "file_size"]) {
        if (uploaded[key] != null) data[key] = uploaded[key];
      }
    }
    return data;
  }

  async function saveRecord(event) {
    event.preventDefault();
    if (!form.reportValidity()) return;
    const button = $("[data-module-dialog-save]", formDialog);
    button.disabled = true;
    formError.hidden = true;
    try {
      const data = await uploadFormFiles(formPayload());
      const recordId = state.editing ? idOf(state.editing) : null;
      const path =
        recordId == null
          ? typeof config.createResource === "function"
            ? config.createResource(data)
            : config.createResource || config.resource
          : `${config.updateResource || config.resource}/${encodeURIComponent(recordId)}`;
      if (recordId != null && config.updateMethod === "POST")
        data.id = recordId;
      const saved = await request(
        recordId != null && config.updateMethod === "POST"
          ? config.updateResource || config.resource
          : path,
        {
          method:
            recordId == null
              ? config.createMethod || "POST"
              : config.updateMethod || "PUT",
          body: JSON.stringify(data),
        },
      );
      formDialog.close();
      await load();
      showFeedback(
        `${config.title} ${recordId == null ? "created" : "updated"} successfully.`,
      );
      if (config.title === "Fee payment") {
        const receiptUrl =
          saved.data?.receipt_pdf_url ?? saved.data?.receiptPdfUrl;
        if (receiptUrl) {
          const link = document.createElement("a");
          link.href = receiptUrl;
          link.target = "_blank";
          link.rel = "noopener";
          link.className = "module-receipt-link";
          link.textContent = "Open fee receipt PDF";
          feedback.append(" ", link);
        } else {
          showFeedback(
            "Payment was recorded, but the API did not return a receipt URL.",
            true,
          );
        }
      }
    } catch (error) {
      formError.textContent = error.message || "Could not save this record.";
      formError.hidden = false;
    } finally {
      button.disabled = false;
    }
  }

  async function removeRecord(record) {
    if (
      !confirm(
        `Delete this ${config.title.toLowerCase()}? This cannot be undone.`,
      )
    )
      return;
    try {
      const operation = config.delete
        ? config.delete(record)
        : {
            method: "DELETE",
            path: `${config.resource}/${encodeURIComponent(idOf(record))}`,
          };
      await request(operation.path, { method: operation.method });
      await load();
      showFeedback(`${config.title} deleted.`);
    } catch (error) {
      showFeedback(error.message || "Could not delete this record.", true);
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
      if (action.statusCycle) {
        const current = String(record.status || "DRAFT").toUpperCase();
        const next =
          current === "ACTIVE"
            ? "CLOSED"
            : current === "CLOSED"
              ? "DRAFT"
              : "ACTIVE";
        await request(
          `/online-tests/${encodeURIComponent(idOf(record))}/status`,
          { method: "PATCH", body: JSON.stringify({ status: next }) },
        );
        await load();
        showFeedback(`Online test status changed to ${readable(next)}.`);
        return;
      }
      if (action.copyShareLink) {
        if (!record.public_token && !record.publicToken)
          throw new Error(
            "This test does not have a share token yet. Activate it first.",
          );
        const link = `${window.location.origin}/public/online-test/${encodeURIComponent(record.public_token || record.publicToken)}`;
        await navigator.clipboard.writeText(link);
        showFeedback("Online test share link copied.");
        return;
      }
      const path = action.path(record);
      if (action.download) {
        const response = await fetch(apiUrl(path), {
          credentials: "same-origin",
          headers: { Accept: "*/*" },
        });
        if (!response.ok) {
          const payload = await response.json().catch(() => ({}));
          throw new Error(
            payload.message || `Download failed (${response.status}).`,
          );
        }
        const blob = await response.blob();
        const url = URL.createObjectURL(blob);
        const link = document.createElement("a");
        link.href = url;
        link.download = `${(record.key ?? record.report_key ?? record.reportKey ?? "report").toString().replace(/[^a-z0-9_-]+/gi, "-")}.xlsx`;
        document.body.append(link);
        link.click();
        link.remove();
        URL.revokeObjectURL(url);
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
    const keys = [...new Set(records.flatMap(Object.keys))].filter(
      (key) => !["extra_data", "schema_data"].includes(key),
    );
    const table = document.createElement("table");
    const header = document.createElement("tr");
    for (const key of keys) {
      const cell = document.createElement("th");
      cell.textContent = readable(key);
      header.append(cell);
    }
    table.append(header);
    for (const record of records) {
      const row = document.createElement("tr");
      for (const key of keys) {
        const cell = document.createElement("td");
        cell.textContent = format(record[key]);
        row.append(cell);
      }
      table.append(row);
    }
    const html = `<html><head><meta charset="utf-8"></head><body>${table.outerHTML}</body></html>`;
    const blob = new Blob([`\ufeff${html}`], {
      type: "application/vnd.ms-excel;charset=utf-8",
    });
    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    link.download = `${(config?.title || "records").toLowerCase().replace(/[^a-z0-9]+/g, "-")}.xls`;
    document.body.append(link);
    link.click();
    link.remove();
    URL.revokeObjectURL(url);
  }

  const syllabusLibraryView = $("[data-syllabus-library]");
  const syllabusMappingView = $("[data-syllabus-mapping]");
  const syllabusViewerView = $("[data-syllabus-viewer]");
  let syllabusRows = [];
  let syllabusSelected = null;
  let syllabusTreeData = [];
  let lessonPlanCalendarInstance = null;
  let lessonPlanCalendarMode = "week";
  const isSyllabusLibrary = () => config?.title === "Syllabus library";
  const isSyllabusMapping = () => config?.title === "Syllabus assignments";
  const isSyllabusViewer = () => config?.title === "My syllabus";
  const responseData = (result) => result?.data?.data ?? result?.data ?? result;
  const syllabusName = (row) =>
    row.subject_name || row.subjectName || row.title || "Untitled subject";
  const syllabusCourse = (row) => row.class_name || row.className || "General";
  function showSyllabusSurface(kind) {
    dataView.hidden = false;
    if (wrap) wrap.hidden = true;
    if (pagination) pagination.hidden = true;
    if (search) search.closest(".module-search").hidden = true;
    if (filtersRoot) filtersRoot.hidden = true;
    if (pageSizeInput) pageSizeInput.closest(".module-page-size").hidden = true;
    const exportControl = $("[data-module-export]");
    if (exportControl) exportControl.hidden = true;
    if (addButton) addButton.hidden = true;
    if (syllabusLibraryView) syllabusLibraryView.hidden = kind !== "library";
    if (syllabusMappingView) syllabusMappingView.hidden = kind !== "mapping";
    if (syllabusViewerView) syllabusViewerView.hidden = kind !== "viewer";
  }
  function appendTreeItems(target, items, syllabusId, mappingId = null) {
    target.replaceChildren();
    if (!items?.length) {
      const note = document.createElement("div");
      note.className = "syllabus-plan-empty";
      note.textContent = "No chapters have been added yet.";
      target.append(note);
      return;
    }
    items.forEach((item) => {
      const chapter = document.createElement("article");
      chapter.className = "syllabus-chapter";
      const header = document.createElement("header");
      const title = document.createElement("span");
      title.textContent = `${item.title || "Chapter"}${item.estimated_minutes ? ` · ${item.estimated_minutes} min` : ""}`;
      header.append(title);
      if (isSyllabusLibrary()) {
        const add = document.createElement("button");
        add.type = "button";
        add.className = "secondary-button";
        add.textContent = "+ Topic";
        add.addEventListener("click", async () => {
          const name = prompt("Topic name");
          if (!name?.trim()) return;
          try {
            await request(`/syllabi/${syllabusId}/items`, {
              method: "POST",
              body: JSON.stringify({
                title: name.trim(),
                item_type: "TOPIC",
                parent_id: item.id,
              }),
            });
            await loadSyllabusTree(syllabusId);
          } catch (error) {
            showFeedback(error.message, true);
          }
        });
        header.append(add);
      }
      chapter.append(header);
      const topics = document.createElement("div");
      topics.className = "syllabus-topic-list";
      (item.children || []).forEach((topic) => {
        const row = document.createElement("div");
        row.className = "syllabus-topic";
        const button = document.createElement("button");
        button.type = "button";
        button.textContent = topic.title || "Topic";
        button.addEventListener("click", async () => {
          try {
            const result = await request(
              `/syllabi/${syllabusId}/items/${topic.id}/blocks${mappingId ? `?mapping_id=${mappingId}` : ""}`,
            );
            const blocks = findRows(responseData(result));
            topics
              .querySelectorAll(".syllabus-block")
              .forEach((node) => node.remove());
            blocks.forEach((block) => {
              const content = document.createElement("div");
              content.className = "syllabus-block";
              content.textContent =
                block.body_html ||
                block.bodyHtml ||
                block.title ||
                block.url ||
                block.block_type ||
                "Content block";
              row.append(content);
            });
          } catch (error) {
            showFeedback(error.message, true);
          }
        });
        row.append(button);
        topics.append(row);
      });
      chapter.append(topics);
      target.append(chapter);
    });
  }
  async function loadSyllabusTree(
    id,
    mappingId = null,
    target = $("[data-syllabus-tree]"),
  ) {
    const result = await request(
      `/syllabi/${id}/tree${mappingId ? `?mapping_id=${mappingId}` : ""}`,
    );
    const tree = responseData(result);
    syllabusTreeData = tree.items || [];
    appendTreeItems(target, syllabusTreeData, id, mappingId);
    const meta = tree.syllabus || {};
    const heading = isSyllabusViewer()
      ? $("[data-syllabus-viewer-title]")
      : $("[data-syllabus-title]");
    if (heading)
      heading.textContent = `${meta.class_name || "General"} · ${meta.subject_name || meta.title || "Syllabus"}`;
    const description = $("[data-syllabus-description]");
    if (description)
      description.textContent =
        meta.description || "Browse chapters and topics in this syllabus.";
  }
  async function loadSyllabusLibrary() {
    showSyllabusSurface("library");
    const result = await request("/syllabi/list?page=1&limit=100");
    syllabusRows = findRows(responseData(result)).filter(
      (row) => String(row.status || "ACTIVE").toUpperCase() !== "ARCHIVED",
    );
    const courses = [...new Set(syllabusRows.map(syllabusCourse))].sort(
      (a, b) => a.localeCompare(b, undefined, { numeric: true }),
    );
    const select = $("[data-syllabus-course]");
    const previous = select.value;
    select.replaceChildren(
      ...courses.map((course) => new Option(course, course)),
    );
    if (courses.includes(previous)) select.value = previous;
    const renderSubjects = () => {
      const currentCourse = select.value;
      const rows = syllabusRows.filter(
        (row) => syllabusCourse(row) === currentCourse,
      );
      const list = $("[data-syllabus-subject-list]");
      list.replaceChildren();
      rows.forEach((row) => {
        const button = document.createElement("button");
        button.type = "button";
        button.className = `syllabus-subject-option${String(row.id) === String(syllabusSelected?.id) ? " active" : ""}`;
        button.textContent = syllabusName(row);
        button.addEventListener("click", async () => {
          syllabusSelected = row;
          renderSubjects();
          try {
            await loadSyllabusTree(row.id);
          } catch (error) {
            showFeedback(error.message, true);
          }
        });
        list.append(button);
      });
      if (
        rows.length &&
        !rows.some((row) => String(row.id) === String(syllabusSelected?.id))
      ) {
        syllabusSelected = rows[0];
        renderSubjects();
        loadSyllabusTree(rows[0].id).catch((error) =>
          showFeedback(error.message, true),
        );
      }
      if (!rows.length) {
        syllabusSelected = null;
        $("[data-syllabus-tree]").replaceChildren();
        $("[data-syllabus-title]").textContent = "No subject in this course";
      }
    };
    select.onchange = renderSubjects;
    renderSubjects();
    $("[data-syllabus-add-course]").onclick = async () => {
      const standardId = prompt("Enter the class ID for this course");
      const courseName = prompt("Course name");
      if (!standardId || !courseName) return;
      try {
        await request("/syllabi/class-courses", {
          method: "POST",
          body: JSON.stringify({
            standard_id: Number(standardId),
            course_name: courseName,
            academic_year_id:
              Number(
                document.querySelector("[data-academic-year-id]")?.value,
              ) || undefined,
          }),
        });
        await loadSyllabusLibrary();
      } catch (error) {
        showFeedback(error.message, true);
      }
    };
    $("[data-syllabus-add-subject]").onclick = async () => {
      const subject = prompt("Subject name");
      if (!subject?.trim()) return;
      const course = select.value;
      try {
        const saved = await request("/syllabi/create", {
          method: "POST",
          body: JSON.stringify({
            title: `${course} ${subject.trim()}`,
            class_name: course === "General" ? "" : course,
            subject_name: subject.trim(),
            status: "ACTIVE",
          }),
        });
        syllabusSelected = responseData(saved);
        await loadSyllabusLibrary();
      } catch (error) {
        showFeedback(error.message, true);
      }
    };
    const addChapter = $("[data-syllabus-add-topic]");
    addChapter.hidden = false;
    addChapter.textContent = "+ Add chapter";
    addChapter.onclick = async () => {
      if (!syllabusSelected) return;
      const title = prompt("Chapter name");
      if (!title?.trim()) return;
      try {
        await request(`/syllabi/${syllabusSelected.id}/items`, {
          method: "POST",
          body: JSON.stringify({ title: title.trim(), item_type: "CHAPTER" }),
        });
        await loadSyllabusTree(syllabusSelected.id);
      } catch (error) {
        showFeedback(error.message, true);
      }
    };
  }
  async function loadSyllabusMapping() {
    showSyllabusSurface("mapping");
    const [optionsResult, listResult] = await Promise.all([
      request("/syllabi/mappings/options"),
      request("/syllabi/list?page=1&limit=100"),
    ]);
    const options = responseData(optionsResult);
    const available = findRows(responseData(listResult));
    const container = $("[data-syllabus-mapping-classes]");
    container.replaceChildren();
    const assignments = [];
    (options.classes || []).forEach((group) => {
      const standard = group.standard || {};
      const section = document.createElement("section");
      section.className = "syllabus-assignment";
      const title = document.createElement("h4");
      title.textContent =
        [standard.class_name, standard.section].filter(Boolean).join(" - ") ||
        `Class ${standard.id}`;
      section.append(title);
      const grid = document.createElement("div");
      grid.className = "syllabus-assignment-grid";
      (group.subjects || []).forEach((subject) => {
        const field = document.createElement("label");
        field.className = "syllabus-assignment-subject";
        const label = document.createElement("span");
        label.textContent = subject.name || `Subject ${subject.id}`;
        const select = document.createElement("select");
        select.className = "syllabus-mapping-select";
        select.dataset.standardId = standard.id;
        select.dataset.subjectId = subject.id;
        select.add(new Option("Not assigned", ""));
        available
          .filter(
            (row) => String(row.status || "").toUpperCase() !== "ARCHIVED",
          )
          .forEach((row) =>
            select.add(
              new Option(
                `${syllabusCourse(row)} · ${syllabusName(row)}`,
                row.id,
              ),
            ),
          );
        const current = subject.mappings?.[0];
        if (current) select.value = String(current.syllabus_id);
        select.dataset.mappingId = current?.id || "";
        field.append(label, select);
        grid.append(field);
      });
      section.append(grid);
      container.append(section);
    });
    $("[data-syllabus-mapping-refresh]").onclick = () =>
      loadSyllabusMapping().catch((error) => showFeedback(error.message, true));
    const save = document.createElement("button");
    save.type = "button";
    save.className = "primary-button";
    save.textContent = "Save assignments";
    save.addEventListener("click", async () => {
      try {
        const selects = [...container.querySelectorAll("select")];
        const creates = new Map();
        for (const select of selects) {
          const mappingId = select.dataset.mappingId;
          const original = mappingId
            ? (options.classes || [])
                .flatMap((x) => x.subjects || [])
                .flatMap((subject) => subject.mappings || [])
                .find((mapping) => String(mapping.id) === mappingId)
            : null;
          if (original && String(original.syllabus_id) === String(select.value))
            continue;
          if (original)
            await request(
              `/syllabi/mappings/${original.id}/retire?confirm=true`,
              { method: "POST" },
            );
          if (!select.value) continue;
          const syllabusId = Number(select.value),
            pair = {
              standard_id: Number(select.dataset.standardId),
              subject_id: Number(select.dataset.subjectId),
            };
          const group = creates.get(syllabusId) || [];
          group.push(pair);
          creates.set(syllabusId, group);
        }
        for (const [syllabusId, pairs] of creates)
          await request("/syllabi/mappings", {
            method: "POST",
            body: JSON.stringify({
              syllabus_id: syllabusId,
              assignments: pairs,
            }),
          });
        await loadSyllabusMapping();
        showFeedback("Syllabus assignments saved.");
      } catch (error) {
        showFeedback(error.message, true);
      }
    });
    container.prepend(save);
  }
  async function loadSyllabusViewer() {
    showSyllabusSurface("viewer");
    const result = await request("/syllabi/viewer/mappings");
    const rows = findRows(responseData(result));
    const list = $("[data-syllabus-viewer-classes]");
    list.replaceChildren();
    const groups = new Map();
    rows.forEach((row) => {
      const standard = row.standard || {};
      const label =
        [
          standard.class_name || row.class_name || row.standard_name,
          standard.section || row.section,
        ]
          .filter(Boolean)
          .join(" - ") || `Class ${row.standard_id}`;
      const values = groups.get(label) || [];
      values.push(row);
      groups.set(label, values);
    });
    groups.forEach((items, label) => {
      const button = document.createElement("button");
      button.type = "button";
      button.className = "syllabus-viewer-class";
      button.textContent = `${label} · ${items.length} subjects`;
      button.addEventListener("click", () => {
        list
          .querySelectorAll(".active")
          .forEach((x) => x.classList.remove("active"));
        button.classList.add("active");
        const first = items[0];
        const target = $("[data-syllabus-viewer-tree]");
        loadSyllabusTree(first.syllabus_id, first.id, target).catch((error) =>
          showFeedback(error.message, true),
        );
      });
      list.append(button);
    });
    if (!rows.length)
      list.innerHTML =
        '<div class="syllabus-plan-empty">No syllabus has been assigned to your classes.</div>';
  }
  const isLessonPlan = () => config?.title === "Lesson plan";
  function lessonPlanStatus(record) {
    const status = String(record.status || "DRAFT").toLowerCase();
    return ["published", "completed"].includes(status) ? status : "draft";
  }
  const lessonPlanDate = (value) => {
    if (!value) return null;
    const [year, month, day] = String(value)
      .slice(0, 10)
      .split("-")
      .map(Number);
    return year && month && day ? new Date(year, month - 1, day) : null;
  };
  const lessonPlanIso = (date) =>
    `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, "0")}-${String(date.getDate()).padStart(2, "0")}`;
  const lessonPlanViewName = (mode) =>
    ({
      day: "timeGridDay",
      week: "timeGridWeek",
      month: "dayGridMonth",
      list: "listWeek",
    })[mode] || "timeGridWeek";
  function lessonPlanTimetableEvents(entries, start, end) {
    const days = {
      SUNDAY: 0,
      MONDAY: 1,
      TUESDAY: 2,
      WEDNESDAY: 3,
      THURSDAY: 4,
      FRIDAY: 5,
      SATURDAY: 6,
    };
    const plans = state.filtered || [];
    const events = [];
    entries
      .filter(
        (entry) =>
          entry &&
          entry.active !== false &&
          !entry.is_cancelled &&
          !entry.cancelled,
      )
      .forEach((entry) => {
        const explicitDate =
          entry.specific_date ||
          entry.specificDate ||
          entry.override_date ||
          entry.overrideDate;
        const dates = [];
        if (explicitDate) {
          const date = lessonPlanDate(explicitDate);
          if (date && date >= start && date < end) dates.push(date);
        } else {
          const weekday =
            days[
              String(entry.day_of_week || entry.dayOfWeek || "").toUpperCase()
            ];
          if (weekday == null) return;
          for (
            let date = new Date(start);
            date < end;
            date.setDate(date.getDate() + 1)
          )
            if (date.getDay() === weekday) dates.push(new Date(date));
        }
        dates.forEach((date) => {
          const iso = lessonPlanIso(date);
          const startTime = String(
            entry.start_time || entry.startTime || "09:00",
          ).slice(0, 5);
          const endTime = String(entry.end_time || entry.endTime || "").slice(
            0,
            5,
          );
          const standardId =
            entry.standard_id ?? entry.standardId ?? entry.Standard?.id;
          const subjectId =
            entry.subject_id ?? entry.subjectId ?? entry.Subject?.id;
          const linkedPlan = plans.some((plan) => {
            if (
              String(plan.timetable_id || "") === String(entry.id || "") &&
              String(plan.planned_date || "").slice(0, 10) === iso
            )
              return true;
            if (
              String(plan.standard_id) !== String(standardId) ||
              String(plan.subject_id || "") !== String(subjectId || "") ||
              String(plan.planned_date || "").slice(0, 10) !== iso
            )
              return false;
            const planStart = String(plan.start_time || "").slice(0, 5);
            return !planStart || planStart === startTime;
          });
          if (linkedPlan) return;
          const standard = entry.Standard || {};
          const subject = entry.Subject || {};
          const teacher = entry.User || {};
          const className = [
            standard.class_name || standard.className || "Class",
            standard.section,
          ]
            .filter(Boolean)
            .join(" - ");
          const teacherName = [
            teacher.first_name || teacher.firstName,
            teacher.last_name || teacher.lastName,
          ]
            .filter(Boolean)
            .join(" ");
          events.push({
            id: `timetable-${entry.id}-${iso}`,
            title: `${entry.period_name || entry.periodName || "Timetable slot"} · ${subject.name || "Subject"}`,
            start: `${iso}T${startTime}:00`,
            end: endTime ? `${iso}T${endTime}:00` : undefined,
            classNames: ["lesson-plan-timetable-slot"],
            editable: false,
            extendedProps: {
              timetable: entry,
              date: iso,
              standardId,
              subjectId,
              teacherId: entry.user_id ?? entry.userId ?? teacher.id,
              className,
              teacherName,
              subjectName: subject.name || "Subject",
            },
          });
        });
      });
    return events;
  }
  function renderLessonPlanPage() {
    const surface = $("[data-lesson-plan-view]");
    surface.hidden = false;
    dataView.hidden = false;
    addButton.hidden = false;
    addButton.textContent = "Create lesson plan";
    if (wrap) wrap.hidden = true;
    if (pagination) pagination.hidden = true;
    if (search) search.closest(".module-search").hidden = true;
    if (filtersRoot) filtersRoot.hidden = true;
    if (pageSizeInput) pageSizeInput.closest(".module-page-size").hidden = true;
    const exportControl = $("[data-module-export]");
    if (exportControl) exportControl.hidden = true;
    const classSelect = $("[data-lesson-plan-class]"),
      subjectSelect = $("[data-lesson-plan-subject]"),
      teacherSelect = $("[data-lesson-plan-teacher]"),
      statusSelect = $("[data-lesson-plan-status]");
    const options = (selector, label, rows, getLabel) => {
      const select = $(selector);
      const old = select.value;
      select.replaceChildren(
        new Option(label, ""),
        ...rows
          .filter((x) => x.id != null)
          .map((x) => new Option(getLabel(x), x.id)),
      );
      if ([...select.options].some((o) => o.value === old)) select.value = old;
    };
    const applyFilters = () => {
      state.filtered = state.records.filter(
        (row) =>
          (!classSelect.value ||
            String(row.standard_id) === classSelect.value) &&
          (!subjectSelect.value ||
            String(row.subject_id) === subjectSelect.value) &&
          (!teacherSelect.value ||
            String(row.teacher_id) === teacherSelect.value) &&
          (!statusSelect.value ||
            String(row.status).toUpperCase() === statusSelect.value),
      );
      if (state.homeworkView === "list") {
        $("[data-lesson-plan-calendar]").hidden = true;
        const list = $("[data-lesson-plan-list]");
        list.hidden = false;
        list.replaceChildren();
        if (!state.filtered.length) {
          list.innerHTML =
            '<div class="syllabus-plan-empty">No lesson plans match these filters.</div>';
          return;
        }
        const table = document.createElement("table");
        table.className = "syllabus-plan-list";
        table.innerHTML =
          "<thead><tr><th>Date</th><th>Lesson</th><th>Class</th><th>Subject</th><th>Teacher</th><th>Status</th><th></th></tr></thead>";
        const tbody = document.createElement("tbody");
        state.filtered.forEach((row) => {
          const tr = document.createElement("tr");
          [
            row.planned_date,
            row.title,
            row.standard_name,
            row.subject_name,
            row.teacher_name,
            readable(row.status || "DRAFT"),
          ].forEach((v) => {
            const td = document.createElement("td");
            td.textContent = format(v);
            tr.append(td);
          });
          const action = document.createElement("td");
          const view = document.createElement("button");
          view.type = "button";
          view.className = "secondary-button";
          view.textContent = "Details";
          view.addEventListener("click", () => showDetails(row));
          action.append(view);
          tr.append(action);
          tbody.append(tr);
        });
        table.append(tbody);
        list.append(table);
        return;
      }
      $("[data-lesson-plan-list]").hidden = true;
      const calendarRoot = $("[data-lesson-plan-calendar]");
      calendarRoot.hidden = false;
      if (!window.FullCalendar?.Calendar) {
        calendarRoot.innerHTML =
          '<div class="syllabus-plan-empty">The calendar could not load. Use the list view or refresh this page.</div>';
        return;
      }
      if (!lessonPlanCalendarInstance) {
        lessonPlanCalendarInstance = new FullCalendar.Calendar(calendarRoot, {
          initialView: "timeGridWeek",
          firstDay: 1,
          height: "auto",
          headerToolbar: {
            left: "prev,next today",
            center: "title",
            right: "dayGridMonth,timeGridWeek,timeGridDay,listWeek",
          },
          nowIndicator: true,
          selectable: true,
          eventClick: (info) => showDetails(info.event.extendedProps.record),
          select: (info) => {
            openForm().then(() => {
              const dateField = form.elements.namedItem("planned_date");
              if (dateField) dateField.value = info.startStr.slice(0, 10);
              const startField = form.elements.namedItem("start_time");
              if (startField && info.startStr.includes("T"))
                startField.value = info.startStr.slice(11, 16);
            });
          },
          events: [],
        });
        lessonPlanCalendarInstance.render();
      }
      lessonPlanCalendarInstance.removeAllEvents();
      lessonPlanCalendarInstance.addEventSource(
        state.filtered
          .map((row) => {
            const date = row.planned_date || row.plannedDate;
            if (!date) return null;
            const startTime = row.start_time || row.startTime || "09:00";
            const endTime = row.end_time || row.endTime || "";
            const start = `${String(date).slice(0, 10)}T${String(startTime).slice(0, 5)}:00`;
            let end = endTime
              ? `${String(date).slice(0, 10)}T${String(endTime).slice(0, 5)}:00`
              : null;
            return {
              id: String(idOf(row)),
              title: `${row.title || "Lesson"} · ${row.standard_name || "Class"}${row.subject_name ? ` · ${row.subject_name}` : ""}`,
              start,
              end,
              classNames: [`lesson-plan-${lessonPlanStatus(row)}`],
              extendedProps: { record: row },
            };
          })
          .filter(Boolean),
      );
    };
    Promise.allSettled([
      request("/standards/list"),
      request("/subjects/list"),
      request("/teachers/list"),
    ]).then(([classes, subjects, teachers]) => {
      if (classes.status === "fulfilled")
        options(
          "[data-lesson-plan-class]",
          "All classes",
          findRows(responseData(classes.value)),
          classLabel,
        );
      if (subjects.status === "fulfilled")
        options(
          "[data-lesson-plan-subject]",
          "All subjects",
          findRows(responseData(subjects.value)),
          subjectLabel,
        );
      if (teachers.status === "fulfilled")
        options(
          "[data-lesson-plan-teacher]",
          "All teachers",
          findRows(responseData(teachers.value)),
          (x) =>
            [x.first_name || x.firstName, x.last_name || x.lastName]
              .filter(Boolean)
              .join(" ") ||
            x.name ||
            x.email ||
            `Teacher ${x.id}`,
        );
      [classSelect, subjectSelect, teacherSelect, statusSelect].forEach(
        (control) => (control.onchange = applyFilters),
      );
      applyFilters();
    });
    surface.querySelectorAll("[data-homework-view]").forEach(
      (button) =>
        (button.onclick = () => {
          state.homeworkView = button.dataset.homeworkView;
          surface
            .querySelectorAll("[data-homework-view]")
            .forEach((b) => b.classList.toggle("active", b === button));
          applyFilters();
        }),
    );
  }
  async function loadLessonPlans() {
    const result = await request("/lesson-plans/list?page=1&limit=100");
    state.records = findRows(responseData(result));
    state.total = Number(result.pagination?.total || state.records.length);
    renderLessonPlanPage();
  }

  async function load() {
    const unavailableReason = root.dataset.unavailableReason;
    if (unavailableReason) {
      showEmpty("Feature unavailable", unavailableReason);
      loading.hidden = true;
      return;
    }
    loading.hidden = false;
    empty.hidden = true;
    dataView.hidden = true;
    feedback.hidden = true;
    try {
      if (isSyllabusLibrary()) {
        await loadSyllabusLibrary();
        loading.hidden = true;
        return;
      }
      if (isSyllabusMapping()) {
        await loadSyllabusMapping();
        loading.hidden = true;
        return;
      }
      if (isSyllabusViewer()) {
        await loadSyllabusViewer();
        loading.hidden = true;
        return;
      }
      if (isLessonPlan()) {
        await loadLessonPlans();
        loading.hidden = true;
        return;
      }
      if (isHomework()) await loadHomeworkOptions();
      let requestPath = root.dataset.apiPath;
      if (config?.serverPagination || config?.filters?.length) {
        const [path, existingQuery = ""] = requestPath.split("?", 2);
        const params = new URLSearchParams(existingQuery);
        if (config.serverPagination) {
          params.set("page", String(state.page));
          params.set("limit", String(state.size));
          if (search?.value.trim()) params.set("search", search.value.trim());
          else params.delete("search");
        }
        for (const control of filtersRoot?.querySelectorAll(
          "[data-module-filter]",
        ) || []) {
          if (control.value)
            params.set(control.dataset.moduleFilter, control.value);
          else params.delete(control.dataset.moduleFilter);
        }
        requestPath = `${path}?${params.toString()}`;
      }
      const response = await fetch(apiUrl(requestPath), {
        headers: { Accept: "application/json" },
        credentials: "same-origin",
      });
      const payload = await response.json().catch(() => ({}));
      if (!response.ok || payload.success === false)
        throw new Error(
          payload.message || `Could not load records (${response.status}).`,
        );
      const data = payload.data ?? payload;
      state.records = findRows(data).filter(
        (item) => item && typeof item === "object" && !Array.isArray(item),
      );
      const totalValue =
        payload.pagination?.total ??
        data?.pagination?.total ??
        payload.meta?.total;
      state.total = Number.isFinite(Number(totalValue))
        ? Number(totalValue)
        : state.records.length;
      addButton.hidden = !config || config.allowCreate === false;
      render();
      const pagePath = root.dataset.pagePath;
      const formRoute =
        pagePath === "/academic-planner/form" ||
        pagePath === "/transport/routes/form";
      const detailRoute =
        pagePath === "/academic-planner/detail" ||
        pagePath === "/transport/routes/detail" ||
        pagePath === "/transport/trips/detail";
      if (formRoute && !root.dataset.routeHandled) {
        root.dataset.routeHandled = "true";
        const recordId = root.dataset.recordId;
        if (!recordId) openForm();
        else {
          try {
            const record = state.records.find(
              (item) => String(idOf(item)) === recordId,
            );
            if (record) openForm(record);
            else if (pagePath === "/academic-planner/form") {
              const result = await request(
                `/academic-planner/${encodeURIComponent(recordId)}`,
              );
              openForm(result.data ?? result);
            } else
              showFeedback(
                "That transport route could not be found in the current school account.",
                true,
              );
          } catch (error) {
            showFeedback(
              error.message || "Could not load this event or announcement.",
              true,
            );
          }
        }
      } else if (detailRoute && !root.dataset.routeHandled) {
        root.dataset.routeHandled = "true";
        const recordId = root.dataset.recordId;
        const record =
          state.records.find((item) => String(idOf(item)) === recordId) ||
          state.records[0];
        if (record && pagePath === "/academic-planner/detail")
          await showDetails({ id: Number(recordId) }, true);
        else if (record) await showDetails(record);
        else showFeedback("Choose an event or announcement to view.", true);
      }
    } catch (error) {
      showEmpty(
        "Could not load this page",
        error.message || "The data service is unavailable. Try again.",
      );
      showFeedback(error.message || "Request failed.", true);
    } finally {
      loading.hidden = true;
    }
  }

  let searchTimer;
  search?.addEventListener("input", () => {
    state.page = 1;
    if (config?.serverPagination) {
      clearTimeout(searchTimer);
      searchTimer = setTimeout(load, 250);
    } else render();
  });
  $("[data-homework-standard-filter]")?.addEventListener("change", (event) => {
    state.homeworkStandardId = event.target.value;
    state.homeworkSubjectId = "";
    state.page = 1;
    populateHomeworkFilters();
    render();
  });
  $("[data-homework-subject-filter]")?.addEventListener("change", (event) => {
    state.homeworkSubjectId = event.target.value;
    state.page = 1;
    render();
  });
  document.querySelectorAll("[data-homework-view]").forEach((button) => {
    if (button.closest("[data-lesson-plan-view]")) return;
    button.addEventListener("click", () => {
      state.homeworkView = button.dataset.homeworkView;
      render();
    });
  });
  document.querySelectorAll("[data-homework-calendar-mode]").forEach((button) =>
    button.addEventListener("click", () => {
      state.homeworkCalendarMode = button.dataset.homeworkCalendarMode;
      if (homeworkCalendarInstance)
        homeworkCalendarInstance.changeView(
          { month: "dayGridMonth", week: "timeGridWeek", day: "timeGridDay" }[
            state.homeworkCalendarMode
          ],
        );
      else renderHomeworkCalendar();
    }),
  );
  $("[data-homework-previous]")?.addEventListener("click", () =>
    homeworkCalendarInstance?.prev(),
  );
  $("[data-homework-next]")?.addEventListener("click", () =>
    homeworkCalendarInstance?.next(),
  );
  $("[data-homework-today]")?.addEventListener("click", () =>
    homeworkCalendarInstance?.today(),
  );
  filtersRoot?.addEventListener("change", () => {
    state.page = 1;
    load();
  });
  pageSizeInput?.addEventListener("change", () => {
    state.size = Math.max(1, Number(pageSizeInput.value) || 10);
    state.page = 1;
    config?.serverPagination ? load() : render();
  });
  $("[data-module-previous]")?.addEventListener("click", () => {
    state.page = Math.max(1, state.page - 1);
    config?.serverPagination ? load() : render();
  });
  $("[data-module-next]")?.addEventListener("click", () => {
    state.page += 1;
    config?.serverPagination ? load() : render();
  });
  $("[data-module-refresh]")?.addEventListener("click", () => {
    if (config?.serverPagination) state.page = 1;
    load();
  });
  $("[data-module-export]")?.addEventListener("click", exportExcel);
  addButton?.addEventListener("click", () => openForm());
  form?.addEventListener("submit", saveRecord);
  $("[data-module-dialog-close]")?.addEventListener("click", () =>
    formDialog.close(),
  );
  $("[data-module-dialog-cancel]")?.addEventListener("click", () =>
    formDialog.close(),
  );
  $("[data-module-details-close]")?.addEventListener("click", () =>
    detailsDialog.close(),
  );
  $("[data-module-details-dismiss]")?.addEventListener("click", () =>
    detailsDialog.close(),
  );
  coverageForm?.addEventListener("submit", saveCoverage);
  gradeForm?.addEventListener("submit", saveGrade);
  $("[data-module-grade-close]")?.addEventListener("click", () =>
    gradeDialog.close(),
  );
  $("[data-module-grade-cancel]")?.addEventListener("click", () =>
    gradeDialog.close(),
  );
  $("[data-module-coverage-close]")?.addEventListener("click", () =>
    coverageDialog.close(),
  );
  $("[data-module-coverage-cancel]")?.addEventListener("click", () =>
    coverageDialog.close(),
  );
  [formDialog, detailsDialog, coverageDialog, gradeDialog].forEach((dialog) =>
    dialog?.addEventListener("click", (event) => {
      if (event.target === dialog) dialog.close();
    }),
  );
  renderFilters();
  load();
})();
