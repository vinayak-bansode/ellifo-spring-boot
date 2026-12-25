(() => {
  const rows = [...document.querySelectorAll("[data-subject-row]")];
  const searchInput = document.querySelector("[data-subject-search]");
  const classFilter = document.querySelector("[data-class-filter]");
  const teacherFilter = document.querySelector("[data-teacher-filter]");
  const pageSize = 25;
  let currentPage = 1;
  let sortColumn = "name";
  let sortAscending = true;
  const selectedClassId = document.body.dataset.selectedClassId || "";
  if (selectedClassId && classFilter) {
    classFilter.value = selectedClassId;
    // Keep the shared dropdown trigger in sync with the class-scoped URL.
    classFilter.dispatchEvent(new Event("change", { bubbles: true }));
  }

  function filteredRows() {
    const query = (searchInput?.value || "").trim().toLowerCase();
    const selectedClassId = classFilter?.value || "";
    const selectedTeacherId = teacherFilter?.value || "";
    return rows.filter((row) => {
      const matchesText = (row.dataset.search || "")
        .toLowerCase()
        .includes(query);
      const matchesClass =
        !selectedClassId || row.dataset.classId === selectedClassId;
      const teacherIds = (row.dataset.teacherIds || "")
        .split(",")
        .filter(Boolean);
      const matchesTeacher =
        !selectedTeacherId || teacherIds.includes(selectedTeacherId);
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
    const pageRows = new Set(
      visibleRows.slice(pageStart, pageStart + pageSize),
    );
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
    const pageNumbers = document.querySelector("[data-page-numbers]");
    if (pageNumbers) {
      const pages =
        pageCount <= 7
          ? Array.from({ length: pageCount }, (_, index) => index + 1)
          : [
              1,
              ...(currentPage > 3 ? ["…"] : []),
              ...(currentPage > 2 && currentPage < pageCount - 1
                ? [currentPage]
                : []),
              ...(currentPage < pageCount - 2 ? ["…"] : []),
              pageCount,
            ];
      pageNumbers.replaceChildren(
        ...pages.map((page) => {
          if (page === "…") {
            const ellipsis = document.createElement("span");
            ellipsis.textContent = page;
            ellipsis.setAttribute("aria-hidden", "true");
            return ellipsis;
          }
          const button = document.createElement("button");
          button.type = "button";
          button.textContent = String(page);
          button.className = page === currentPage ? "active" : "";
          button.setAttribute("aria-label", `Page ${page}`);
          if (page === currentPage) button.setAttribute("aria-current", "page");
          button.addEventListener("click", () => {
            currentPage = page;
            renderTable();
          });
          return button;
        }),
      );
    }
    const pagination = document.querySelector("[data-subject-pagination]");
    if (pagination) pagination.hidden = pageCount <= 1;
    const clearButton = document.querySelector("[data-clear-subject-filters]");
    if (clearButton)
      clearButton.hidden =
        !searchInput?.value.trim() &&
        !classFilter?.value &&
        !teacherFilter?.value;
    const noResults = document.querySelector("[data-subject-no-results]");
    if (noResults)
      noResults.hidden = visibleRows.length !== 0 || rows.length === 0;
    if (noResults && visibleRows.length === 0 && rows.length > 0) {
      const query = searchInput?.value.trim() || "";
      const selectedClass = Boolean(classFilter?.value);
      const selectedTeacher = Boolean(teacherFilter?.value);
      const title = document.querySelector("[data-subject-empty-title]");
      const message = document.querySelector("[data-subject-empty-message]");
      if (query) {
        if (title) title.textContent = "No matching subjects";
        if (message)
          message.textContent =
            "No subjects match your search and selected filters.";
      } else if (selectedClass && selectedTeacher) {
        if (title) title.textContent = "No subjects match these filters";
        if (message)
          message.textContent =
            "Try a different class or teacher, or clear the filters.";
      } else if (selectedClass) {
        if (title) title.textContent = "No subjects in this class";
        if (message)
          message.textContent =
            "This class has no subjects yet. Choose another class or clear the class filter.";
      } else if (selectedTeacher) {
        if (title) title.textContent = "No subjects assigned to this teacher";
        if (message)
          message.textContent =
            "Choose another teacher or clear the teacher filter.";
      }
    }
  }

  [searchInput, classFilter, teacherFilter].forEach((control) => {
    control?.addEventListener(
      control === searchInput ? "input" : "change",
      () => {
        currentPage = 1;
        renderTable();
      },
    );
  });
  document
    .querySelector("[data-clear-subject-filters]")
    ?.addEventListener("click", () => {
      if (searchInput) searchInput.value = "";
      if (classFilter) classFilter.value = "";
      if (teacherFilter) teacherFilter.value = "";
      currentPage = 1;
      renderTable();
    });
  document
    .querySelector("[data-refresh-subjects]")
    ?.addEventListener("click", () => window.location.reload());
  const toolbarMenu = document.querySelector("[data-subject-toolbar-menu]");
  const toolbarMenuToggle = document.querySelector("[data-subject-toolbar-toggle]");
  function closeToolbarMenu() {
    if (!toolbarMenu || !toolbarMenuToggle) return;
    toolbarMenu.hidden = true;
    toolbarMenuToggle.setAttribute("aria-expanded", "false");
  }
  toolbarMenuToggle?.addEventListener("click", () => {
    if (!toolbarMenu) return;
    toolbarMenu.hidden = !toolbarMenu.hidden;
    toolbarMenuToggle.setAttribute("aria-expanded", String(!toolbarMenu.hidden));
  });
  document.addEventListener("click", (event) => {
    if (!event.target.closest(".subject-toolbar-overflow")) closeToolbarMenu();
  });
  document.addEventListener("keydown", (event) => {
    if (event.key === "Escape") closeToolbarMenu();
  });

  document.querySelector("[data-export-subjects]")?.addEventListener("click", (event) => {
    closeToolbarMenu();
    const exportButton = event.currentTarget;
    const exportUrl = new URL(exportButton.dataset.exportUrl, window.location.href);
    if (searchInput?.value.trim()) exportUrl.searchParams.set("search", searchInput.value.trim());
    if (classFilter?.value) exportUrl.searchParams.set("classId", classFilter.value);
    if (teacherFilter?.value) exportUrl.searchParams.set("teacherId", teacherFilter.value);
    window.location.assign(exportUrl.toString());
  });
  document.querySelectorAll("[data-sort-subject]").forEach((button) => {
    button.addEventListener("click", () => {
      const requestedColumn = button.dataset.sortSubject;
      sortAscending = requestedColumn === sortColumn ? !sortAscending : true;
      sortColumn = requestedColumn;
      renderTable();
    });
  });
  document
    .querySelector("[data-page-previous]")
    ?.addEventListener("click", () => {
      currentPage -= 1;
      renderTable();
    });
  document.querySelector("[data-page-next]")?.addEventListener("click", () => {
    currentPage += 1;
    renderTable();
  });

  document.querySelectorAll("[data-subject-menu]").forEach((button) => {
    button.addEventListener("click", (event) => {
      event.stopPropagation();
      const popover = button.parentElement.querySelector(
        ".subject-action-popover",
      );
      document
        .querySelectorAll(".subject-action-popover.open")
        .forEach((menu) => {
          if (menu !== popover) menu.classList.remove("open");
        });
      popover?.classList.toggle("open");
    });
  });
  document.addEventListener("click", (event) => {
    if (event.target.closest(".subject-action-menu")) return;
    document
      .querySelectorAll(".subject-action-popover.open")
      .forEach((menu) => menu.classList.remove("open"));
  });

  const subjectDialog = document.querySelector("[data-subject-dialog]");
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
    if (!subjectDialog) return;
    const form = subjectDialog.querySelector("form");
    form.reset();
    form.elements.id.value = subject?.id || "";
    form.elements.standardId.value = subject?.standardId || "";
    form.elements.name.value = subject?.name || "";
    form.elements.code.value = subject?.code || "";
    form.elements.description.value = subject?.description || "";
    form.querySelector("[data-elective-toggle]").checked =
      subject?.elective === "true";
    const activeSetting = form.querySelector("[data-active-setting]");
    const activeToggle = form.querySelector("[data-active-toggle]");
    const activeValue = form.querySelector("[data-active-value]");
    if (activeSetting) activeSetting.hidden = !subject;
    if (activeToggle) activeToggle.checked = subject ? subject.active === "true" : true;
    if (activeValue) activeValue.value = subject ? String(subject.active === "true") : "true";
    subjectDialog.querySelector("[data-dialog-title]").textContent = subject
      ? "Edit Subject"
      : "New Subject";
    subjectDialog.querySelector("[data-submit-label]").textContent = subject
      ? "Save Changes"
      : "Create Subject";
    subjectDialog.showModal();
  }

  subjectDialog?.querySelector("form")?.addEventListener("submit", (event) => {
    const form = event.currentTarget;
    form.querySelector("[data-elective-value]").value = form.querySelector(
      "[data-elective-toggle]",
    ).checked;
    const activeToggle = form.querySelector("[data-active-toggle]");
    if (activeToggle) {
      form.querySelector("[data-active-value]").value = activeToggle.checked;
    }
  });

  const copyDialog = document.querySelector("[data-copy-dialog]");
  const copyTarget = copyDialog?.querySelector("[data-copy-target]");
  const copySource = copyDialog?.querySelector("[data-copy-source]");
  document
    .querySelector("[data-open-copy-dialog]")
    ?.addEventListener("click", () => {
      closeToolbarMenu();
      copyDialog?.showModal();
    });
  document.querySelectorAll("[data-close-copy-dialog]").forEach((button) => {
    button.addEventListener("click", () => copyDialog?.close());
  });
  copyTarget?.addEventListener("change", () => {
    [...copySource.options].forEach((option) => {
      option.disabled =
        option.value !== "" && option.value === copyTarget.value;
    });
    if (copySource.value === copyTarget.value) copySource.value = "";
  });
  copyDialog?.querySelector("form")?.addEventListener("submit", (event) => {
    if (copySource.value && copySource.value === copyTarget.value) {
      event.preventDefault();
      copySource.setCustomValidity("Choose a different source class.");
      copySource.reportValidity();
      return;
    }
    copySource.setCustomValidity("");
  });

  document.querySelectorAll("[data-confirm-delete]").forEach((button) => {
    button.addEventListener("click", (event) => {
      if (!window.confirm(button.dataset.confirmDelete)) event.preventDefault();
    });
  });
  renderTable();
})();
