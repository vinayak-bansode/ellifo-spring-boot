(() => {
  const $ = (s, root = document) => root.querySelector(s);
  const $$ = (s, root = document) => [...root.querySelectorAll(s)];
  const rows = $$("[data-student-rows] tr");
  const state = {
    page: 1,
    size: 10,
    classId: "",
    gender: "",
    search: "",
    moveStudents: [],
    moveSelected: new Set(),
    subjects: [],
    electiveStudents: [],
    electiveSets: new Map(),
    savedElectives: new Map(),
    importPreview: null,
    importMapping: {},
  };
  const toast = (message, type = "success") => {
    if (window.showToast) window.showToast(message, type);
  };
  const esc = (v) =>
    String(v ?? "").replace(
      /[&<>"']/g,
      (c) =>
        ({
          "&": "&amp;",
          "<": "&lt;",
          ">": "&gt;",
          '"': "&quot;",
          "'": "&#39;",
        })[c],
    );
  $$("[data-student-photo]").forEach((image) => {
    image.addEventListener("error", () => image.remove(), { once: true });
  });
  const api = async (url, options = {}) => {
    const r = await fetch(url, options);
    if (!r.ok) {
      let d = {};
      try {
        d = await r.json();
      } catch {}
      throw new Error(d.message || `Request failed (${r.status})`);
    }
    const type = r.headers.get("content-type") || "";
    return type.includes("json") ? r.json() : r;
  };
  const dataOf = (r) => r?.data ?? r;

  // Workspace navigation
  $$("[data-tab]").forEach((b) =>
    b.addEventListener("click", () => {
      $$("[data-tab]").forEach((x) => x.classList.toggle("active", x === b));
      $$("[data-pane]").forEach((x) =>
        x.classList.toggle("active", x.dataset.pane === b.dataset.tab),
      );
      if (b.dataset.tab === "electives" && $("[data-elective-class]").value)
        loadElectives($("[data-elective-class]").value);
    }),
  );

  // Student roster search, class filter and paging
  const visibleRows = () =>
    rows.filter(
      (r) =>
        (!state.classId || r.dataset.classId === state.classId) &&
        (!state.gender || String(r.dataset.gender || "").toUpperCase() === state.gender) &&
        (!state.search || r.textContent.toLowerCase().includes(state.search)),
    );
  function renderRoster() {
    const filtered = visibleRows();
    filtered.sort((a, b) =>
      (a.dataset.name || "").localeCompare(b.dataset.name || ""),
    );
    const pages = Math.max(1, Math.ceil(filtered.length / state.size));
    state.page = Math.min(state.page, pages);
    const start = (state.page - 1) * state.size;
    rows.forEach((r) => (r.hidden = true));
    filtered.slice(start, start + state.size).forEach((r) => {
      r.hidden = false;
      $("[data-student-rows]").append(r);
    });
    $("[data-empty-state]").hidden = filtered.length > 0;
    $(".student-table").hidden = !filtered.length;
    $("[data-pagination]").hidden = !filtered.length;
    $(`[data-pagination-info]`).textContent = `Page ${state.page} of ${pages}`;
    const pn = $("[data-page-numbers]");
    pn.innerHTML = "";
    for (
      let p = Math.max(1, state.page - 2);
      p <= Math.min(pages, state.page + 2);
      p++
    ) {
      const b = document.createElement("button");
      b.className = `pagination-page${p === state.page ? " active" : ""}`;
      b.type = "button";
      b.textContent = p;
      b.setAttribute("aria-label", `Page ${p}`);
      if (p === state.page) b.setAttribute("aria-current", "page");
      b.onclick = () => {
        state.page = p;
        renderRoster();
      };
      pn.append(b);
    }
    $("[data-page-prev]").disabled = state.page <= 1;
    $("[data-page-next]").disabled = state.page >= pages;
  }
  $("[data-class-filter]").addEventListener("change", (e) => {
    state.classId = e.target.value;
    state.page = 1;
    renderRoster();
  });
  $("[data-student-search]").addEventListener("input", (e) => {
    state.search = e.target.value.trim().toLowerCase();
    state.page = 1;
    renderRoster();
  });
  $$("[data-student-gender]").forEach((button) => button.addEventListener("click", () => {
    state.gender = button.dataset.studentGender || "";
    state.page = 1;
    $$("[data-student-gender]").forEach((item) => item.classList.toggle("active", item === button));
    renderRoster();
  }));
  $("[data-student-refresh]")?.addEventListener("click", () => window.location.reload());
  $("[data-page-size]").addEventListener("change", (e) => {
    state.size = +e.target.value;
    state.page = 1;
    renderRoster();
  });
  $("[data-page-prev]").onclick = () => {
    state.page--;
    renderRoster();
  };
  $("[data-page-next]").onclick = () => {
    state.page++;
    renderRoster();
  };
  // Student records use dedicated detail and edit pages.
  $("[data-open-add-student]")?.addEventListener("click", () => {
    window.location.assign("/students/new");
  });
  $$("[data-student-detail]").forEach((button) => {
    button.addEventListener("click", () => {
      window.location.assign(`/students/${button.dataset.id}/view`);
    });
  });
  $$("[data-delete-student]").forEach(
    (b) =>
      (b.onclick = async () => {
        if (!confirm(`Delete ${b.dataset.name || "this student"}?`)) return;
        try {
          await api(`/students/${b.dataset.id}`, { method: "DELETE" });
          toast("Student deleted");
          location.reload();
        } catch (e) {
          toast(e.message, "error");
        }
      }),
  );
  $$('[data-exit-student]').forEach((button) => button.addEventListener('click', async () => {
    if (!confirm(`Mark ${button.dataset.name || 'this student'} as exited?`)) return;
    try {
      const date = new Date().toISOString().slice(0, 10);
      await api(`/students/${button.dataset.id}/mark-left`, { method: 'PUT', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ leaving_date: date, reason: 'Exited student' }) });
      toast('Student marked as exited'); location.reload();
    } catch (error) { toast(error.message, 'error'); }
  }));
  $$('[data-upload-student-photo]').forEach((button) => button.addEventListener('click', () => {
    const input = button.closest('td')?.querySelector('[data-student-photo-file]');
    if (!input) return;
    input.onchange = async () => {
      const file = input.files?.[0]; if (!file) return;
      const body = new FormData(); body.append('file', file);
      try {
        const response = await fetch(`/students/${button.dataset.id}/photo`, { method: 'POST', body, credentials: 'same-origin' });
        const result = await response.json().catch(() => ({}));
        if (!response.ok || result.success === false) throw new Error(result.message || 'Could not upload photo.');
        toast('Student photo uploaded'); location.reload();
      } catch (error) { toast(error.message, 'error'); }
      finally { input.value = ''; }
    };
    input.click();
  }));
  // Import: preview, map source headers, validate and submit
  const fields = [
    "first_name",
    "middle_name",
    "last_name",
    "email",
    "phone",
    "alternate_phone",
    "date_of_birth",
    "gender",
    "blood_group",
    "aadhar_number",
    "address",
    "city",
    "state",
    "postal_code",
    "country",
    "parent_name",
    "parent_phone",
    "parent_email",
    "parent_occupation",
    "roll_number",
    "registration_number",
    "admission_date",
    "admission_number",
    "enrollment_id",
    "remarks",
    "status",
  ];
  const fieldLabel = (f) =>
    f.replaceAll("_", " ").replace(/\b\w/g, (x) => x.toUpperCase());
  const aliases = {
    name: "first_name",
    student_name: "first_name",
    mobile: "phone",
    mobile_number: "phone",
    class: "class_name",
    section: "section",
  };
  $("[data-import-file]").addEventListener("change", async (e) => {
    const file = e.target.files[0];
    if (!file) return;
    const fd = new FormData();
    fd.append("file", file);
    $("[data-file-label]").textContent = `Reading ${file.name}…`;
    try {
      const res = await api("/students/import-export/preview", {
        method: "POST",
        body: fd,
      });
      state.importPreview = dataOf(res);
      state.importMapping = {};
      state.importPreview.headers.forEach((h, i) => {
        const key = h
          .toLowerCase()
          .trim()
          .replace(/[^a-z0-9]+/g, "_")
          .replace(/^_|_$/g, "");
        const f = fields.includes(key) ? key : aliases[key];
        if (f) state.importMapping[i] = f;
      });
      $("[data-file-label]").textContent =
        `${file.name} · ${state.importPreview.total_rows} rows`;
      $("[data-mapping-area]").hidden = false;
      renderImport();
    } catch (err) {
      $("[data-file-label]").textContent = "Choose an Excel or CSV file";
      toast(err.message, "error");
    }
  });
  function renderImport() {
    const p = state.importPreview,
      root = $("[data-mapping-list]");
    root.innerHTML = p.headers
      .map(
        (h, i) =>
          `<label class="mapping-row"><span><b>${esc(h)}</b><small>${esc(p.rows.find((r) => r[i])?.[i] || "No sample value")}</small></span><select data-map="${i}"><option value="">Ignore this column</option>${fields.map((f) => `<option value="${f}" ${state.importMapping[i] === f ? "selected" : ""}>${fieldLabel(f)}${["first_name", "last_name", "phone"].includes(f) ? " *" : ""}</option>`).join("")}</select></label>`,
      )
      .join("");
    $$("[data-map]", root).forEach(
      (s) =>
        (s.onchange = () => {
          state.importMapping[s.dataset.map] = s.value;
          renderImportPreview();
        }),
    );
    renderImportPreview();
  }
  function renderImportPreview() {
    const p = state.importPreview;
    const mapped = Object.values(state.importMapping).filter(Boolean);
    const nameOk =
      mapped.includes("first_name") && mapped.includes("last_name");
    const required = ["phone"].every((x) => mapped.includes(x)) && nameOk;
    const preview = $("[data-import-preview]");
    preview.innerHTML = `<h3>Preview · first ${Math.min(5, p.rows.length)} of ${p.total_rows} rows</h3><div class="responsive-table"><table><thead><tr>${Object.keys(
      state.importMapping,
    )
      .filter((i) => state.importMapping[i])
      .map((i) => `<th>${fieldLabel(state.importMapping[i])}</th>`)
      .join("")}</tr></thead><tbody>${p.rows
      .slice(0, 5)
      .map(
        (row) =>
          `<tr>${Object.keys(state.importMapping)
            .filter((i) => state.importMapping[i])
            .map((i) => `<td>${esc(row[i])}</td>`)
            .join("")}</tr>`,
      )
      .join(
        "",
      )}</tbody></table></div><p class="import-validation ${required ? "ok" : "bad"}">${required ? "Required name and phone fields are mapped." : "Map first name, last name and phone before importing."}${p.truncated ? " Only the first 100 rows are available for import." : ""}</p>`;
    $("[data-run-import]").disabled =
      !required || !$("[data-import-class]").value;
  }
  $("[data-import-class]").onchange = renderImportPreview;
  $("[data-run-import]").onclick = async () => {
    const p = state.importPreview;
    const rows = p.rows.map((row) => {
      const o = {};
      for (const [i, f] of Object.entries(state.importMapping))
        if (f) o[f] = row[+i] || "";
      return o;
    });
    try {
      const r = await api("/students/import-export/import-mapped", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          standard_id: +$("[data-import-class]").value,
          rows,
        }),
      });
      toast(r.message || "Student import complete");
      location.reload();
    } catch (e) {
      toast(e.message, "error");
    }
  };
  for (const [select, link, path] of [
    ["[data-template-class]", "[data-template-link]", "template"],
    ["[data-export-class]", "[data-export-link]", "export"],
  ]) {
    $(select).onchange = (e) => {
      const id = e.target.value;
      $(link).href = id ? `/students/import-export/${path}/${id}` : "#";
      $(link).classList.toggle("disabled", !id);
      $(link).setAttribute("aria-disabled", String(!id));
    };
  }

  // Move / shift tab
  async function loadMove() {
    const id = $("[data-move-from]").value;
    state.moveSelected.clear();
    state.moveStudents = [];
    renderMove();
    if (!id) return;
    $("[data-move-count]").textContent = "Loading class roster…";
    try {
      const r = await api("/students/getStudentByClassid", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ standard_id: +id }),
      });
      state.moveStudents = dataOf(r) || [];
      renderMove();
    } catch (e) {
      $("[data-move-count]").textContent = e.message;
    }
  }
  const studentName = (s) =>
    [s.firstName || s.first_name, s.lastName || s.last_name]
      .filter(Boolean)
      .join(" ") || "Student";
  function renderMove() {
    const q = $("[data-move-search]").value.toLowerCase();
    const list = state.moveStudents.filter(
      (s) =>
        studentName(s).toLowerCase().includes(q) ||
        String(s.rollNumber || s.roll_number || "")
          .toLowerCase()
          .includes(q),
    );
    $("[data-move-count]").textContent =
      `${state.moveSelected.size} selected of ${state.moveStudents.length}`;
    $("[data-move-cards]").innerHTML = list.length
      ? list
          .map((s) => {
            const id = s.id,
              sel = state.moveSelected.has(id);
            return `<button class="move-card ${sel ? "selected" : ""}" data-move-id="${id}"><span class="student-avatar">${esc(
              studentName(s)
                .split(/\s+/)
                .map((x) => x[0])
                .slice(0, 2)
                .join("")
                .toUpperCase(),
            )}</span><span><b>${esc(studentName(s))}</b><small>Roll ${esc(s.rollNumber || s.roll_number || "—")}</small></span><span class="move-select-indicator">${sel ? '<i class="iconsax icon-tick-circle-copy" aria-hidden="true"></i>' : '<i class="iconsax icon-record-circle-copy" aria-hidden="true"></i>'}</span></button>`;
          })
          .join("")
      : '<div class="student-empty-state"><h3>No students found</h3></div>';
    $$("[data-move-id]").forEach(
      (b) =>
        (b.onclick = () => {
          const id = +b.dataset.moveId;
          state.moveSelected.has(id)
            ? state.moveSelected.delete(id)
            : state.moveSelected.add(id);
          renderMove();
        }),
    );
    const to = $("[data-move-to]").value,
      from = $("[data-move-from]").value;
    $("[data-move-submit]").disabled =
      !from || !to || from === to || !state.moveSelected.size;
    $("[data-move-all]").checked =
      list.length > 0 && list.every((s) => state.moveSelected.has(s.id));
  }
  $("[data-move-from]").onchange = loadMove;
  $("[data-move-to]").onchange = renderMove;
  $("[data-move-search]").oninput = renderMove;
  $("[data-move-all]").onchange = (e) => {
    const q = $("[data-move-search]").value.toLowerCase();
    state.moveStudents
      .filter((s) => studentName(s).toLowerCase().includes(q))
      .forEach((s) =>
        e.target.checked
          ? state.moveSelected.add(s.id)
          : state.moveSelected.delete(s.id),
      );
    renderMove();
  };
  $("[data-move-submit]").onclick = async () => {
    if (
      !confirm(
        `Move ${state.moveSelected.size} students to the selected class? Their old elective enrollments will be removed.`,
      )
    )
      return;
    try {
      const r = await api("/students/move-class-bulk", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          student_ids: [...state.moveSelected],
          new_standard_id: +$("[data-move-to]").value,
        }),
      });
      const d = dataOf(r) || {};
      const moved = d.moved || [];
      const skipped = d.skipped || [];
      const failed = d.failed || [];
      $("[data-move-result]").hidden = false;
      $("[data-move-result]").innerHTML =
        `<b>${moved.length} moved${skipped.length ? `, ${skipped.length} skipped` : ""}${failed.length ? `, ${failed.length} failed` : ""}</b>${[...skipped, ...failed].map((x) => `<p>${esc(x.student_name || `Student ${x.student_id}`)}: ${esc(x.reason)}</p>`).join("")}`;
      toast(r.message || "Move completed");
      loadMove();
    } catch (e) {
      toast(e.message, "error");
    }
  };

  // Elective matrix backed by existing subject enrollment APIs
  async function loadElectives(classId) {
    const root = $("[data-elective-matrix]");
    root.innerHTML =
      '<div class="student-empty-state">Loading elective subjects…</div>';
    state.electiveSets.clear();
    state.savedElectives.clear();
    try {
      const r = await api("/subjects/list");
      state.subjects = (dataOf(r) || []).filter(
        (s) =>
          String(s.standardId ?? s.standard_id) === String(classId) &&
          (s.elective ?? s.isElective ?? s.is_elective),
      );
      if (!state.subjects.length) {
        root.innerHTML =
          '<div class="student-empty-state"><span><i class="iconsax icon-book-copy" aria-hidden="true"></i></span><h3>No elective subjects in this class</h3><p>Mark a subject as elective on the Subjects page to manage enrollment here.</p></div>';
        return;
      }
      const responses = await Promise.all(
        state.subjects.map((s) => api(`/subjects/${s.id}/students`)),
      );
      const byStudent = new Map();
      state.subjects.forEach((s, i) => {
        const list = dataOf(responses[i])?.students || [];
        const enrolled = new Set(
          list.filter((x) => x.enrolled).map((x) => x.id),
        );
        state.electiveSets.set(s.id, enrolled);
        state.savedElectives.set(s.id, new Set(enrolled));
        list.forEach((x) => byStudent.set(x.id, x));
      });
      state.electiveStudents = [...byStudent.values()];
      renderElectives();
    } catch (e) {
      root.innerHTML = `<div class="student-empty-state"><h3>Could not load electives</h3><p>${esc(e.message)}</p></div>`;
    }
  }
  function renderElectives() {
    const root = $("[data-elective-matrix]");
    if (!state.electiveStudents.length) {
      root.innerHTML =
        '<div class="student-empty-state"><h3>No students in this class</h3></div>';
      return;
    }
    root.innerHTML = `<div class="responsive-table"><table class="elective-table"><thead><tr><th>Student</th>${state.subjects.map((s) => `<th><label><input type="checkbox" data-elective-all="${s.id}" ${state.electiveStudents.every((st) => state.electiveSets.get(s.id)?.has(st.id)) ? "checked" : ""}/> ${esc(s.name)} <small>(${state.electiveSets.get(s.id)?.size || 0})</small></label></th>`).join("")}</tr></thead><tbody>${state.electiveStudents.map((st) => `<tr><td><b>${esc(st.roll_number || st.rollNumber || "")} ${esc([st.first_name || st.firstName, st.last_name || st.lastName].filter(Boolean).join(" "))}</b></td>${state.subjects.map((s) => `<td><input type="checkbox" data-elective-student="${s.id}:${st.id}" ${state.electiveSets.get(s.id)?.has(st.id) ? "checked" : ""}/></td>`).join("")}</tr>`).join("")}</tbody></table></div>`;
    $$("[data-elective-all]").forEach(
      (c) =>
        (c.onchange = () => {
          const set = state.electiveSets.get(+c.dataset.electiveAll);
          set.clear();
          if (c.checked) state.electiveStudents.forEach((s) => set.add(s.id));
          renderElectives();
        }),
    );
    $$("[data-elective-student]").forEach(
      (c) =>
        (c.onchange = () => {
          const [subjectId, studentId] = c.dataset.electiveStudent
            .split(":")
            .map(Number);
          const set = state.electiveSets.get(subjectId);
          c.checked ? set.add(studentId) : set.delete(studentId);
          const changed = state.subjects.some((s) => {
            const a = state.electiveSets.get(s.id),
              b = state.savedElectives.get(s.id);
            return a.size !== b.size || [...a].some((x) => !b.has(x));
          });
          $("[data-elective-save]").disabled = !changed;
          $("[data-elective-discard]").hidden = !changed;
        }),
    );
    const changed = state.subjects.some((s) => {
      const a = state.electiveSets.get(s.id),
        b = state.savedElectives.get(s.id);
      return a.size !== b.size || [...a].some((x) => !b.has(x));
    });
    $("[data-elective-save]").disabled = !changed;
    $("[data-elective-discard]").hidden = !changed;
  }
  $("[data-elective-class]").onchange = (e) => loadElectives(e.target.value);
  $("[data-elective-save]").onclick = async () => {
    try {
      for (const s of state.subjects) {
        const ids = [...state.electiveSets.get(s.id)],
          old = state.savedElectives.get(s.id);
        if (ids.length === old.size && ids.every((x) => old.has(x))) continue;
        await api(`/subjects/${s.id}/students`, {
          method: "PUT",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ student_ids: ids }),
        });
        state.savedElectives.set(s.id, new Set(ids));
      }
      renderElectives();
      toast("Elective enrollments saved");
    } catch (e) {
      toast(e.message, "error");
    }
  };
  $("[data-elective-discard]").onclick = () => {
    state.electiveSets = new Map(
      [...state.savedElectives].map(([k, v]) => [k, new Set(v)]),
    );
    renderElectives();
  };
  renderRoster();
})();
