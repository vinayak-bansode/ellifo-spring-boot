(() => {
  const classDialog = document.querySelector('[data-class-dialog]');
  const classSearch = document.querySelector('[data-class-search]');
  const classCards = [...document.querySelectorAll('.class-card')];
  const streamFilters = [...document.querySelectorAll('[data-stream-filter]')];
  let selectedStream = '';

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
    classDialog.querySelector('[data-dialog-title]').textContent = classDetails ? 'Edit class' : 'New class';
    classDialog.showModal();
  }

  // Filter the already scoped class list without making a second API request.
  function filterClasses() {
    const query = classSearch?.value.trim().toLowerCase() || '';
    let visibleCount = 0;
    let classesWithoutSubjects = 0;
    classCards.forEach((card) => {
      const matchesQuery = (card.dataset.search || '').toLowerCase().includes(query);
      const matchesStream = !selectedStream || (card.dataset.stream || '').toLowerCase() === selectedStream.toLowerCase();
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
    document.querySelector('[data-class-no-results]').hidden = visibleCount !== 0 || classCards.length === 0;
  }
  classSearch?.addEventListener('input', filterClasses);
  streamFilters.forEach((button) => button.addEventListener('click', () => {
    selectedStream = button.dataset.streamFilter || '';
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

  document.querySelectorAll('[data-confirm-delete]').forEach((button) => {
    button.addEventListener('click', (event) => {
      if (!window.confirm(button.dataset.confirmDelete)) event.preventDefault();
    });
  });
})();
