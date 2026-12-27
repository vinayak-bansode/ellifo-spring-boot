(() => {
  const teacherCards = [...document.querySelectorAll('.flutter-teacher-row, .teacher-row-card')];
  const searchInput = document.querySelector('[data-teacher-search]');
  const roleFilterPills = [...document.querySelectorAll('[data-role-filter]')];
  const detailsPlaceholder = document.querySelector('[data-details-placeholder]');
  const detailsContainer = document.querySelector('[data-details-container]');
  let activeRoleFilter = 'ALL';
  let selectedTeacherId = null;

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

  function escapeHtml(str) {
    return String(str || '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
  }

  function getInitials(fullName) {
    const parts = String(fullName || '').trim().split(/\s+/);
    if (parts.length === 0 || !parts[0]) return 'T';
    if (parts.length === 1) return parts[0].substring(0, 2).toUpperCase();
    return (parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase();
  }

  // --- Search & Filter Directory ---
  function filterDirectory() {
    const query = (searchInput?.value || '').trim().toLowerCase();
    let visibleCount = 0;

    teacherCards.forEach((card) => {
      const name = (card.dataset.name || '').toLowerCase();
      const email = (card.dataset.email || '').toLowerCase();
      const phone = (card.dataset.phone || '').toLowerCase();
      const role = (card.dataset.role || '').toUpperCase();
      const status = (card.dataset.status || '').toUpperCase();

      const matchesQuery = !query || name.includes(query) || email.includes(query) || phone.includes(query) || role.includes(query);
      let matchesRole = true;

      if (activeRoleFilter === 'TEACHER') matchesRole = role === 'TEACHER' && status !== 'EXITED';
      else if (activeRoleFilter === 'ADMIN') matchesRole = role === 'ADMIN' && status !== 'EXITED';
      else if (activeRoleFilter === 'CO_ORDINATOR' || activeRoleFilter === 'DRIVER') matchesRole = role === activeRoleFilter && status !== 'EXITED';
      else if (activeRoleFilter === 'EXITED') matchesRole = status === 'EXITED';

      const visible = matchesQuery && matchesRole;
      card.hidden = !visible;
      if (visible) visibleCount++;
    });

    const noResults = document.querySelector('[data-teacher-no-results]');
    if (noResults) noResults.hidden = visibleCount !== 0 || teacherCards.length === 0;
  }

  searchInput?.addEventListener('input', filterDirectory);
  roleFilterPills.forEach((pill) => {
    pill.addEventListener('click', () => {
      activeRoleFilter = pill.dataset.roleFilter || 'ALL';
      roleFilterPills.forEach((p) => p.classList.toggle('active', p === pill));
      filterDirectory();
    });
  });

  // --- Render Assigned Curriculum & Classes (Matches Flutter Image 4!) ---
  function renderAssignments(teacherId) {
    const ctContainer = document.querySelector('[data-detail-ct-container]');
    const listEl = document.querySelector('[data-detail-assignments]');
    const subjectsHeading = document.querySelector('[data-assigned-subjects-heading]');

    if (ctContainer) ctContainer.innerHTML = '';
    if (!listEl) return;
    listEl.innerHTML = '';

    const allAssignments = window.TEACHER_ASSIGNMENTS || [];
    const assignments = allAssignments.filter((a) => {
      const uId = a.userId !== undefined ? a.userId : (a.user_id !== undefined ? a.user_id : a.user_Id);
      return String(uId) === String(teacherId);
    });

    const classesList = window.CLASSES_LIST || [];
    const subjectsList = window.SUBJECTS_LIST || [];

    function getStandardName(a) {
      const stdId = a.standardId !== undefined ? a.standardId : a.standard_id;
      if (stdId) {
        const found = classesList.find((c) => String(c.id) === String(stdId));
        if (found) {
          const cName = found.className || found.class_name || 'Class';
          return `${cName}${found.section ? ' - ' + found.section : ''}`;
        }
      }
      const stdObj = a.standard || a.Standard || {};
      const cName = stdObj.className || stdObj.class_name;
      if (cName) {
        return `${cName}${stdObj.section ? ' - ' + stdObj.section : ''}`;
      }
      return a.standardName || 'Class';
    }

    function getSubjectName(a) {
      const subId = a.subjectId !== undefined ? a.subjectId : a.subject_id;
      if (subId) {
        const found = subjectsList.find((s) => String(s.id) === String(subId));
        if (found) return found.name;
      }
      const subObj = a.subject || a.Subject || {};
      if (subObj.name) return subObj.name;
      return a.subjectName || 'Subject';
    }

    const ctAssignment = assignments.find((a) => a.classTeacher || a.class_teacher || a.type === 'CLASS_TEACHER');
    const subjectAssignments = assignments.filter((a) => !a.classTeacher && !a.class_teacher && a.type !== 'CLASS_TEACHER');

    // 1. Class Teacher Incharge Card
    if (ctAssignment && ctContainer) {
      const stdName = getStandardName(ctAssignment);
      const ctCard = document.createElement('div');
      ctCard.className = 'ct-incharge-card';
      ctCard.innerHTML = `
        <div class="ct-badge-icon"><i class="iconsax icon-award-copy" aria-hidden="true"></i></div>
        <div class="ct-info">
          <small>CLASS TEACHER (INCHARGE)</small>
          <b>${escapeHtml(stdName)}</b>
        </div>
        <button type="button" class="remove-assignment-btn" title="Remove role" data-remove-id="${ctAssignment.id}"><i class="iconsax icon-close-circle-copy" aria-hidden="true"></i></button>
      `;
      ctContainer.appendChild(ctCard);
    }

    // 2. Subject Assignment Chips
    if (subjectsHeading) {
      subjectsHeading.textContent = `Assigned Subjects (${subjectAssignments.length})`;
    }

    if (subjectAssignments.length === 0) {
      listEl.innerHTML = '<p class="empty-hint">No subjects assigned yet.</p>';
    } else {
      subjectAssignments.forEach((a) => {
        const sName = getSubjectName(a);
        const stdName = getStandardName(a);

        const chip = document.createElement('div');
        chip.className = 'assignment-chip';
        chip.innerHTML = `
          <span class="chip-dot"></span>
          <span class="chip-title">${escapeHtml(sName)}${stdName ? ' · ' + escapeHtml(stdName) : ''}</span>
          <button type="button" class="remove-assignment-btn" title="Remove assignment" data-remove-id="${a.id}"><i class="iconsax icon-close-circle-copy" aria-hidden="true"></i></button>
        `;
        listEl.appendChild(chip);
      });
    }

    // Delete handler
    document.querySelectorAll('[data-detail-assignments] [data-remove-id], [data-detail-ct-container] [data-remove-id]').forEach((btn) => {
      btn.addEventListener('click', async (e) => {
        e.stopPropagation();
        const id = btn.dataset.removeId;
        if (!confirm('Remove this assignment?')) return;
        try {
          const response = await fetch(`/teacher-standard-subjects/${id}`, { method: 'DELETE' });
          if (response.ok) {
            showToast('Assignment removed successfully!', 'success');
            window.location.reload();
          } else {
            showToast('Failed to remove assignment.', 'error');
          }
        } catch (_) {
          showToast('Network error.', 'error');
        }
      });
    });
  }

  // --- Select Teacher & Display Details (Matches Flutter Image 3 & 4!) ---
  function selectTeacher(card) {
    if (!card) return;
    teacherCards.forEach((c) => c.classList.remove('selected'));
    card.classList.add('selected');
    selectedTeacherId = card.dataset.id;

    if (detailsPlaceholder) detailsPlaceholder.hidden = true;
    if (detailsContainer) detailsContainer.hidden = false;

    const name = card.dataset.name || 'User';
    const email = card.dataset.email || 'No email';
    const phone = card.dataset.phone || 'No phone';
    const role = (card.dataset.role || 'TEACHER').toUpperCase();
    const status = (card.dataset.status || 'ACTIVE').toUpperCase();
    const signatureUrl = card.dataset.signature || '';

    const avatarEl = document.querySelector('[data-detail-avatar]');
    if (avatarEl) avatarEl.textContent = getInitials(name);

    const nameEl = document.querySelector('[data-detail-name]');
    if (nameEl) nameEl.textContent = name;

    const emailValEl = document.querySelector('[data-detail-email-val]');
    if (emailValEl) emailValEl.textContent = email;

    const phoneValEl = document.querySelector('[data-detail-phone-val]');
    if (phoneValEl) phoneValEl.textContent = phone;

    const roleBadge = document.querySelector('[data-detail-role]');
    if (roleBadge) roleBadge.textContent = role;

    const exitedBanner = document.querySelector('[data-detail-exited-banner]');
    if (exitedBanner) exitedBanner.hidden = status !== 'EXITED';

    // Teaching responsibilities only apply to classroom teachers.
    const teachingSection = document.querySelector('[data-teaching-section]');
    if (teachingSection) teachingSection.hidden = role !== 'TEACHER';

    // Render assigned subjects & class teacher roles
    renderAssignments(selectedTeacherId);

    // Signature Preview
    const signatureImg = document.querySelector('[data-signature-img]');
    const noSignature = document.querySelector('[data-no-signature]');
    const signatureBtnLabel = document.querySelector('[data-signature-btn-label]');

    if (signatureUrl && signatureImg && noSignature) {
      signatureImg.src = signatureUrl;
      signatureImg.hidden = false;
      noSignature.hidden = true;
      if (signatureBtnLabel) signatureBtnLabel.textContent = 'Update Signature';
    } else if (signatureImg && noSignature) {
      signatureImg.hidden = true;
      noSignature.hidden = false;
      if (signatureBtnLabel) signatureBtnLabel.textContent = 'Upload Signature';
    }
  }

  teacherCards.forEach((card) => {
    card.addEventListener('click', () => selectTeacher(card));
  });

  // Select first teacher by default if available
  if (teacherCards.length > 0) {
    selectTeacher(teacherCards[0]);
  }

  // --- Add / Edit Teacher Dialog ---
  const teacherFormDialog = document.querySelector('[data-teacher-form-dialog]');
  const teacherForm = document.querySelector('[data-teacher-form]');
  const teachingSection = teacherForm?.querySelector('[data-teaching-section]');
  const nonTeacherNotice = teacherForm?.querySelector('[data-non-teacher-notice]');
  const roleBadge = teacherFormDialog?.querySelector('.modal-role-badge');
  const subjectStandardFilter = teacherForm?.querySelector('[data-subject-standard-filter]');
  const subjectOptionsPanel = teacherForm?.querySelector('[data-teacher-subject-options]');
  const subjectOptions = [...(teacherForm?.querySelectorAll('.teacher-subject-option') || [])];
  const subjectLoadChips = teacherForm?.querySelector('[data-teaching-load-chips]');
  const subjectLoadCount = teacherForm?.querySelector('[data-teaching-load-count]');
  let teacherFormLoadToken = 0;
  let teacherAssignmentsLoaded = true;

  function selectedTeacherRole() {
    return teacherForm?.querySelector('input[name="role"]:checked')?.value || 'TEACHER';
  }

  function updateTeacherRoleSections() {
    const role = selectedTeacherRole();
    if (teachingSection) teachingSection.hidden = role !== 'TEACHER';
    if (nonTeacherNotice) nonTeacherNotice.hidden = role === 'TEACHER';
    if (roleBadge) roleBadge.textContent = role.replaceAll('_', '-');
  }

  function updateSubjectLoadSummary() {
    if (!subjectLoadChips) return;
    const selected = subjectOptions.filter((option) => option.querySelector('input')?.checked);
    if (subjectLoadCount) subjectLoadCount.textContent = `(${selected.length} ${selected.length === 1 ? 'Course' : 'Courses'})`;
    subjectLoadChips.replaceChildren();
    if (!selected.length) {
      const empty = document.createElement('p');
      empty.textContent = 'No subjects selected yet.';
      subjectLoadChips.append(empty);
      return;
    }
    selected.forEach((option) => {
      const chip = document.createElement('span');
      chip.className = 'teaching-load-chip';
      const classOption = [...(teacherForm?.elements.classTeacherStandardId.options || [])]
        .find((item) => item.value === option.dataset.standardId);
      const label = document.createElement('span');
      label.textContent = `${option.dataset.subjectName || 'Subject'} · ${classOption?.textContent.trim() || 'Class'}`;
      const remove = document.createElement('button');
      remove.type = 'button';
      remove.setAttribute('aria-label', `Remove ${option.dataset.subjectName || 'subject'}`);
      remove.textContent = '×';
      remove.addEventListener('click', () => {
        option.querySelector('input').checked = false;
        updateSubjectLoadSummary();
      });
      chip.append(label, remove);
      subjectLoadChips.append(chip);
    });
  }

  function filterTeacherSubjectOptions() {
    const standardId = subjectStandardFilter?.value || '';
    if (subjectOptionsPanel) subjectOptionsPanel.hidden = !standardId;
    let visibleCount = 0;
    subjectOptions.forEach((option) => {
      const visible = Boolean(standardId) && option.dataset.standardId === standardId;
      option.hidden = !visible;
      if (visible) visibleCount += 1;
    });
    const empty = subjectOptionsPanel?.querySelector('[data-teacher-subject-empty]');
    if (empty) empty.hidden = !standardId || visibleCount > 0;
  }

  subjectStandardFilter?.addEventListener('change', filterTeacherSubjectOptions);
  subjectOptions.forEach((option) => option.querySelector('input')?.addEventListener('change', updateSubjectLoadSummary));
  teacherForm?.querySelectorAll('input[name="role"]').forEach((input) => input.addEventListener('change', updateTeacherRoleSections));
  teacherForm?.querySelector('[data-clear-teaching-loads]')?.addEventListener('click', () => {
    subjectOptions.forEach((option) => { option.querySelector('input').checked = false; });
    updateSubjectLoadSummary();
  });

  async function responseData(response, fallbackMessage) {
    const payload = await response.json().catch(() => ({}));
    if (!response.ok || payload.success === false) throw new Error(payload.message || fallbackMessage);
    return payload.data;
  }

  async function loadExistingTeacherAssignments(id, token) {
    const assignmentResponse = await fetch('/teacher-standard-subjects/list', { headers: { Accept: 'application/json' } });
    const assignments = await responseData(assignmentResponse, 'Could not load teacher assignments.');
    let profile = {};
    try {
      const profileResponse = await fetch(`/teachers/${encodeURIComponent(id)}`, { headers: { Accept: 'application/json' } });
      profile = await responseData(profileResponse, 'Could not load the teacher profile.');
    } catch (_) { /* A user with assignment access can still edit the loaded assignments. */ }
    if (token !== teacherFormLoadToken) return;
    const teacherAssignments = (Array.isArray(assignments) ? assignments : []).filter((assignment) =>
      Number(assignment.user_id ?? assignment.userId) === Number(id));
    const teacherProfile = profile?.teacher_profile || profile?.teacherProfile || profile || {};
    teacherForm.elements.gender.value = teacherProfile.gender || '';
    const classAssignment = teacherAssignments.find((assignment) =>
      (assignment.type || '').toUpperCase() === 'CLASS_TEACHER' || assignment.class_teacher === true || assignment.classTeacher === true);
    teacherForm.elements.classTeacherStandardId.value = classAssignment?.standard_id ?? classAssignment?.standardId ?? '';
    const assignedSubjectIds = new Set(teacherAssignments
      .filter((assignment) => (assignment.type || '').toUpperCase() === 'SUBJECT_TEACHER')
      .map((assignment) => String(assignment.subject_id ?? assignment.subjectId)));
    subjectOptions.forEach((option) => { option.querySelector('input').checked = assignedSubjectIds.has(option.dataset.subjectId); });
    teacherAssignmentsLoaded = true;
    updateSubjectLoadSummary();
  }

  async function openTeacherForm(data = null) {
    if (!teacherFormDialog || !teacherForm) return;
    const token = ++teacherFormLoadToken;
    teacherAssignmentsLoaded = !data?.id;
    teacherForm.reset();
    teacherForm.elements.id.value = data?.id || '';
    if (data) {
      const parts = (data.name || '').split(' ');
      teacherForm.elements.firstName.value = data.firstName || data.first_name || parts[0] || '';
      teacherForm.elements.lastName.value = data.lastName || data.last_name || parts.slice(1).join(' ') || '';
      teacherForm.elements.email.value = data.email || '';
      teacherForm.elements.phone.value = data.phone || '';
      const role = (data.role || 'TEACHER').toUpperCase();
      const roleInput = teacherForm.querySelector(`input[name="role"][value="${role}"]`);
      if (roleInput) roleInput.checked = true;
    }
    teacherFormDialog.querySelector('[data-dialog-title]').textContent = data ? 'Edit Member' : 'Add Member';
    teacherFormDialog.querySelector('[data-teacher-submit-label]').textContent = data ? 'Update Member' : 'Create Member';
    const assignedLoad = teacherForm.querySelector('[data-teacher-assignment-loading]');
    const submitControl = teacherForm.querySelector('[data-teacher-submit-label]');
    if (assignedLoad) assignedLoad.hidden = !data;
    if (submitControl) submitControl.disabled = Boolean(data);
    subjectOptions.forEach((option) => { option.querySelector('input').checked = false; });
    updateTeacherRoleSections();
    filterTeacherSubjectOptions();
    updateSubjectLoadSummary();
    teacherFormDialog.showModal();
    if (data?.id) {
      try {
        await loadExistingTeacherAssignments(data.id, token);
      } catch (error) {
        if (token === teacherFormLoadToken) showToast(error.message || 'Could not load teacher assignments.', 'error');
      } finally {
        if (token === teacherFormLoadToken && assignedLoad) assignedLoad.hidden = true;
        if (token === teacherFormLoadToken && submitControl) submitControl.disabled = false;
      }
    }
  }

  document.querySelectorAll('[data-open-add-teacher]').forEach((btn) => {
    btn.addEventListener('click', () => openTeacherForm());
  });

  document.querySelectorAll('[data-edit-selected-teacher]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const selectedCard = teacherCards.find((c) => c.dataset.id === selectedTeacherId);
      if (selectedCard) openTeacherForm(selectedCard.dataset);
    });
  });

  document.querySelectorAll('[data-close-teacher-dialog]').forEach((button) => {
    button.addEventListener('click', () => teacherFormDialog?.close());
  });

  teacherForm?.addEventListener('submit', async (event) => {
    event.preventDefault();
    const id = teacherForm.elements.id.value;
    if (id && selectedTeacherRole() === 'TEACHER' && !teacherAssignmentsLoaded) {
      showToast('Teacher assignments have not loaded yet. Close and reopen this form before saving.', 'error');
      return;
    }
    const submitBtn = teacherForm.querySelector('button[type="submit"]');
    const originalText = submitBtn.textContent;
    submitBtn.disabled = true;
    submitBtn.textContent = 'Saving...';

    const body = {
      ...(id ? { id: Number(id) } : {}),
      first_name: teacherForm.elements.firstName.value.trim(),
      last_name: teacherForm.elements.lastName.value.trim(),
      email: teacherForm.elements.email.value.trim(),
      phone: teacherForm.elements.phone.value.trim(),
      role: selectedTeacherRole(),
      is_active: !id || (teacherFormDialog.querySelector(`[data-id="${CSS.escape(id)}"]`)?.dataset.active !== 'false'),
    };

    try {
      const response = await fetch(id ? '/users/update' : '/users/create', {
        method: id ? 'PUT' : 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(body)
      });
      const userData = await responseData(response, 'Could not save member details.');
      const userId = Number(id || userData?.id || userData?.user?.id || 0);
      if (!userId) throw new Error('The saved member response did not include an ID.');

      if (selectedTeacherRole() === 'TEACHER') {
        const gender = teacherForm.elements.gender.value || null;
        await responseData(await fetch(`/teachers/${encodeURIComponent(userId)}`, {
          method: 'PUT',
          headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
          body: JSON.stringify({ gender }),
        }), 'Could not save teacher gender.');
        await saveTeachingAssignments(userId, id ? await getAssignmentsForTeacher(userId) : []);
      }
      showToast(`Member ${id ? 'updated' : 'created'} successfully!`, 'success');
        teacherFormDialog?.close();
        window.location.reload();
    } catch (error) {
      showToast(error.message || 'Network error while saving member.', 'error');
    } finally {
      submitBtn.disabled = false;
      submitBtn.textContent = originalText;
    }
  });

  async function getAssignmentsForTeacher(userId) {
    const response = await fetch('/teacher-standard-subjects/list', { headers: { Accept: 'application/json' } });
    const assignments = await responseData(response, 'Could not load current assignments.');
    return (Array.isArray(assignments) ? assignments : []).filter((assignment) =>
      Number(assignment.user_id ?? assignment.userId) === Number(userId));
  }

  async function removeTeacherAssignment(assignmentId) {
    const response = await fetch(`/teacher-standard-subjects/${encodeURIComponent(assignmentId)}`, {
      method: 'DELETE', headers: { Accept: 'application/json' },
    });
    await responseData(response, 'Could not remove an existing teacher assignment.');
  }

  async function createTeacherAssignment(userId, type, standardId, subjectId = null) {
    const response = await fetch('/teacher-standard-subjects/create', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
      body: JSON.stringify({
        user_id: Number(userId), type, standard_id: Number(standardId), subject_id: subjectId == null ? null : Number(subjectId),
        class_teacher: type === 'CLASS_TEACHER',
      }),
    });
    await responseData(response, `Could not assign ${type === 'CLASS_TEACHER' ? 'class teacher role' : 'subject'}.`);
  }

  async function saveTeachingAssignments(userId, existing) {
    const assignments = Array.isArray(existing) ? existing : [];
    const selectedClassId = teacherForm.elements.classTeacherStandardId.value;
    const existingClassAssignments = assignments.filter((assignment) =>
      (assignment.type || '').toUpperCase() === 'CLASS_TEACHER' || assignment.class_teacher === true || assignment.classTeacher === true);
    const matchingClassAssignment = existingClassAssignments.find((assignment) =>
      String(assignment.standard_id ?? assignment.standardId ?? '') === String(selectedClassId));
    for (const assignment of existingClassAssignments) {
      if (!selectedClassId || assignment !== matchingClassAssignment) await removeTeacherAssignment(assignment.id);
    }
    if (selectedClassId && !matchingClassAssignment) await createTeacherAssignment(userId, 'CLASS_TEACHER', selectedClassId);

    const selectedSubjectIds = new Set(subjectOptions
      .filter((option) => option.querySelector('input')?.checked)
      .map((option) => option.dataset.subjectId));
    const existingSubjectAssignments = assignments.filter((assignment) => (assignment.type || '').toUpperCase() === 'SUBJECT_TEACHER');
    const existingSubjectIds = new Set(existingSubjectAssignments.map((assignment) =>
      String(assignment.subject_id ?? assignment.subjectId ?? '')));
    for (const assignment of existingSubjectAssignments) {
      if (!selectedSubjectIds.has(String(assignment.subject_id ?? assignment.subjectId ?? ''))) await removeTeacherAssignment(assignment.id);
    }
    for (const subjectId of selectedSubjectIds) {
      if (existingSubjectIds.has(subjectId)) continue;
      const subject = subjectOptions.find((option) => option.dataset.subjectId === subjectId);
      if (subject) await createTeacherAssignment(userId, 'SUBJECT_TEACHER', subject.dataset.standardId, subjectId);
    }
  }

  // --- Exit / Rejoin Member Dialog ---
  const exitTeacherDialog = document.querySelector('[data-exit-teacher-dialog]');
  const exitTeacherForm = document.querySelector('[data-exit-teacher-form]');

  document.querySelectorAll('[data-exit-selected-teacher]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const selectedCard = teacherCards.find((c) => c.dataset.id === selectedTeacherId);
      if (!selectedCard || !exitTeacherDialog || !exitTeacherForm) return;

      const isExited = (selectedCard.dataset.status || '').toUpperCase() === 'EXITED';
      exitTeacherForm.elements.userId.value = selectedCard.dataset.id;
      exitTeacherForm.elements.actionType.value = isExited ? 'rejoin' : 'exit';

      const titleEl = exitTeacherDialog.querySelector('[data-exit-dialog-title]');
      const subtitleEl = exitTeacherDialog.querySelector('[data-exit-dialog-subtitle]');
      const submitLabel = exitTeacherDialog.querySelector('[data-exit-submit-label]');
      const targetNote = exitTeacherDialog.querySelector('[data-exit-target-note] strong');

      if (titleEl) titleEl.textContent = isExited ? 'Rejoin Member' : 'Exit Member';
      if (subtitleEl) subtitleEl.textContent = isExited ? 'Reactivate access for this member' : 'Deactivate access for this member';
      if (submitLabel) submitLabel.textContent = isExited ? 'Confirm Rejoin' : 'Confirm Exit';
      if (targetNote) targetNote.textContent = selectedCard.dataset.name || 'Member';

      exitTeacherDialog.showModal();
    });
  });

  document.querySelector('[data-close-exit-teacher]')?.addEventListener('click', () => exitTeacherDialog?.close());

  exitTeacherForm?.addEventListener('submit', async (event) => {
    event.preventDefault();
    const submitBtn = exitTeacherForm.querySelector('button[type="submit"]');
    const originalText = submitBtn.textContent;
    submitBtn.disabled = true;
    submitBtn.textContent = 'Processing...';

    const userId = exitTeacherForm.elements.userId.value;
    const actionType = exitTeacherForm.elements.actionType.value;
    const url = `/teachers/${userId}/${actionType}`;

    try {
      const response = await fetch(url, { method: 'POST' });
      const data = await response.json().catch(() => ({}));
      if (response.ok && data.success !== false) {
        showToast(`Member ${actionType === 'rejoin' ? 'rejoined' : 'exited'} successfully!`, 'success');
        exitTeacherDialog?.close();
        window.location.reload();
      } else {
        showToast(data.message || 'Operation failed.', 'error');
      }
    } catch (_) {
      showToast('Network error.', 'error');
    } finally {
      submitBtn.disabled = false;
      submitBtn.textContent = originalText;
    }
  });

  // --- Assign Subject Dialog ---
  const assignSubjectDialog = document.querySelector('[data-assign-subject-dialog]');
  const assignSubjectForm = document.querySelector('[data-assign-subject-form]');
  const subjectClassSelect = document.querySelector('[data-subject-class-select]');
  const subjectSelect = document.querySelector('[data-subject-select]');

  document.querySelectorAll('[data-open-assign-subject]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const selectedCard = teacherCards.find((c) => c.dataset.id === selectedTeacherId);
      if (!selectedCard || !assignSubjectDialog || !assignSubjectForm) return;

      assignSubjectForm.reset();
      assignSubjectForm.elements.userId.value = selectedTeacherId;
      const targetName = assignSubjectDialog.querySelector('[data-assign-subject-teacher-name]');
      if (targetName) targetName.textContent = selectedCard.dataset.name || 'Teacher';

      assignSubjectDialog.showModal();
    });
  });

  subjectClassSelect?.addEventListener('change', () => {
    const selectedClassId = subjectClassSelect.value;
    if (!subjectSelect) return;
    [...subjectSelect.options].forEach((opt) => {
      if (!opt.value) return;
      const classId = opt.dataset.classId;
      opt.hidden = selectedClassId && classId !== selectedClassId;
    });
    subjectSelect.value = '';
  });

  document.querySelector('[data-close-assign-subject]')?.addEventListener('click', () => assignSubjectDialog?.close());

  assignSubjectForm?.addEventListener('submit', async (event) => {
    event.preventDefault();
    const submitBtn = assignSubjectForm.querySelector('button[type="submit"]');
    const originalText = submitBtn.textContent;
    submitBtn.disabled = true;
    submitBtn.textContent = 'Assigning...';

    const body = {
      userId: parseInt(assignSubjectForm.elements.userId.value),
      standardId: parseInt(assignSubjectForm.elements.standardId.value),
      subjectId: parseInt(assignSubjectForm.elements.subjectId.value),
      type: 'SUBJECT_TEACHER',
      classTeacher: false
    };

    try {
      const response = await fetch('/teacher-standard-subjects/create', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(body)
      });
      const data = await response.json().catch(() => ({}));
      if (response.ok && data.success !== false) {
        showToast('Subject assigned to teacher successfully!', 'success');
        assignSubjectDialog?.close();
        window.location.reload();
      } else {
        showToast(data.message || 'Subject assignment failed.', 'error');
      }
    } catch (_) {
      showToast('Network error during assignment.', 'error');
    } finally {
      submitBtn.disabled = false;
      submitBtn.textContent = originalText;
    }
  });

  // --- Assign Class Teacher Dialog ---
  const assignClassTeacherDialog = document.querySelector('[data-assign-class-teacher-dialog]');
  const assignClassTeacherForm = document.querySelector('[data-assign-class-teacher-form]');

  document.querySelectorAll('[data-open-assign-class-teacher]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const selectedCard = teacherCards.find((c) => c.dataset.id === selectedTeacherId);
      if (!selectedCard || !assignClassTeacherDialog || !assignClassTeacherForm) return;

      assignClassTeacherForm.reset();
      assignClassTeacherForm.elements.userId.value = selectedTeacherId;
      const targetName = assignClassTeacherDialog.querySelector('[data-assign-class-teacher-name]');
      if (targetName) targetName.textContent = selectedCard.dataset.name || 'Teacher';

      assignClassTeacherDialog.showModal();
    });
  });

  document.querySelector('[data-close-assign-class-teacher]')?.addEventListener('click', () => assignClassTeacherDialog?.close());

  assignClassTeacherForm?.addEventListener('submit', async (event) => {
    event.preventDefault();
    const submitBtn = assignClassTeacherForm.querySelector('button[type="submit"]');
    const originalText = submitBtn.textContent;
    submitBtn.disabled = true;
    submitBtn.textContent = 'Assigning...';

    const body = {
      userId: parseInt(assignClassTeacherForm.elements.userId.value),
      standardId: parseInt(assignClassTeacherForm.elements.standardId.value),
      type: 'CLASS_TEACHER',
      classTeacher: true
    };

    try {
      const response = await fetch('/teacher-standard-subjects/create', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(body)
      });
      const data = await response.json().catch(() => ({}));
      if (response.ok && data.success !== false) {
        showToast('Class teacher assigned successfully!', 'success');
        assignClassTeacherDialog?.close();
        window.location.reload();
      } else {
        showToast(data.message || 'Class teacher assignment failed.', 'error');
      }
    } catch (_) {
      showToast('Network error during assignment.', 'error');
    } finally {
      submitBtn.disabled = false;
      submitBtn.textContent = originalText;
    }
  });

  // --- Signature Upload Handler ---
  const signatureFileInput = document.querySelector('[data-signature-file-input]');
  document.querySelector('[data-trigger-signature-upload]')?.addEventListener('click', () => {
    signatureFileInput?.click();
  });

  signatureFileInput?.addEventListener('change', async () => {
    if (!signatureFileInput.files || signatureFileInput.files.length === 0 || !selectedTeacherId) return;
    const file = signatureFileInput.files[0];
    const formData = new FormData();
    formData.append('file', file);
    formData.append('userId', selectedTeacherId);

    try {
      const response = await fetch('/users/upload-signature', {
        method: 'POST',
        body: formData
      });
      const data = await response.json().catch(() => ({}));
      if (response.ok && data.success !== false) {
        showToast('Digital signature uploaded successfully!', 'success');
        window.location.reload();
      } else {
        showToast(data.message || 'Signature upload failed.', 'error');
      }
    } catch (_) {
      showToast('Network error during upload.', 'error');
    }
  });

  // --- Import / Export Teachers Dialog ---
  const teacherImportDialog = document.querySelector('[data-teacher-import-dialog]');
  const teacherImportForm = document.querySelector('[data-teacher-import-form]');

  document.querySelectorAll('[data-open-import-export]').forEach((btn) => {
    btn.addEventListener('click', () => teacherImportDialog?.showModal());
  });
  document.querySelector('[data-close-teacher-import]')?.addEventListener('click', () => teacherImportDialog?.close());

  // Download Template & Export excel via Blob
  async function downloadExcelFile(url, defaultFilename) {
    try {
      const response = await fetch(url);
      if (!response.ok) throw new Error('Download failed');
      const blob = await response.blob();
      const disposition = response.headers.get('content-disposition');
      let filename = defaultFilename;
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
    } catch (err) {
      showToast('Could not download file.', 'error');
    }
  }

  document.querySelector('[data-download-teacher-template]')?.addEventListener('click', () => {
    downloadExcelFile('/teacher-import-export/template', 'teacher_import_template.xlsx');
  });

  document.querySelector('[data-export-teachers]')?.addEventListener('click', () => {
    downloadExcelFile('/teacher-import-export/export', 'teachers_export.xlsx');
  });

  teacherImportForm?.addEventListener('submit', async (event) => {
    event.preventDefault();
    const submitBtn = teacherImportForm.querySelector('button[type="submit"]');
    const originalText = submitBtn.textContent;
    submitBtn.disabled = true;
    submitBtn.textContent = 'Uploading & Importing...';

    const formData = new FormData(teacherImportForm);
    try {
      const response = await fetch('/teacher-import-export/import', {
        method: 'POST',
        body: formData
      });
      const data = await response.json().catch(() => ({}));
      if (response.ok && data.success !== false) {
        showToast('Teachers directory imported successfully!', 'success');
        teacherImportDialog?.close();
        window.location.reload();
      } else {
        showToast(data.message || 'Import failed. Check Excel format.', 'error');
      }
    } catch (_) {
      showToast('Network error during import.', 'error');
    } finally {
      submitBtn.disabled = false;
      submitBtn.textContent = originalText;
    }
  });

  document.querySelector('[data-refresh-teachers]')?.addEventListener('click', () => window.location.reload());
})();
