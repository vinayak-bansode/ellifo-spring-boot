(() => {
  const rows = [...document.querySelectorAll("[data-subject-row]")];
  const searchInput = document.querySelector("[data-subject-search]");
  const classFilter = document.querySelector("[data-class-filter]");
  const teacherFilter = document.querySelector("[data-teacher-filter]");
  const pageSize = 25;
  let currentPage = 1;
  let sortColumn = "name";
  let sortAscending = true;
  const overflowTrigger = document.querySelector('[data-subject-overflow]');
  const overflowPanel = document.querySelector('[data-subject-overflow-panel]');

  function closeOverflowMenu() {
    if (!overflowTrigger || !overflowPanel) return;
    overflowTrigger.setAttribute('aria-expanded', 'false');
    overflowPanel.hidden = true;
  }

  overflowTrigger?.addEventListener('click', () => {
    const isOpen = overflowTrigger.getAttribute('aria-expanded') === 'true';
    overflowTrigger.setAttribute('aria-expanded', String(!isOpen));
    if (overflowPanel) overflowPanel.hidden = isOpen;
  });
  overflowPanel?.querySelectorAll('[role="menuitem"]').forEach((item) => {
    item.addEventListener('click', closeOverflowMenu);
  });
  document.addEventListener('click', (event) => {
    if (!event.target.closest('.subject-overflow-menu')) closeOverflowMenu();
  });
  document.addEventListener('keydown', (event) => {
    if (event.key === 'Escape') closeOverflowMenu();
  });

  function showToast(message, type = 'success') {
    let toastContainer = document.querySelector('[data-toast-container]');
    if (!toastContainer) {
      toastContainer = document.createElement('div');
      toastContainer.dataset.toastContainer = 'true';
      toastContainer.style.cssText = 'position:fixed;top:20px;right:20px;z-index:9999;display:flex;flex-direction:column;gap:8px;max-width:380px;pointer-events:none;';
      document.body.appendChild(toastContainer);
    }
    const toast = document.createElement('div');
    toast.className = `page-alert ${type}`;
    toast.style.cssText = 'pointer-events:auto;box-shadow:0 10px 25px rgba(0,0,0,0.12);margin:0;font-weight:600;font-size:12px;padding:12px 16px;border-radius:10px;transition:all 0.3s ease;';
    toast.textContent = message;
    toastContainer.appendChild(toast);
    setTimeout(() => {
      toast.style.opacity = '0';
      setTimeout(() => toast.remove(), 300);
    }, 4000);
  }

  function filteredRows() {
    const query = (searchInput?.value || "").trim().toLowerCase();
    const selectedClassId = classFilter?.value || "";
    const selectedTeacherId = teacherFilter?.value || "";
    return rows.filter((row) => {
      const matchesText = (row.dataset.search || "").toLowerCase().includes(query);
      const matchesClass = !selectedClassId || row.dataset.classId === selectedClassId;
      const teacherIds = (row.dataset.teacherIds || "").split(",").filter((id) => id && id !== "null");
      const matchesTeacher = !selectedTeacherId || (selectedTeacherId === "UNASSIGNED" ? teacherIds.length === 0 : teacherIds.includes(selectedTeacherId));
      return matchesText && matchesClass && matchesTeacher;
    });
  }

  function renderTable() {
    const visibleRows = filteredRows().sort((first, second) => {
      const firstValue =
        sortColumn === "class"
          ? (first.cells[1]?.textContent || "").trim().toLowerCase()
          : (first.dataset.name || "").toLowerCase();
      const secondValue =
        sortColumn === "class"
          ? (second.cells[1]?.textContent || "").trim().toLowerCase()
          : (second.dataset.name || "").toLowerCase();
      return firstValue.localeCompare(secondValue) * (sortAscending ? 1 : -1);
    });
    const pageCount = Math.max(1, Math.ceil(visibleRows.length / pageSize));
    currentPage = Math.min(currentPage, pageCount);
    const pageStart = (currentPage - 1) * pageSize;
    const pageRows = new Set(visibleRows.slice(pageStart, pageStart + pageSize));
    if (rows[0]?.parentElement)
      visibleRows.forEach((row) => rows[0].parentElement.appendChild(row));
    rows.forEach((row) => {
      row.hidden = !pageRows.has(row);
    });

    const count = document.querySelector("[data-subject-result-count]");
    if (count)
      count.textContent = `${visibleRows.length} ${visibleRows.length === 1 ? "subject" : "subjects"}`;
    const label = document.querySelector("[data-subject-page-label]");
    if (label) label.textContent = `Page ${currentPage} of ${pageCount}`;
    const previous = document.querySelector("[data-page-previous]");
    const next = document.querySelector("[data-page-next]");
    if (previous) previous.disabled = currentPage <= 1;
    if (next) next.disabled = currentPage >= pageCount;

    const noResults = document.querySelector("[data-subject-no-results]");
    if (noResults) noResults.hidden = visibleRows.length !== 0 || rows.length === 0;
    const pagination = document.querySelector("[data-subject-pagination]");
    if (pagination) pagination.hidden = visibleRows.length <= pageSize;
    const clear = document.querySelector("[data-clear-subject-filters]");
    if (clear) clear.hidden = !(searchInput?.value || classFilter?.value || teacherFilter?.value);
    const numbers = document.querySelector("[data-page-numbers]");
    if (numbers) {
      numbers.replaceChildren();
      for (let page = 1; page <= pageCount; page += 1) {
        const button = document.createElement("button");
        button.type = "button";
        button.textContent = String(page);
        button.classList.toggle("active", page === currentPage);
        button.setAttribute("aria-label", `Page ${page}`);
        if (page === currentPage) button.setAttribute("aria-current", "page");
        button.addEventListener("click", () => { currentPage = page; renderTable(); });
        numbers.append(button);
      }
    }
  }

  [searchInput, classFilter, teacherFilter].forEach((control) => {
    control?.addEventListener(control === searchInput ? "input" : "change", () => {
      currentPage = 1;
      renderTable();
    });
  });
  document.querySelector("[data-sort-subject='name']")?.addEventListener("click", () => {
    sortAscending = sortColumn === "name" ? !sortAscending : true;
    sortColumn = "name";
    renderTable();
  });
  document.querySelector("[data-sort-subject='class']")?.addEventListener("click", () => {
    sortAscending = sortColumn === "class" ? !sortAscending : true;
    sortColumn = "class";
    renderTable();
  });
  document.querySelector("[data-page-previous]")?.addEventListener("click", () => { currentPage = Math.max(1, currentPage - 1); renderTable(); });
  document.querySelector("[data-page-next]")?.addEventListener("click", () => { currentPage += 1; renderTable(); });

  document.querySelector("[data-clear-subject-filters]")?.addEventListener("click", () => {
    if (searchInput) searchInput.value = "";
    if (classFilter) classFilter.value = "";
    if (teacherFilter) teacherFilter.value = "";
    currentPage = 1;
    renderTable();
  });

  document.querySelector("[data-refresh-subjects]")?.addEventListener("click", () => window.location.reload());

  // --- Export Subjects Excel ---
  document.querySelector("[data-export-subjects]")?.addEventListener("click", async () => {
    try {
      let url = "/subjects/manage/export";
      const params = new URLSearchParams();
      if (searchInput?.value.trim()) params.set("search", searchInput.value.trim());
      if (classFilter?.value) params.set("classId", classFilter.value);
      if (teacherFilter?.value) params.set("teacherId", teacherFilter.value);
      if (params.toString()) url += "?" + params.toString();

      const response = await fetch(url);
      if (!response.ok) throw new Error("Export failed");
      const blob = await response.blob();
      const blobUrl = URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = blobUrl;
      a.download = `subjects-${new Date().toISOString().slice(0, 10)}.xlsx`;
      document.body.appendChild(a);
      a.click();
      a.remove();
      URL.revokeObjectURL(blobUrl);
      showToast("Subjects exported successfully!", "success");
    } catch (_) {
      showToast("Could not export subjects Excel.", "error");
    }
  });

  // --- Assign Teacher Form ---
  document.querySelectorAll("[data-assign-teacher-form]").forEach((form) => {
    form.addEventListener("submit", async (e) => {
      e.preventDefault();
      const submitBtn = form.querySelector('button[type="submit"]');
      const originalText = submitBtn.innerHTML;
      submitBtn.disabled = true;
      submitBtn.textContent = "Assigning...";

      const userId = form.elements.userId.value;
      const standardId = form.dataset.standardId;
      const subjectId = form.dataset.subjectId;

      try {
        const response = await fetch("/teacher-standard-subjects/list", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({
            userId: parseInt(userId),
            standardId: parseInt(standardId),
            subjectId: parseInt(subjectId),
            type: "SUBJECT_TEACHER",
            classTeacher: false
          })
        });
        const data = await response.json().catch(() => ({}));
        if (response.ok && data.success !== false) {
          showToast("Teacher assigned successfully!", "success");
          window.location.reload();
        } else {
          showToast(data.message || "Assignment failed.", "error");
        }
      } catch (_) {
        showToast("Network error during assignment.", "error");
      } finally {
        submitBtn.disabled = false;
        submitBtn.innerHTML = originalText;
      }
    });
  });

  // --- Remove Teacher Assignment ---
  document.querySelectorAll("[data-remove-assignment]").forEach((btn) => {
    btn.addEventListener("click", async (e) => {
      e.preventDefault();
      const id = btn.dataset.id;
      if (!confirm("Remove this teacher assignment?")) return;
      try {
        const response = await fetch(`/teacher-standard-subjects/${id}`, { method: "DELETE" });
        if (response.ok) {
          showToast("Assignment removed successfully!", "success");
          window.location.reload();
        } else {
          showToast("Could not remove assignment.", "error");
        }
      } catch (_) {
        showToast("Network error.", "error");
      }
    });
  });

  // --- Delete Subject ---
  document.querySelectorAll("[data-delete-subject]").forEach((btn) => {
    btn.addEventListener("click", async (e) => {
      e.preventDefault();
      const id = btn.dataset.id;
      const name = btn.dataset.name || "Subject";
      if (!confirm(`Delete subject "${name}"?`)) return;
      try {
        const response = await fetch(`/subjects/${id}`, { method: "DELETE" });
        const data = await response.json().catch(() => ({}));
        if (response.ok && data.success !== false) {
          showToast(`Subject "${name}" deleted successfully!`, "success");
          window.location.reload();
        } else {
          showToast(data.message || `Cannot delete "${name}".`, "error");
        }
      } catch (_) {
        showToast("Network error.", "error");
      }
    });
  });

  // --- Add / Edit Subject Dialog ---
  const subjectDialog = document.querySelector("[data-subject-dialog]");
  const saveSubjectForm = document.querySelector("[data-save-subject-form]");

  document.querySelectorAll("[data-open-subject-form]").forEach((button) => {
    button.addEventListener("click", () => openSubjectForm());
  });
  document.querySelectorAll("[data-edit-subject]").forEach((button) => {
    button.addEventListener("click", () => openSubjectForm(button.dataset));
  });
  document.querySelectorAll("[data-close-dialog]").forEach((button) => {
    button.addEventListener("click", () => subjectDialog?.close());
  });

  function openSubjectForm(subject = null) {
    if (!subjectDialog || !saveSubjectForm) return;
    saveSubjectForm.reset();
    saveSubjectForm.elements.id.value = subject?.id || "";
    saveSubjectForm.elements.standardId.value = subject?.standardId || "";
    saveSubjectForm.elements.name.value = subject?.name || "";
    saveSubjectForm.elements.code.value = subject?.code || "";
    saveSubjectForm.elements.description.value = subject?.description || "";
    saveSubjectForm.querySelector("[data-elective-toggle]").checked = subject?.elective === "true";
    const activeSetting = saveSubjectForm.querySelector("[data-active-setting]");
    const activeToggle = saveSubjectForm.querySelector("[data-active-toggle]");
    const activeValue = saveSubjectForm.querySelector("[data-active-value]");
    if (activeSetting) activeSetting.hidden = !subject;
    if (activeToggle) activeToggle.checked = subject ? subject.active === "true" : true;
    if (activeValue) activeValue.value = subject ? String(subject.active === "true") : "true";

    subjectDialog.querySelector("[data-dialog-title]").textContent = subject ? "Edit Subject" : "New Subject";
    subjectDialog.querySelector("[data-submit-label]").textContent = subject ? "Save Changes" : "Create Subject";
    subjectDialog.showModal();
  }

  saveSubjectForm?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const form = saveSubjectForm;
    const submitBtn = form.querySelector('button[type="submit"]');
    const originalText = submitBtn.textContent;
    submitBtn.disabled = true;
    submitBtn.textContent = "Saving...";

    const id = form.elements.id.value;
    const body = {
      standardId: parseInt(form.elements.standardId.value),
      name: form.elements.name.value.trim(),
      code: form.elements.code.value.trim() || null,
      description: form.elements.description.value.trim() || null,
      elective: form.querySelector("[data-elective-toggle]").checked,
      active: form.querySelector("[data-active-toggle]") ? form.querySelector("[data-active-toggle]").checked : true
    };

    try {
      const url = id ? `/subjects/${id}` : "/subjects/create";
      const method = id ? "PUT" : "POST";
      const response = await fetch(url, {
        method,
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(body)
      });
      const data = await response.json().catch(() => ({}));
      if (response.ok && data.success !== false) {
        showToast(`Subject ${id ? "updated" : "created"} successfully!`, "success");
        subjectDialog?.close();
        window.location.reload();
      } else {
        showToast(data.message || "Could not save subject.", "error");
      }
    } catch (_) {
      showToast("Network error.", "error");
    } finally {
      submitBtn.disabled = false;
      submitBtn.textContent = originalText;
    }
  });

  // --- Copy Subjects Form ---
  const copyDialog = document.querySelector("[data-copy-dialog]");
  const copySubjectsForm = document.querySelector("[data-copy-subjects-form]");

  document.querySelector("[data-open-copy-dialog]")?.addEventListener("click", () => {
    closeOverflowMenu();
    copyDialog?.showModal();
  });
  document.querySelectorAll("[data-close-copy-dialog]").forEach((button) => {
    button.addEventListener("click", () => copyDialog?.close());
  });

  // --- Manage students enrolled in an elective subject ---
  const electiveDialog = document.querySelector("[data-elective-dialog]");
  const electiveList = document.querySelector("[data-elective-list]");
  const electiveSearch = document.querySelector("[data-elective-search]");
  const electiveCount = document.querySelector("[data-elective-count]");
  const electiveError = document.querySelector("[data-elective-error]");
  const electiveSave = document.querySelector("[data-save-elective]");
  const electiveToggleAll = document.querySelector("[data-elective-toggle-all]");
  let electiveSubjectId = null;
  let electiveStudents = [];
  let selectedElectiveStudentIds = new Set();
  let electiveLoading = false;
  let electiveSaving = false;
  let electiveLoadFailed = false;

  function studentName(student) {
    const name = `${student.first_name || ""} ${student.last_name || ""}`.trim();
    return name || `Student ${student.id}`;
  }

  function renderElectiveStudents() {
    if (!electiveList) return;
    if (electiveCount) electiveCount.textContent = `${selectedElectiveStudentIds.size} of ${electiveStudents.length} selected`;
    if (electiveToggleAll) {
      electiveToggleAll.disabled = electiveLoading || electiveSaving || electiveLoadFailed || electiveStudents.length === 0;
      electiveToggleAll.textContent = electiveStudents.length > 0 && selectedElectiveStudentIds.size === electiveStudents.length ? "Clear all" : "Select all";
    }
    if (electiveSave) {
      electiveSave.disabled = electiveLoading || electiveSaving || electiveLoadFailed;
      electiveSave.textContent = electiveSaving ? "Saving…" : "Save students";
    }
    if (electiveLoading) {
      electiveList.innerHTML = '<div class="elective-student-state">Loading students…</div>';
      return;
    }
    const query = (electiveSearch?.value || "").trim().toLowerCase();
    const filtered = electiveStudents.filter((student) => studentName(student).toLowerCase().includes(query) || String(student.roll_number || "").toLowerCase().includes(query));
    if (!electiveStudents.length) {
      electiveList.innerHTML = '<div class="elective-student-state">No students are enrolled in this class yet.</div>';
      return;
    }
    if (!filtered.length) {
      electiveList.innerHTML = '<div class="elective-student-state">No students match your search.</div>';
      return;
    }
    electiveList.replaceChildren(...filtered.map((student) => {
      const label = document.createElement("label");
      label.className = "elective-student-row";
      const checkbox = document.createElement("input");
      checkbox.type = "checkbox";
      checkbox.checked = selectedElectiveStudentIds.has(Number(student.id));
      checkbox.disabled = electiveSaving;
      checkbox.addEventListener("change", () => {
        if (checkbox.checked) selectedElectiveStudentIds.add(Number(student.id));
        else selectedElectiveStudentIds.delete(Number(student.id));
        renderElectiveStudents();
      });
      const detail = document.createElement("span");
      detail.className = "elective-student-detail";
      const name = document.createElement("strong");
      name.textContent = studentName(student);
      detail.append(name);
      if (student.roll_number) {
        const roll = document.createElement("small");
        roll.textContent = `Roll number ${student.roll_number}`;
        detail.append(roll);
      }
      label.append(checkbox, detail);
      return label;
    }));
  }

  async function openElectiveStudents(button) {
    electiveSubjectId = button.dataset.id;
    electiveStudents = [];
    selectedElectiveStudentIds = new Set();
    electiveLoading = true;
    electiveLoadFailed = false;
    if (electiveSearch) electiveSearch.value = "";
    if (electiveError) { electiveError.hidden = true; electiveError.textContent = ""; }
    const title = document.querySelector("[data-elective-subject-name]");
    if (title) title.textContent = button.dataset.name || "";
    renderElectiveStudents();
    electiveDialog?.showModal();
    try {
      const response = await fetch(`/subjects/${encodeURIComponent(electiveSubjectId)}/students`);
      const payload = await response.json().catch(() => ({}));
      if (!response.ok || payload.success === false) throw new Error(payload.message || "Could not load students.");
      electiveStudents = payload.data?.students || [];
      selectedElectiveStudentIds = new Set(electiveStudents.filter((student) => student.enrolled).map((student) => Number(student.id)));
    } catch (error) {
      if (electiveError) { electiveError.textContent = error.message || "Could not load students."; electiveError.hidden = false; }
      electiveStudents = [];
      electiveLoadFailed = true;
    } finally {
      electiveLoading = false;
      renderElectiveStudents();
    }
  }

  document.querySelectorAll("[data-manage-elective]").forEach((button) => button.addEventListener("click", () => {
    button.closest(".subject-action-popover")?.classList.remove("open");
    openElectiveStudents(button);
  }));
  electiveSearch?.addEventListener("input", renderElectiveStudents);
  electiveToggleAll?.addEventListener("click", () => {
    if (selectedElectiveStudentIds.size === electiveStudents.length) selectedElectiveStudentIds.clear();
    else selectedElectiveStudentIds = new Set(electiveStudents.map((student) => Number(student.id)));
    renderElectiveStudents();
  });
  document.querySelectorAll("[data-close-elective-dialog]").forEach((button) => button.addEventListener("click", () => electiveDialog?.close()));
  electiveSave?.addEventListener("click", async () => {
    if (!electiveSubjectId || electiveLoading || electiveSaving) return;
    electiveSaving = true;
    if (electiveError) { electiveError.hidden = true; electiveError.textContent = ""; }
    renderElectiveStudents();
    try {
      const response = await fetch(`/subjects/${encodeURIComponent(electiveSubjectId)}/students`, {
        method: "PUT",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ student_ids: [...selectedElectiveStudentIds] })
      });
      const payload = await response.json().catch(() => ({}));
      if (!response.ok || payload.success === false) throw new Error(payload.message || "Could not save students.");
      electiveDialog?.close();
      showToast(payload.message || "Elective students saved.", "success");
    } catch (error) {
      if (electiveError) { electiveError.textContent = error.message || "Could not save students."; electiveError.hidden = false; }
    } finally {
      electiveSaving = false;
      renderElectiveStudents();
    }
  });

  copySubjectsForm?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const form = copySubjectsForm;
    const submitBtn = form.querySelector('button[type="submit"]');
    const originalText = submitBtn.textContent;
    submitBtn.disabled = true;
    submitBtn.textContent = "Copying...";

    const body = {
      from_standard_id: parseInt(form.elements.fromStandardId.value, 10),
      to_standard_id: parseInt(form.elements.toStandardId.value, 10)
    };

    try {
      const response = await fetch("/subjects/copy", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(body)
      });
      const data = await response.json().catch(() => ({}));
      if (response.ok && data.success !== false) {
        showToast("Subjects copied successfully!", "success");
        copyDialog?.close();
        window.location.reload();
      } else {
        showToast(data.message || "Copying failed.", "error");
      }
    } catch (_) {
      showToast("Network error.", "error");
    } finally {
      submitBtn.disabled = false;
      submitBtn.textContent = originalText;
    }
  });

  // Popover toggle
  document.querySelectorAll("[data-subject-menu]").forEach((button) => {
    button.addEventListener("click", (event) => {
      event.stopPropagation();
      const popover = button.parentElement.querySelector(".subject-action-popover");
      document.querySelectorAll(".subject-action-popover.open").forEach((menu) => {
        if (menu !== popover) menu.classList.remove("open");
      });
      popover?.classList.toggle("open");
    });
  });

  document.addEventListener("click", (event) => {
    if (event.target.closest(".subject-action-menu")) return;
    document.querySelectorAll(".subject-action-popover.open").forEach((menu) => menu.classList.remove("open"));
  });

  const requestedAction = new URLSearchParams(window.location.search);
  const requestedSubjectId = requestedAction.get('subjectId');
  const requestedSubjectAction = requestedAction.get('subjectAction');
  if (requestedSubjectId && requestedSubjectAction) {
    const targetRow = rows.find((row) => row.dataset.subjectId === requestedSubjectId);
    if (targetRow) {
      if (classFilter) classFilter.value = targetRow.dataset.classId || '';
      if (searchInput) searchInput.value = '';
      currentPage = 1;
      renderTable();
      window.setTimeout(() => {
        targetRow.scrollIntoView({ behavior: 'smooth', block: 'center' });
        if (requestedSubjectAction === 'edit') targetRow.querySelector('[data-edit-subject]')?.click();
        if (requestedSubjectAction === 'students') targetRow.querySelector('[data-manage-elective]')?.click();
        if (requestedSubjectAction === 'assign') {
          const trigger = targetRow.querySelector('.subject-assign-trigger');
          trigger?.click();
          targetRow.querySelector('[data-assign-teacher-form] select[name="userId"]')?.focus();
        }
      }, 0);
    }
  }
  renderTable();
})();
