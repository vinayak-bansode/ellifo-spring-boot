(() => {
  const classDialog = document.querySelector('[data-class-dialog]');
  const classSearch = document.querySelector('[data-class-search]');
  const classCards = [...document.querySelectorAll('.class-card')];
  const streamFilters = [...document.querySelectorAll('[data-stream-filter]')];
  let selectedStream = '';
  document.querySelector('[data-class-switcher]')?.addEventListener('change', (event) => {
    if (event.target.value) window.ellifoNavigate(event.target.value);
  });

  classCards.forEach((card) => {
    if (card.closest('.class-detail-page')) return;
    card.tabIndex = 0;
    card.setAttribute('aria-label', `Open ${card.querySelector('h3')?.textContent.trim() || 'class'} details`);
    const open = () => window.ellifoNavigate(card.dataset.classDetailUrl);
    card.addEventListener('click', (event) => {
      if (event.target.closest('a, button, input, select, textarea, form, nav, .class-panel, footer')) return;
      open();
    });
    card.addEventListener('keydown', (event) => {
      if (event.target !== card || !['Enter', ' '].includes(event.key)) return;
      event.preventDefault();
      open();
    });
  });
  function filterClassStudents() {
    const query = document.querySelector('[data-class-student-search]')?.value.trim().toLowerCase() || '';
    const status = document.querySelector('[data-class-student-status]')?.value || '';
    let visible = 0;
    document.querySelectorAll('[data-class-student-row]').forEach((row) => {
      row.hidden = !(row.dataset.search || '').toLowerCase().includes(query)
        || (status !== '' && row.dataset.status !== status);
      if (!row.hidden) visible++;
    });
    const empty = document.querySelector('[data-class-student-empty]');
    if (empty) empty.hidden = visible > 0;
  }
  document.querySelector('[data-class-student-search]')?.addEventListener('input', filterClassStudents);
  document.querySelector('[data-class-student-status]')?.addEventListener('change', filterClassStudents);

  document.querySelectorAll('[data-remove-assignment]').forEach(button => {
    button.addEventListener('click', async () => {
      if (!window.confirm('Remove this teacher assignment?')) return;
      button.disabled = true;
      try {
        const response = await fetch(`/teacher-standard-subjects/${encodeURIComponent(button.dataset.id)}`, {
          method: 'DELETE', headers: { Accept: 'application/json' },
        });
        const result = await response.json().catch(() => ({}));
        if (!response.ok || result.success === false) throw new Error(result.message || 'Could not remove assignment.');
        window.location.reload();
      } catch (error) {
        window.showToast?.(error.message || 'Could not remove assignment.', 'error');
        button.disabled = false;
      }
    });
  });

  // Quick-add uses the existing SubjectController JSON endpoint.
  document.querySelectorAll('.quick-subject-form').forEach((form) => {
    form.addEventListener('submit', async (event) => {
      event.preventDefault();
      const name = form.elements.name.value.trim();
      const standardId = Number(form.dataset.standardId);
      const button = form.querySelector('button[type="submit"]');
      const originalText = button.textContent;
      if (!name || !standardId) return;
      button.disabled = true;
      button.textContent = 'Adding…';
      try {
        const response = await fetch('/subjects/create', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
          body: JSON.stringify({ name, standard_id: standardId }),
        });
        const result = await response.json().catch(() => ({}));
        if (!response.ok || result.success !== true) {
          throw new Error(result.message || 'Could not add the subject.');
        }
        showToast(result.message || 'Subject added to the class.');
        window.setTimeout(() => window.location.reload(), 700);
      } catch (error) {
        showToast(error.message || 'Could not add the subject.', 'error');
        button.disabled = false;
        button.textContent = originalText;
      }
    });
  });

  // The New Class button and each card's Edit action use the same form.
  document.querySelectorAll('[data-open-class-form]').forEach((button) => {
    button.addEventListener('click', () => openClassForm());
  });
  document.querySelectorAll('[data-edit-class]').forEach((button) => {
    button.addEventListener('click', () => openClassForm(button.dataset));
  });
  document.querySelectorAll('[data-close-dialog]').forEach((button) => {
    button.addEventListener('click', () => classDialog?.close());
  });

  // Handle Class Creation and Edit Form via AJAX
  classDialog?.querySelector('[data-save-class-form]')?.addEventListener('submit', async (event) => {
    event.preventDefault();
    const form = event.target;
    const submitBtn = form.querySelector('button[type="submit"]');
    const originalText = submitBtn.textContent;
    submitBtn.disabled = true;
    submitBtn.textContent = 'Saving…';
    const id = form.elements.id.value;
    const isEdit = Boolean(id);
    const body = {
      class_name: form.elements.className.value.trim(),
      section: form.elements.section.value.trim(),
      stream: form.elements.stream.value.trim() || null,
      room_name: form.elements.roomName.value.trim() || null,
    };
    try {
      const url = isEdit ? `/standards/${encodeURIComponent(id)}` : '/standards/create';
      const method = isEdit ? 'PUT' : 'POST';
      const response = await fetch(url, {
        method,
        headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
        body: JSON.stringify(body),
      });
      const result = await response.json().catch(() => ({}));
      if (!response.ok || result.success === false) {
        throw new Error(result.message || `Could not ${isEdit ? 'update' : 'create'} class.`);
      }
      classDialog.close();
      showToast(result.message || `Class ${isEdit ? 'updated' : 'created'} successfully.`);
      window.setTimeout(() => window.location.reload(), 500);
    } catch (error) {
      showToast(error.message || 'Error saving class.', 'error');
    } finally {
      submitBtn.disabled = false;
      submitBtn.textContent = originalText;
    }
  });

  const classTeacherDialog = document.querySelector('[data-class-teacher-dialog]');
  const classImportDialog = document.querySelector('[data-class-import-dialog]');
  document.querySelectorAll('[data-open-class-teacher]').forEach((button) => {
    button.addEventListener('click', () => {
      const menu = button.closest('.class-actions')?.querySelector('.class-menu');
      menu?.classList.remove('open');
      const form = classTeacherDialog?.querySelector('form');
      if (!form || !classTeacherDialog) return;
      form.elements.standardId.value = button.dataset.standardId || '';
      form.elements.userId.value = button.dataset.currentTeacherId || '';
      form.elements.standardId.dispatchEvent(new Event('change', { bubbles: true }));
      form.elements.userId.dispatchEvent(new Event('change', { bubbles: true }));
      const currentTeacherNote = classTeacherDialog.querySelector('[data-current-teacher-note]');
      currentTeacherNote.textContent = button.dataset.currentTeacherName
        ? `Current class teacher: ${button.dataset.currentTeacherName}`
        : 'No class teacher is assigned yet.';
      classTeacherDialog.showModal();
    });
  });
  document.querySelectorAll('[data-close-class-teacher]').forEach((button) => {
    button.addEventListener('click', () => classTeacherDialog?.close());
  });

  // Handle Class Teacher Assign Form via AJAX
  classTeacherDialog?.querySelector('form')?.addEventListener('submit', async (event) => {
    event.preventDefault();
    const form = event.target;
    const submitBtn = form.querySelector('button[type="submit"]');
    const originalText = submitBtn.textContent;
    submitBtn.disabled = true;
    submitBtn.textContent = 'Assigning…';
    try {
      const response = await fetch('/teacher-standard-subjects/create', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
        body: JSON.stringify({
          user_id: Number(form.elements.userId.value),
          standard_id: Number(form.elements.standardId.value),
          type: 'CLASS_TEACHER',
          class_teacher: true,
        }),
      });
      const result = await response.json().catch(() => ({}));
      if (response.ok && result.success !== false) {
        classTeacherDialog?.close();
        showToast('Class teacher assigned successfully.');
        window.setTimeout(() => window.location.reload(), 450);
      } else {
        showToast(result.message || 'Class teacher assignment failed.', 'error');
      }
    } catch (error) {
      showToast(error.message || 'Network error while assigning the class teacher.', 'error');
    } finally {
      submitBtn.disabled = false;
      submitBtn.textContent = originalText;
    }
  });

  document.querySelectorAll('[data-open-class-import]').forEach((button) => {
    button.addEventListener('click', () => {
      const menu = button.closest('.class-actions')?.querySelector('.class-menu');
      menu?.classList.remove('open');
      const form = classImportDialog?.querySelector('[data-class-import-form]');
      if (!form || !classImportDialog) return;
      form.action = `${form.dataset.importBase}/${button.dataset.classId}/students/import`;
      classImportDialog.querySelector('[data-import-class-name]').textContent = button.dataset.className || 'Selected class';
      form.reset();
      classImportDialog.showModal();
    });
  });
  document.querySelectorAll('[data-close-class-import]').forEach((button) => {
    button.addEventListener('click', () => classImportDialog?.close());
  });

  // Handle Student Import Form via AJAX
  classImportDialog?.querySelector('[data-class-import-form]')?.addEventListener('submit', async (event) => {
    event.preventDefault();
    const form = event.target;
    const submitBtn = form.querySelector('button[type="submit"]');
    const originalText = submitBtn.textContent;
    submitBtn.disabled = true;
    submitBtn.textContent = 'Uploading & Importing...';
    try {
      const formData = new FormData(form);
      const response = await fetch(form.action, { method: 'POST', body: formData });
      if (response.ok) {
        classImportDialog?.close();
        window.location.reload();
      } else {
        alert('Import failed. Please check the Excel file format.');
      }
    } catch (_) {
      alert('Network error during import.');
    } finally {
      submitBtn.disabled = false;
      submitBtn.textContent = originalText;
    }
  });

  const copyDialog = document.querySelector('[data-class-copy-dialog]');
  const copyTarget = copyDialog?.querySelector('[data-copy-target]');
  const copySource = copyDialog?.querySelector('[data-copy-source]');
  const copyTargetLabel = copyDialog?.querySelector('[data-copy-target-label]');
  const copySubmit = copyDialog?.querySelector('[data-copy-submit]');
  document.querySelectorAll('[data-open-class-copy]').forEach((button) => {
    button.addEventListener('click', () => {
      if (!copyDialog || !copyTarget || !copySource) return;
      copyTarget.value = button.dataset.targetClass || '';
      const card = button.closest('.class-card');
      const className = card?.querySelector('.class-card-title h3')?.textContent.trim() || 'Selected class';
      const section = card?.querySelector('.class-section')?.textContent.trim();
      if (copyTargetLabel) copyTargetLabel.textContent = section ? `${className} · ${section}` : className;
      copySource.value = '';
      if (copySubmit) copySubmit.disabled = true;
      [...copySource.options].forEach((option) => {
        option.disabled = option.value !== '' && option.value === copyTarget.value;
      });
      copySource.dispatchEvent(new Event('change', { bubbles: true }));
      copyDialog.showModal();
    });
  });
  document.querySelectorAll('[data-close-class-copy]').forEach((button) => {
    button.addEventListener('click', () => copyDialog?.close());
  });
  copySource?.addEventListener('change', () => {
    if (copySubmit) copySubmit.disabled = !copySource.value;
  });
  copyDialog?.querySelector('form')?.addEventListener('submit', async (event) => {
    event.preventDefault();
    if (!copySource?.value || !copyTarget?.value) {
      showToast('Choose a source class before copying subjects.', 'error');
      return;
    }
    if (copySource.value === copyTarget.value) {
      copySource.setCustomValidity('Choose a different source class.');
      copySource.reportValidity();
      showToast('Choose a different source class.', 'error');
      return;
    }
    copySource.setCustomValidity('');

    const submitButton = copySubmit;
    const originalLabel = submitButton?.innerHTML;
    if (submitButton) {
      submitButton.disabled = true;
      submitButton.textContent = 'Copying…';
    }

    try {
      const response = await fetch('/subjects/copy', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
        body: JSON.stringify({
          from_standard_id: Number(copySource.value),
          to_standard_id: Number(copyTarget.value),
        }),
      });
      const result = await response.json().catch(() => ({}));
      if (!response.ok || result.success !== true) {
        throw new Error(result.message || `Could not copy subjects (${response.status}).`);
      }

      const details = result.data || {};
      const created = Number(details.created_count || 0);
      const skipped = Number(details.skipped_count || 0);
      const summary = created
        ? `${created} subject${created === 1 ? '' : 's'} copied${skipped ? `; ${skipped} already existed` : ''}.`
        : 'No new subjects copied; the target class already has them.';
      copyDialog?.close();
      showToast(summary, 'success');
      window.setTimeout(() => window.location.reload(), 900);
    } catch (error) {
      showToast(error.message || 'Could not copy subjects.', 'error');
    } finally {
      if (submitButton) {
        submitButton.disabled = false;
        submitButton.innerHTML = originalLabel || '<i class="iconsax icon-copy-copy" aria-hidden="true"></i>Copy subjects';
      }
    }
  });

  function openClassForm(classDetails = null) {
    if (!classDialog) return;
    const form = classDialog.querySelector('form');
    form.reset();
    form.elements.id.value = classDetails?.id || '';
    form.elements.className.value = classDetails?.className || '';
    form.elements.section.value = classDetails?.section || '';
    form.elements.stream.value = classDetails?.stream || '';
    form.elements.roomName.value = classDetails?.room || '';
    classDialog.querySelector('[data-dialog-title]').textContent = classDetails ? 'Edit Class' : 'New Class';
    classDialog.querySelector('[data-class-submit-label]').textContent = classDetails ? 'Update Class' : 'Create Class';
    classDialog.showModal();
  }

  // Filter the already scoped class list without making a second API request.
  function filterClasses() {
    const query = classSearch?.value.trim().toLowerCase() || '';
    let visibleCount = 0;
    let classesWithoutSubjects = 0;
    classCards.forEach((card) => {
      const matchesQuery = (card.dataset.search || '').toLowerCase().includes(query);
      const cardStream = (card.dataset.stream || '').trim().toLowerCase();
      const matchesStream = !selectedStream || cardStream === selectedStream;
      const matches = matchesQuery && matchesStream;
      card.hidden = !matches;
      if (matches) {
        visibleCount += 1;
        if (card.querySelector('.class-empty')) classesWithoutSubjects += 1;
      }
    });
    const resultCount = document.querySelector('[data-class-result-count]');
    if (resultCount) resultCount.textContent = `${visibleCount} ${visibleCount === 1 ? 'class' : 'classes'}`;
    const emptyClassCount = document.querySelector('[data-empty-class-count]');
    if (emptyClassCount) emptyClassCount.textContent = classesWithoutSubjects;
    const noResults = document.querySelector('[data-class-no-results]');
    if (noResults) noResults.hidden = visibleCount !== 0 || classCards.length === 0;
  }
  classSearch?.addEventListener('input', filterClasses);
  streamFilters.forEach((button) => button.addEventListener('click', () => {
    selectedStream = (button.dataset.streamFilter || '').trim().toLowerCase();
    streamFilters.forEach((filter) => filter.classList.toggle('active', filter === button));
    filterClasses();
  }));
  document.querySelector('[data-refresh-classes]')?.addEventListener('click', () => window.location.reload());
  function activateClassTab(button) {
    const card = button.closest('.class-card') || document.querySelector('.class-detail-card');
    const workspace = button.closest('.class-detail-page') || card;
    const tab = button.dataset.classTab;
    workspace?.querySelectorAll('[data-class-tab]').forEach((item) => {
      item.classList.toggle('active', item === button);
      item.setAttribute('aria-pressed', String(item === button));
      if (item === button) item.setAttribute('aria-current', 'page');
      else item.removeAttribute('aria-current');
    });
    card?.querySelectorAll('[data-class-panel]').forEach((panel) => {
      const active = panel.dataset.classPanel === tab;
      panel.classList.toggle('active', active);
      panel.hidden = !active;
    });
    if (card?.closest('.class-detail-page')) {
      const url = new URL(window.location.href);
      url.searchParams.set('tab', tab);
      window.history.replaceState({}, '', url);
    }
  }
  const classTabs = [...document.querySelectorAll('[data-class-tab]')];
  document.querySelector('[data-open-class-student]')?.addEventListener('click', () => {
    const button = classTabs.find(item => item.dataset.classTab === 'add-student');
    if (button) activateClassTab(button);
  });
  classTabs.forEach(button => button.addEventListener('click', () => activateClassTab(button)));
  if (document.querySelector('.class-detail-page')) {
    const params = new URLSearchParams(window.location.search);
    const requestedTab = classTabs.find(button => button.dataset.classTab === params.get('tab')) || classTabs[0];
    if (requestedTab) activateClassTab(requestedTab);
    if (params.get('saved') === '1') {
      window.showToast?.('Student added to the class.', 'success');
      const url = new URL(window.location.href); url.searchParams.delete('saved');
      window.history.replaceState({}, '', url);
    }
  }
  filterClasses();

  // Keep each small action menu associated with only one class card.
  document.querySelectorAll('[data-class-menu]').forEach((button) => {
    button.addEventListener('click', () => {
      const menu = button.nextElementSibling;
      document.querySelectorAll('.class-menu.open').forEach((openMenu) => {
        if (openMenu !== menu) openMenu.classList.remove('open');
      });
      menu?.classList.toggle('open');
    });
  });
  document.addEventListener('click', (event) => {
    if (!event.target.closest('.class-actions')) {
      document.querySelectorAll('.class-menu.open').forEach((menu) => menu.classList.remove('open'));
    }
  });

  document.querySelectorAll('[data-class-subject-menu]').forEach((button) => {
    button.addEventListener('click', (event) => {
      event.stopPropagation();
      const menu = button.nextElementSibling;
      const opening = !menu?.classList.contains('open');
      document.querySelectorAll('.class-subject-menu.open').forEach((item) => item.classList.remove('open'));
      document.querySelectorAll('[data-class-subject-menu][aria-expanded="true"]').forEach((button) => button.setAttribute('aria-expanded', 'false'));
      if (opening) {
        menu?.classList.add('open');
        button.setAttribute('aria-expanded', 'true');
        if (menu) {
          menu.style.visibility = 'hidden';
          const rect = button.getBoundingClientRect();
          const width = menu.offsetWidth;
          const height = menu.offsetHeight;
          const left = Math.max(8, Math.min(window.innerWidth - width - 8, rect.right - width));
          const top = rect.bottom + height + 8 <= window.innerHeight
            ? rect.bottom + 5
            : Math.max(8, rect.top - height - 5);
          menu.style.left = `${left}px`;
          menu.style.right = 'auto';
          menu.style.top = `${top}px`;
          menu.style.visibility = '';
        }
      }
    });
  });
  document.querySelectorAll('[data-delete-class-subject]').forEach((button) => {
    button.addEventListener('click', async () => {
      const id = button.dataset.id;
      const name = button.dataset.name || 'Subject';
      if (!id || !window.confirm(`Delete subject "${name}"?`)) return;
      button.disabled = true;
      try {
        const response = await fetch(`/subjects/${encodeURIComponent(id)}`, { method: 'DELETE', headers: { Accept: 'application/json' } });
        const payload = await response.json().catch(() => ({}));
        if (!response.ok || payload.success === false) throw new Error(payload.message || `Could not delete ${name}.`);
        showToast(`Subject "${name}" deleted.`);
        window.setTimeout(() => window.location.reload(), 500);
      } catch (error) {
        showToast(error.message || `Could not delete ${name}.`, 'error');
        button.disabled = false;
      }
    });
  });
  const classSubjectAssignDialog = document.querySelector('[data-class-subject-assign-dialog]');
  const classSubjectAssignForm = classSubjectAssignDialog?.querySelector('[data-class-subject-assign-form]');
  document.querySelectorAll('[data-assign-class-subject]').forEach((button) => {
    button.addEventListener('click', () => {
      button.closest('.class-subject-menu')?.classList.remove('open');
      button.closest('.class-subject-menu-wrap')?.querySelector('[data-class-subject-menu]')?.setAttribute('aria-expanded', 'false');
      if (!classSubjectAssignForm || !classSubjectAssignDialog) return;
      classSubjectAssignForm.reset();
      classSubjectAssignForm.elements.subjectId.value = button.dataset.id || '';
      classSubjectAssignForm.elements.standardId.value = button.dataset.standardId || '';
      classSubjectAssignDialog.querySelector('[data-assign-subject-label]').textContent = `Assigning for ${button.dataset.name || 'this subject'}`;
      classSubjectAssignDialog.showModal();
    });
  });
  document.querySelectorAll('[data-close-class-subject-assign]').forEach((button) => {
    button.addEventListener('click', () => classSubjectAssignDialog?.close());
  });
  classSubjectAssignForm?.addEventListener('submit', async (event) => {
    event.preventDefault();
    const form = event.currentTarget;
    const submit = form.querySelector('button[type="submit"]');
    const originalText = submit.textContent;
    submit.disabled = true;
    submit.textContent = 'Assigning…';
    const body = {
      user_id: Number(form.elements.userId.value),
      standard_id: Number(form.elements.standardId.value),
      subject_id: Number(form.elements.subjectId.value),
      type: 'SUBJECT_TEACHER',
      class_teacher: false,
    };
    try {
      const response = await fetch('/teacher-standard-subjects/create', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
        body: JSON.stringify(body),
      });
      const result = await response.json().catch(() => ({}));
      if (!response.ok || result.success === false) throw new Error(result.message || 'Could not assign this teacher.');
      classSubjectAssignDialog?.close();
      showToast('Teacher assigned successfully.');
      window.setTimeout(() => window.location.reload(), 450);
    } catch (error) {
      showToast(error.message || 'Could not assign this teacher.', 'error');
    } finally {
      submit.disabled = false;
      submit.textContent = originalText;
    }
  });
  const classSubjectEditDialog = document.querySelector('[data-class-subject-edit-dialog]');
  const classSubjectEditForm = classSubjectEditDialog?.querySelector('[data-class-subject-edit-form]');
  document.querySelectorAll('[data-edit-class-subject]').forEach((button) => {
    button.addEventListener('click', () => {
      button.closest('.class-subject-menu')?.classList.remove('open');
      button.closest('.class-subject-menu-wrap')?.querySelector('[data-class-subject-menu]')?.setAttribute('aria-expanded', 'false');
      if (!classSubjectEditForm || !classSubjectEditDialog) return;
      classSubjectEditForm.elements.id.value = button.dataset.id || '';
      classSubjectEditForm.elements.standardId.value = button.dataset.standardId || '';
      classSubjectEditForm.elements.name.value = button.dataset.name || '';
      classSubjectEditForm.elements.code.value = button.dataset.code || '';
      classSubjectEditForm.elements.description.value = button.dataset.description || '';
      classSubjectEditForm.querySelector('[data-elective-toggle]').checked = button.dataset.elective === 'true';
      classSubjectEditForm.elements.active.value = 'true';
      classSubjectEditDialog.showModal();
    });
  });
  document.querySelectorAll('[data-close-class-subject-edit]').forEach((button) => {
    button.addEventListener('click', () => classSubjectEditDialog?.close());
  });
  classSubjectEditForm?.addEventListener('submit', async (event) => {
    event.preventDefault();
    const form = event.currentTarget;
    const submit = form.querySelector('button[type="submit"]');
    const originalText = submit.textContent;
    submit.disabled = true;
    submit.textContent = 'Saving…';
    const id = form.elements.id.value;
    const body = {
      standardId: Number(form.elements.standardId.value),
      name: form.elements.name.value.trim(),
      code: form.elements.code.value.trim() || null,
      description: form.elements.description.value.trim() || null,
      elective: form.querySelector('[data-elective-toggle]').checked,
      active: true,
    };
    try {
      const response = await fetch(`/subjects/${encodeURIComponent(id)}`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
        body: JSON.stringify(body),
      });
      const result = await response.json().catch(() => ({}));
      if (!response.ok || result.success === false) throw new Error(result.message || 'Could not update subject.');
      classSubjectEditDialog?.close();
      showToast('Subject updated successfully.');
      window.setTimeout(() => window.location.reload(), 450);
    } catch (error) {
      showToast(error.message || 'Could not update subject.', 'error');
    } finally {
      submit.disabled = false;
      submit.textContent = originalText;
    }
  });
  document.addEventListener('click', (event) => {
    if (event.target.closest('.class-subject-menu-wrap')) return;
    document.querySelectorAll('.class-subject-menu.open').forEach((menu) => menu.classList.remove('open'));
    document.querySelectorAll('[data-class-subject-menu][aria-expanded="true"]').forEach((button) => button.setAttribute('aria-expanded', 'false'));
  });
  document.addEventListener('keydown', (event) => {
    if (event.key !== 'Escape') return;
    document.querySelectorAll('.class-subject-menu.open').forEach((menu) => menu.classList.remove('open'));
    document.querySelectorAll('[data-class-subject-menu][aria-expanded="true"]').forEach((button) => button.setAttribute('aria-expanded', 'false'));
  });
  window.addEventListener('scroll', () => {
    document.querySelectorAll('.class-subject-menu.open').forEach((menu) => menu.classList.remove('open'));
    document.querySelectorAll('[data-class-subject-menu][aria-expanded="true"]').forEach((button) => button.setAttribute('aria-expanded', 'false'));
  }, true);

  function showToast(message, type = 'success') {
    if (window.showToast) window.showToast(message, type);
  }

  document.querySelectorAll('[data-delete-class]').forEach((button) => {
    button.addEventListener('click', async () => {
      const id = button.dataset.id;
      const name = button.dataset.name || 'this class';
      if (!window.confirm(`Delete "${name}"?`)) return;

      const card = button.closest('.class-card');
      const originalOpacity = card ? card.style.opacity : '1';
      if (card) card.style.opacity = '0.5';

      try {
        const response = await fetch(`/standards/${id}`, {
          method: 'DELETE',
          headers: { 'Accept': 'application/json' }
        });
        const data = await response.json().catch(() => ({}));
        if (response.ok && data.success !== false) {
          showToast(data.message || `Class "${name}" deleted successfully.`, 'success');
          if (document.querySelector('.class-detail-page')) {
            window.ellifoNavigate('/classes');
            return;
          }
          if (card) {
            card.style.transition = 'all 0.3s ease';
            card.style.transform = 'scale(0.9)';
            card.style.opacity = '0';
            setTimeout(() => {
              card.remove();
              filterClasses();
            }, 300);
          } else {
            window.location.reload();
          }
        } else {
          if (card) card.style.opacity = originalOpacity;
          const errorMsg = data.message || data.reason || `Cannot delete "${name}". It may hold student or subject records.`;
          showToast(errorMsg, 'error');
        }
      } catch (_) {
        if (card) card.style.opacity = originalOpacity;
        showToast(`Could not delete "${name}". Network error.`, 'error');
      }
    });
  });

  // Download Template & Export Students Excel downloads via AJAX fetch / Blob
  document.querySelectorAll('a[href*="/student-import-export/"]').forEach((link) => {
    link.addEventListener('click', async (event) => {
      event.preventDefault();
      try {
        const response = await fetch(link.href);
        if (!response.ok) throw new Error('Download failed.');
        const blob = await response.blob();
        const disposition = response.headers.get('content-disposition');
        let filename = 'students.xlsx';
        if (disposition && disposition.includes('filename=')) {
          filename = disposition.split('filename=')[1].replace(/"/g, '');
        }
        const blobUrl = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = blobUrl;
        a.download = filename;
        document.body.appendChild(a);
        a.click();
        a.remove();
        URL.revokeObjectURL(blobUrl);
      } catch (_) {
        alert('Could not download file. Please try again.');
      }
    });
  });
})();
