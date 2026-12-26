(() => {
  const classDialog = document.querySelector('[data-class-dialog]');
  const classSearch = document.querySelector('[data-class-search]');
  const classCards = [...document.querySelectorAll('.class-card')];
  const streamFilters = [...document.querySelectorAll('[data-stream-filter]')];
  let selectedStream = '';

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
        const response = await fetch('/subjects', {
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
    submitBtn.textContent = 'Assigning...';
    try {
      const formData = new FormData(form);
      const response = await fetch(form.action, { method: 'POST', body: formData });
      if (response.ok) {
        classTeacherDialog?.close();
        window.location.reload();
      } else {
        alert('Class teacher assignment failed. Please try again.');
      }
    } catch (_) {
      alert('Network error. Please try again.');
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
  copyDialog?.querySelector('form')?.addEventListener('submit', (event) => {
    if (copySource?.value && copySource.value === copyTarget?.value) {
      event.preventDefault();
      copySource.setCustomValidity('Choose a different source class.');
      copySource.reportValidity();
    } else {
      copySource?.setCustomValidity('');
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
  document.querySelectorAll('[data-class-tab]').forEach((button) => {
    button.addEventListener('click', () => {
      const card = button.closest('.class-card');
      const tab = button.dataset.classTab;
      card?.querySelectorAll('[data-class-tab]').forEach((item) => item.classList.toggle('active', item === button));
      card?.querySelectorAll('[data-class-panel]').forEach((panel) => panel.classList.toggle('active', panel.dataset.classPanel === tab));
    });
  });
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
