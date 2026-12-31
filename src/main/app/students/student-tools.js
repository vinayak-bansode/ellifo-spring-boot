(() => {
  const root = document.querySelector("[data-tool-mode]");
  if (!root) return;

  const mode = root.dataset.toolMode;
  const $ = (selector, scope = root) => scope.querySelector(selector);
  const $$ = (selector, scope = root) => [...scope.querySelectorAll(selector)];
  const state = {
    classes: [],
    preview: null,
    mapping: [],
    moveStudents: [],
    selected: new Set(),
    electives: [],
    electiveSubjects: [],
    original: new Map(),
    enrolled: new Map(),
  };
  const api = (path) => `/api${path.startsWith("/") ? path : `/${path}`}`;

  async function request(path, options = {}) {
    const headers = new Headers(options.headers || {});
    headers.set("Accept", "application/json");
    if (options.body && !(options.body instanceof FormData))
      headers.set("Content-Type", "application/json");
    const response = await fetch(api(path), {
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

  function rowsOf(value) {
    if (Array.isArray(value)) return value;
    if (!value || typeof value !== "object") return [];
    for (const key of ["data", "items", "students", "content"]) {
      if (Array.isArray(value[key])) return value[key];
      if (value[key] && typeof value[key] === "object") {
        const rows = rowsOf(value[key]);
        if (rows.length) return rows;
      }
    }
    return [];
  }

  function message(text, error = false) {
    if (window.showToast) {
      window.showToast(text, error ? "error" : "success");
    }
  }

  function classLabel(item) {
    const name =
      item.class_name ?? item.className ?? item.name ?? `Class ${item.id}`;
    return [name, item.section, item.stream].filter(Boolean).join(" - ");
  }

  function fillClasses(select, includeAllLabel = null) {
    if (!select) return;
    const first = select.options[0];
    select.replaceChildren();
    const blank = document.createElement("option");
    blank.value = "";
    blank.textContent = includeAllLabel || first?.textContent || "Select class";
    select.append(blank);
    for (const item of state.classes) {
      const option = document.createElement("option");
      option.value = String(item.id);
      option.textContent = classLabel(item);
      select.append(option);
    }
  }

  async function loadClasses() {
    const payload = await request("/standards/list");
    state.classes = rowsOf(payload.data ?? payload);
    for (const selector of [
      "[data-import-class]",
      "[data-template-class]",
      "[data-export-class]",
      "[data-move-from]",
      "[data-move-to]",
      "[data-elective-class]",
    ]) {
      fillClasses($(selector));
      if (selector === "[data-export-class]") $(selector)?.add(new Option("All classes (current academic year)", "0"), 1);
    }
  }

  async function loadElectiveClassChoices() {
    const payload = await request("/subjects/list");
    state.electiveSubjects = rowsOf(payload.data ?? payload).filter(
      (subject) =>
        (subject.is_elective ?? subject.elective) === true ||
        (subject.is_elective ?? subject.elective) === 1,
    );
    const available = new Set(
      state.electiveSubjects.map((subject) => Number(subject.standard_id ?? subject.standardId)),
    );
    const select = $("[data-elective-class]");
    const placeholder = document.createElement("option");
    placeholder.value = "";
    placeholder.textContent = available.size ? "Select class" : "No classes have elective subjects";
    select.replaceChildren(placeholder);
    state.classes
      .filter((item) => available.has(Number(item.id)))
      .forEach((item) => {
        const option = document.createElement("option");
        option.value = String(item.id);
        option.textContent = classLabel(item);
        select.append(option);
      });
    if (!available.size) {
      $("[data-elective-message]").textContent = "No class has an elective subject. Mark a subject as elective on the Subjects page first.";
    }
  }

  function normalize(value) {
    return String(value ?? "")
      .toLowerCase()
      .replace(/[^a-z0-9]/g, "");
  }
  const aliases = {
    full_name: [
      "name",
      "studentname",
      "fullname",
      "nameofstudent",
      "studentfullname",
    ],
    first_name: ["firstname", "fname", "givenname"],
    middle_name: ["middlename", "mname"],
    last_name: ["lastname", "surname", "lname"],
    phone: [
      "phone",
      "mobile",
      "mobileno",
      "mobilenumber",
      "phoneno",
      "contactno",
    ],
    email: ["email", "emailid", "mail"],
    date_of_birth: ["dob", "dateofbirth", "birthdate"],
    gender: ["gender", "sex"],
    roll_number: ["rollno", "rollnumber"],
    registration_number: ["regno", "registrationnumber", "grno", "grnumber"],
    admission_number: ["admissionno", "admissionnumber"],
    admission_date: ["admissiondate", "dateofadmission"],
    class_name: ["class", "std", "standard", "grade", "classname"],
    section: ["section", "div", "division"],
    stream: ["stream", "faculty"],
    parent_name: ["parentname", "guardianname"],
    parent_phone: ["parentphone", "parentmobile", "guardianphone"],
    parent_email: ["parentemail", "guardianemail"],
    father_name: ["fathername"],
    father_phone: ["fatherphone"],
    father_email: ["fatheremail"],
    mother_name: ["mothername"],
    mother_phone: ["motherphone"],
    mother_email: ["motheremail"],
    aadhar_number: ["aadhar", "aadhaar", "aadharno", "uid"],
    address: ["address", "residentialaddress"],
    city: ["city"],
    state: ["state"],
    postal_code: ["pincode", "pin", "zipcode"],
    blood_group: ["bloodgroup"],
  };
  const fieldLabel = (name) =>
    name === "full_name"
      ? "Full name (split automatically)"
      : name.replaceAll("_", " ").replace(/^./, (c) => c.toUpperCase());

  function initialMapping(headers, fields) {
    const available = new Set([...fields, "full_name"]);
    const used = new Set();
    return headers
      .map((header) => {
        const key = normalize(header);
        let match = [...available].find((field) => normalize(field) === key);
        if (!match)
          match = Object.entries(aliases).find(
            ([field, values]) => available.has(field) && values.includes(key),
          )?.[0];
        if (match && !used.has(match)) {
          used.add(match);
          return match;
        }
        return "";
      })
      .map((value) =>
        value === "full_name" && used.has("first_name") && used.has("last_name")
          ? ""
          : value,
      );
  }

  async function readImport(file) {
    if (!file) return;
    const label = $("[data-file-label]");
    if (label) label.textContent = `Reading ${file.name}…`;
    try {
      const form = new FormData();
      form.append("file", file);
      const payload = await request("/student-import-export/preview", {
        method: "POST",
        body: form,
      });
      state.preview = payload.data;
      if (!state.preview?.rows?.length)
        throw new Error("The spreadsheet has no student rows to import.");
      const fields = [
        ...(state.preview.fields || []),
        ...(!$("[data-import-class]").value
          ? state.preview.class_fields || []
          : []),
      ];
      state.mapping = initialMapping(state.preview.headers || [], fields);
      if (label) {
        label.textContent = `${file.name} · ${state.preview.total_rows} rows`;
      }
      renderImport();
    } catch (error) {
      state.preview = null;
      $("[data-import-workspace]").hidden = true;
      if (label) label.textContent = "Choose an Excel or CSV file";
      message(error.message || "Could not read the spreadsheet.", true);
    }
  }

  function mappedRows() {
    const targetClass = $("[data-import-class]").value;
    return (state.preview?.rows || [])
      .map((source) => {
        const row = {};
        state.mapping.forEach((field, column) => {
          if (
            !field ||
            source[column] == null ||
            String(source[column]).trim() === ""
          )
            return;
          const value = String(source[column]).trim();
          if (field === "full_name") {
            const parts = value.split(/\s+/).filter(Boolean);
            if (parts.length) row.first_name = parts[0];
            if (parts.length > 1) row.last_name = parts[parts.length - 1];
            if (parts.length > 2)
              row.middle_name = parts.slice(1, -1).join(" ");
          } else if (field === "gender") {
            const gender =
              {
                m: "MALE",
                male: "MALE",
                boy: "MALE",
                f: "FEMALE",
                female: "FEMALE",
                girl: "FEMALE",
              }[value.toLowerCase()] || "OTHER";
            row.gender = gender;
          } else row[field] = value;
        });
        if (targetClass) {
          delete row.class_name;
          delete row.section;
          delete row.stream;
        }
        return row;
      })
      .filter((row) => Object.keys(row).length);
  }

  function renderImport() {
    const preview = state.preview;
    $("[data-import-workspace]").hidden = false;
    $("[data-import-count]").textContent =
      `${preview.total_rows} rows${preview.truncated ? " · preview limited to first 100" : ""}`;
    const mappingBody = $("[data-import-mapping]");
    mappingBody.replaceChildren();
    const choices = [
      "",
      "full_name",
      ...(preview.fields || []),
      ...(!$("[data-import-class]").value ? preview.class_fields || [] : []),
    ];
    (preview.headers || []).forEach((header, index) => {
      const tr = document.createElement("tr");
      const name = document.createElement("td");
      name.textContent = header || `Column ${index + 1}`;
      const selectCell = document.createElement("td");
      const select = document.createElement("select");
      select.className = "form-select";
      select.dataset.mappingColumn = String(index);
      for (const field of choices) {
        const option = document.createElement("option");
        option.value = field;
        option.textContent = field ? fieldLabel(field) : "Ignore column";
        select.append(option);
      }
      select.value = state.mapping[index] || "";
      selectCell.append(select);
      const sample = document.createElement("td");
      sample.textContent =
        (preview.rows || [])
          .slice(0, 3)
          .map((row) => row[index] ?? "")
          .filter(Boolean)
          .join(" · ") || "—";
      tr.append(name, selectCell, sample);
      mappingBody.append(tr);
    });
    renderImportPreview();
  }

  function renderImportPreview() {
    const rows = mappedRows();
    const mapped = state.mapping.filter(Boolean);
    const hasName =
      mapped.includes("full_name") ||
      (mapped.includes("first_name") && mapped.includes("last_name"));
    const problems = [
      ...(!hasName ? ["Map a full name, or both first and last name."] : []),
      ...(!mapped.includes("phone") ? ["Map the phone column."] : []),
    ];
    const checks = $("[data-import-checks]");
    checks.classList.toggle("error", problems.length > 0 || rows.length === 0);
    checks.textContent = problems.length
      ? problems.join(" ")
      : state.preview.truncated
        ? "The source contains more rows than the 100-row import preview. Review the displayed rows carefully."
        : `${rows.length} rows are ready to import.`;
    $("[data-import-submit]").disabled =
      problems.length > 0 || rows.length === 0;
    const keys = [...new Set(rows.slice(0, 20).flatMap(Object.keys))];
    const head = $("[data-import-preview-head]");
    head.replaceChildren();
    const tr = document.createElement("tr");
    for (const key of keys) {
      const th = document.createElement("th");
      th.textContent = fieldLabel(key);
      tr.append(th);
    }
    head.append(tr);
    const body = $("[data-import-preview-body]");
    body.replaceChildren();
    for (const row of rows.slice(0, 20)) {
      const line = document.createElement("tr");
      for (const key of keys) {
        const cell = document.createElement("td");
        cell.textContent = row[key] ?? "—";
        line.append(cell);
      }
      body.append(line);
    }
  }

  async function importMapped() {
    const rows = mappedRows();
    if (!rows.length) return;
    const button = $("[data-import-submit]");
    button.disabled = true;
    try {
      const standard = $("[data-import-class]").value;
      const payload = await request("/student-import-export/import-mapped", {
        method: "POST",
        body: JSON.stringify({
          rows,
          ...(standard ? { standard_id: Number(standard) } : {}),
        }),
      });
      const data = payload.data || {};
      message(
        payload.message ||
          `Imported ${data.imported_count ?? data.imported ?? rows.length} student rows.`,
      );
      state.preview = null;
      $("[data-import-workspace]").hidden = true;
      $("[data-import-file]").value = "";
      const label = $("[data-file-label]");
      if (label) label.textContent = "Choose an Excel or CSV file";
    } catch (error) {
      message(error.message || "Could not import students.", true);
    } finally {
      button.disabled = false;
    }
  }

  async function download(path, fallbackName) {
    const response = await fetch(api(path), {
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
    link.download = fallbackName;
    document.body.append(link);
    link.click();
    link.remove();
    URL.revokeObjectURL(url);
  }

  async function downloadClassFile(kind) {
    const classId = (
      kind === "template"
        ? $("[data-template-class]")
        : $("[data-export-class]")
    ).value;
    if (!classId) {
      message("Select a class first.", true);
      return;
    }
    try {
      await download(
        `/student-import-export/${kind}/${classId}${kind === "export" ? "?format=" + encodeURIComponent($("[data-export-format]")?.value || "all") : ""}`,
        `students-${kind}-${classId}.xlsx`,
      );
    } catch (error) {
      message(error.message || "Could not download the file.", true);
    }
  }

  function studentName(student) {
    return (
      student.name ||
      [
        student.first_name ?? student.firstName,
        student.middle_name ?? student.middleName,
        student.last_name ?? student.lastName,
      ]
        .filter(Boolean)
        .join(" ") ||
      `Student ${student.id}`
    );
  }

  async function loadMoveStudents() {
    const classId = $("[data-move-from]").value;
    state.moveStudents = [];
    state.selected.clear();
    $("[data-move-all]").checked = false;
    const body = $("[data-move-rows]");
    body.replaceChildren();
    if (!classId) {
      const empty = document.createElement("div");
      empty.className = "tool-message";
      empty.textContent = "Choose a source class to load students.";
      body.append(empty);
      $("[data-move-count]").textContent = "Choose a source class.";
      updateMoveButton();
      return;
    }
    $("[data-move-count]").textContent = "Loading students…";
    try {
      const payload = await request("/students/getStudentByClassid", {
        method: "POST",
        body: JSON.stringify({ standard_id: Number(classId) }),
      });
      state.moveStudents = rowsOf(payload.data ?? payload);
      renderMoveStudents();
    } catch (error) {
      message(error.message || "Could not load the class roster.", true);
      $("[data-move-count]").textContent = "Could not load students.";
    }
  }

  function renderMoveStudents() {
    const query = $("[data-move-search]").value.trim().toLowerCase();
    const visible = state.moveStudents.filter((student) =>
      `${studentName(student)} ${student.roll_number ?? student.rollNumber ?? ""}`
        .toLowerCase()
        .includes(query),
    );
    const body = $("[data-move-rows]");
    body.replaceChildren();
    if (!visible.length) {
      const empty = document.createElement("div");
      empty.className = "tool-message";
      empty.textContent = state.moveStudents.length
        ? "No students match this search."
        : "No students are assigned to this class.";
      body.append(empty);
    }
    for (const student of visible) {
      const id = Number(student.id);
      const selected = state.selected.has(id);
      const button = document.createElement("button");
      button.type = "button";
      button.className = "move-student-card" + (selected ? " selected" : "");
      button.setAttribute("aria-pressed", String(selected));
      const name = studentName(student);
      const initials = name.trim().split(/\s+/).slice(0, 2).map((part) => part[0]).join("").toUpperCase();
      const avatar = document.createElement("span");
      avatar.className = "move-student-avatar";
      avatar.textContent = initials || "?";
      const copy = document.createElement("span");
      copy.className = "move-student-copy";
      const studentLabel = document.createElement("b");
      studentLabel.textContent = name;
      const roll = document.createElement("small");
      roll.textContent = "Roll " + (student.roll_number ?? student.rollNumber ?? "—");
      copy.append(studentLabel, roll);
      const indicator = document.createElement("span");
      indicator.className = "move-select-indicator";
      const icon = document.createElement("i");
      icon.className = "iconsax " + (selected ? "icon-tick-circle-copy" : "icon-record-circle-copy");
      icon.setAttribute("aria-hidden", "true");
      indicator.append(icon);
      button.append(avatar, copy, indicator);
      button.addEventListener("click", () => {
        state.selected.has(id) ? state.selected.delete(id) : state.selected.add(id);
        renderMoveStudents();
      });
      body.append(button);
    }
    $("[data-move-count]").textContent =
      `${visible.length} visible · ${state.selected.size} selected`;
    $("[data-move-all]").checked =
      visible.length > 0 &&
      visible.every((student) => state.selected.has(Number(student.id)));
    updateMoveButton();
  }

  function updateMoveButton() {
    const from = $("[data-move-from]").value;
    const to = $("[data-move-to]").value;
    const button = $("[data-move-submit]");
    button.disabled = !from || !to || from === to || !state.selected.size;
    button.textContent = "Move " + (state.selected.size || "selected") + " student" + (state.selected.size === 1 ? "" : "s");
    for (const option of $$("[data-move-to] option")) {
      option.disabled = Boolean(option.value && option.value === from);
    }
    if (to && to === from) $("[data-move-to]").value = "";
    const query = $("[data-move-search]").value.trim().toLowerCase();
    const visible = state.moveStudents.filter((student) =>
      (studentName(student) + " " + (student.roll_number ?? student.rollNumber ?? "")).toLowerCase().includes(query),
    );
    $("[data-move-all]").checked = visible.length > 0 && visible.every((student) => state.selected.has(Number(student.id)));
    $("[data-move-count]").textContent = visible.length + " visible of " + state.moveStudents.length + " · " + state.selected.size + " selected";
  }

  async function moveStudents() {
    const from = $("[data-move-from]").selectedOptions[0]?.textContent || "the current class";
    const to = $("[data-move-to]").selectedOptions[0]?.textContent || "the destination class";
    if (!window.confirm("Move " + state.selected.size + " student" + (state.selected.size === 1 ? "" : "s") + " from " + from + " to " + to + " for this academic year?")) return;
    const button = $("[data-move-submit]");
    button.disabled = true;
    try {
      const payload = await request("/students/move-class-bulk", {
        method: "POST",
        body: JSON.stringify({
          student_ids: [...state.selected],
          new_standard_id: Number($("[data-move-to]").value),
        }),
      });
      const result = payload.data || {};
      const moved = Array.isArray(result.moved) ? result.moved : [];
      const failed = Array.isArray(result.failed) ? result.failed : [];
      const skipped = Array.isArray(result.skipped) ? result.skipped : [];
      const resultBox = $("[data-move-result]");
      resultBox.replaceChildren();
      const summary = document.createElement("strong");
      summary.textContent = String(result.moved_count ?? moved.length) + " moved" + (skipped.length ? ", " + skipped.length + " skipped" : "") + (failed.length ? ", " + failed.length + " failed" : "");
      resultBox.append(summary);
      for (const item of [...skipped, ...failed]) {
        const detail = document.createElement("p");
        detail.textContent = (item.student_name || ("Student " + item.student_id)) + ": " + (item.reason || "Could not move");
        resultBox.append(detail);
      }
      resultBox.hidden = false;      await loadMoveStudents();
    } catch (error) {
      message(error.message || "Could not move selected students.", true);
    } finally {
      updateMoveButton();
    }
  }

  async function loadElectives() {
    const classId = $("[data-elective-class]").value;
    const list = $("[data-elective-list]");
    list.replaceChildren();
    state.electives = [];
    state.original.clear();
    state.enrolled.clear();
    const save = $("[data-elective-save]");
    save.disabled = true;
    $("[data-elective-discard]").disabled = true;
    $("[data-elective-message]").textContent = classId
      ? "Loading elective subjects and students…"
      : "Select a class to load its elective subjects.";
    if (!classId) return;
    try {
      state.electives = state.electiveSubjects
        .filter((subject) => Number(subject.standard_id ?? subject.standardId) === Number(classId))
        .sort((a, b) => String(a.name || "").localeCompare(String(b.name || "")));
      if (!state.electives.length) {
        $("[data-elective-message]").textContent = "No elective subjects are configured for this class.";
        return;
      }
      const results = await Promise.all(
        state.electives.map((subject) => request("/subjects/" + subject.id + "/students")),
      );
      const studentsById = new Map();
      state.electives.forEach((subject, index) => {
        const students = results[index].data?.students || [];
        const id = Number(subject.id);
        const selected = new Set(students.filter((student) => student.enrolled).map((student) => Number(student.id)));
        state.original.set(id, new Set(selected));
        state.enrolled.set(id, new Set(selected));
        for (const student of students) studentsById.set(Number(student.id), student);
      });
      if (!studentsById.size) {
        $("[data-elective-message]").textContent = "No active students are assigned to this class.";
        return;
      }
      state.electiveStudentsCount = studentsById.size;
      const wrap = document.createElement("div");
      wrap.className = "tool-table-wrap elective-matrix-wrap";
      const table = document.createElement("table");
      table.className = "elective-table";
      const head = document.createElement("thead");
      const headerRow = document.createElement("tr");
      const studentHeading = document.createElement("th");
      studentHeading.textContent = "Student";
      headerRow.append(studentHeading);
      for (const subject of state.electives) {
        const subjectId = Number(subject.id);
        const heading = document.createElement("th");
        const content = document.createElement("div");
        content.className = "elective-matrix-heading";
        const selectAll = document.createElement("input");
        selectAll.type = "checkbox";
        selectAll.dataset.electiveAll = String(subjectId);
        const enrolledCount = (state.enrolled.get(subjectId) || new Set()).size;
        selectAll.checked = enrolledCount === studentsById.size;
        selectAll.addEventListener("change", () => {
          const next = selectAll.checked ? new Set(studentsById.keys()) : new Set();
          state.enrolled.set(subjectId, next);
          list.querySelectorAll('[data-elective-subject="' + subjectId + '"]').forEach((input) => {
            input.checked = next.has(Number(input.dataset.electiveStudent));
          });
          syncElectiveMatrix();
        });
        const title = document.createElement("span");
        title.textContent = subject.name || "Elective";
        const count = document.createElement("small");
        count.dataset.electiveCount = String(subjectId);
        count.textContent = String(enrolledCount) + " selected";
        content.append(selectAll, title, count);
        heading.append(content);
        headerRow.append(heading);
      }
      head.append(headerRow);
      const body = document.createElement("tbody");
      const students = [...studentsById.values()].sort((a, b) => {
        const left = String(a.roll_number || "");
        const right = String(b.roll_number || "");
        return left.localeCompare(right, undefined, { numeric: true }) ||
          String(a.first_name || "").localeCompare(String(b.first_name || ""));
      });
      for (const student of students) {
        const row = document.createElement("tr");
        const nameCell = document.createElement("td");
        const name = [student.first_name, student.middle_name, student.last_name].filter(Boolean).join(" ") || ("Student " + student.id);
        nameCell.textContent = student.roll_number ? student.roll_number + ". " + name : name;
        row.append(nameCell);
        for (const subject of state.electives) {
          const subjectId = Number(subject.id);
          const cell = document.createElement("td");
          const check = document.createElement("input");
          check.type = "checkbox";
          check.dataset.electiveSubject = String(subjectId);
          check.dataset.electiveStudent = String(student.id);
          check.checked = state.enrolled.get(subjectId)?.has(Number(student.id)) || false;
          check.addEventListener("change", () => {
            const next = new Set(state.enrolled.get(subjectId) || []);
            check.checked ? next.add(Number(student.id)) : next.delete(Number(student.id));
            state.enrolled.set(subjectId, next);
            syncElectiveMatrix();
          });
          cell.append(check);
          row.append(cell);
        }
        body.append(row);
      }
      table.append(head, body);
      wrap.append(table);
      list.append(wrap);
      $("[data-elective-message]").textContent = state.electives.length + " elective subject" + (state.electives.length === 1 ? "" : "s") + " · " + students.length + " students";
      updateElectiveSave();
    } catch (error) {
      $("[data-elective-message]").textContent = error.message || "Could not load elective subjects.";
      message(error.message || "Could not load electives.", true);
    }
  }

  function syncElectiveMatrix() {
    for (const subject of state.electives) {
      const id = Number(subject.id);
      const selected = state.enrolled.get(id) || new Set();
      const selectAll = $(`[data-elective-all="${id}"]`);
      const count = $(`[data-elective-count="${id}"]`);
      if (selectAll) selectAll.checked = state.electiveStudentsCount > 0 && selected.size === state.electiveStudentsCount;
      if (count) count.textContent = selected.size + " selected";
    }
    updateElectiveSave();
  }
  function updateElectiveSave() {
    let dirty = false;
    for (const [id, selected] of state.enrolled) {
      const before = state.original.get(id) || new Set();
      if (
        selected.size !== before.size ||
        [...selected].some((value) => !before.has(value))
      ) {
        dirty = true;
        break;
      }
    }
    $("[data-elective-save]").disabled = !dirty;
    $("[data-elective-discard]").disabled = !dirty;
  }

  function discardElectiveChanges() {
    state.enrolled = new Map(
      [...state.original.entries()].map(([id, selected]) => [id, new Set(selected)]),
    );
    for (const input of $$("[data-elective-subject]")) {
      input.checked = state.enrolled.get(Number(input.dataset.electiveSubject))?.has(Number(input.dataset.electiveStudent)) || false;
    }
    syncElectiveMatrix();
    message("Elective changes discarded.");
  }
  async function saveElectives() {
    const button = $("[data-elective-save]");
    button.disabled = true;
    const changed = [...state.enrolled].filter(([id, selected]) => {
      const before = state.original.get(id) || new Set();
      return (
        selected.size !== before.size ||
        [...selected].some((value) => !before.has(value))
      );
    });
    const failed = [];
    for (const [id, selected] of changed) {
      try {
        await request(`/subjects/${id}/students`, {
          method: "PUT",
          body: JSON.stringify({ student_ids: [...selected] }),
        });
        state.original.set(id, new Set(selected));
      } catch (error) {
        failed.push(error.message || `Subject ${id} failed`);
      }
    }
    if (failed.length) {
      message(`Some subjects were not saved: ${failed.join("; ")}`, true);
    } else
      message(
        changed.length
          ? `Saved enrollment for ${changed.length} subject${changed.length === 1 ? "" : "s"}.`
          : "No enrollment changes to save.",
      );
    updateElectiveSave();
  }

  async function init() {
    try {
      await loadClasses();
      if (mode === "import-export") {
        $("[data-import-file]")?.addEventListener("change", (event) =>
          readImport(event.target.files?.[0]),
        );
        $("[data-import-class]")?.addEventListener("change", (event) => {
          if (!state.preview) return;
          if (event.target.value)
            state.mapping = state.mapping.map((field) =>
              state.preview.class_fields.includes(field) ? "" : field,
            );
          renderImport();
        });
        $("[data-import-mapping]")?.addEventListener("change", (event) => {
          const control = event.target.closest("[data-mapping-column]");
          if (!control) return;
          state.mapping[Number(control.dataset.mappingColumn)] = control.value;
          renderImportPreview();
        });
        $("[data-import-submit]")?.addEventListener("click", importMapped);
        $("[data-download-template]")?.addEventListener("click", () =>
          downloadClassFile("template"),
        );
        $("[data-export-students]")?.addEventListener("click", () =>
          downloadClassFile("export"),
        );
      } else if (mode === "move-shift") {
        $("[data-move-from]")?.addEventListener("change", loadMoveStudents);
        $("[data-move-to]")?.addEventListener("change", updateMoveButton);
        $("[data-move-search]")?.addEventListener("input", renderMoveStudents);
        $("[data-move-all]")?.addEventListener("change", (event) => {
          const query = $("[data-move-search]").value.trim().toLowerCase();
          for (const student of state.moveStudents.filter((item) =>
            `${studentName(item)} ${item.roll_number ?? item.rollNumber ?? ""}`
              .toLowerCase()
              .includes(query),
          )) {
            const id = Number(student.id);
            event.target.checked
              ? state.selected.add(id)
              : state.selected.delete(id);
          }
          renderMoveStudents();
        });
        $("[data-move-submit]")?.addEventListener("click", moveStudents);
        const params = new URLSearchParams(window.location.search);
        const sourceClass = params.get("classId");
        const requestedStudent = Number(params.get("studentId"));
        if (sourceClass && $("[data-move-from]")) {
          $("[data-move-from]").value = sourceClass;
          await loadMoveStudents();
          if (requestedStudent && state.moveStudents.some((student) => Number(student.id) === requestedStudent)) {
            state.selected.add(requestedStudent);
            renderMoveStudents();
          }
        }
      } else {
        await loadElectiveClassChoices();
        $("[data-elective-class]")?.addEventListener("change", loadElectives);
        $("[data-elective-save]")?.addEventListener("click", saveElectives);
        $("[data-elective-discard]")?.addEventListener("click", discardElectiveChanges);
      }
    } catch (error) {
      message(error.message || "Could not load student tools.", true);
    }
  }

  init();
})();
