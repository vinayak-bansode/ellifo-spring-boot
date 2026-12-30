/* Group real DOM nodes (rather than only changing CSS order), preserving each
   control's event listeners, field names, values, and keyboard navigation. */
(() => {
  const searchSelector = 'input[type="search"],input[placeholder^="Search"],input[placeholder^="search"]';
  const searchParents = '.enrollment-search,.product-search,.module-search,.flutter-search-container,.calendar-search,.holidays-search,.document-search,.attendance-search,.exam-results-search,.homework-detail-search,.enrollment-config-search,.syllabus-mapping-search,.skill-eval-search,.ellifo-dropdown-search-wrap';
  const prepareSearch = (input) => {
    if (input.closest('.ui-search-field')) return;
    let wrapper = input.parentElement;
    if (!wrapper.matches(searchParents)) {
      wrapper = document.createElement('span');
      input.before(wrapper);
      wrapper.append(input);
    }
    wrapper.classList.add('ui-search-field');
  };
  const toolbarSelector = '.module-toolbar,.subject-toolbar-row,.roster-tools,.toolbar-search-filter-row,.leave-toolbar-row,.calendar-toolbar,.study-material-toolbar,.holidays-toolbar,.online-test-toolbar';
  const movePageSizes = () => {
    if (!window.document) return;
    document.querySelectorAll('.module-page-size,.student-page-size-label,.enrollment-page-size').forEach((field) => {
      if (field.closest('.module-pagination,.student-pagination')) return;
      let container = field.parentElement;
      while (container && container !== document.body) {
        const footer = container.querySelector('.module-pagination,.student-pagination');
        if (footer) { footer.prepend(field); break; }
        container = container.parentElement;
      }
    });
  };
  const normalize = (toolbar) => {
    const search = [...toolbar.children].find((child) => child.matches('.module-search,.ui-search-field'));
    if (!search) return;
    toolbar.classList.add('ui-standard-toolbar');
    let controls = [...toolbar.children].find((child) => child.matches('.toolbar-controls,.enrollment-toolbar-controls'));
    if (!controls) {
      controls = document.createElement('div');
      controls.className = 'toolbar-controls';
      toolbar.append(controls);
    }
    controls.classList.add('toolbar-controls');
    if (toolbar.firstElementChild !== search) toolbar.prepend(search);
    [...toolbar.children].forEach((child) => {
      if (child !== search && child !== controls) controls.append(child);
    });
  };
  document.querySelectorAll(searchSelector).forEach(prepareSearch);
  document.querySelectorAll(toolbarSelector).forEach(normalize);
  movePageSizes();
  // Enquiries and Admissions build their toolbars after their page script loads.
  new MutationObserver((changes) => {
    const toolbars = new Set();
    changes.forEach(({ target, addedNodes }) => {
      if (target instanceof Element && target.matches(toolbarSelector)) toolbars.add(target);
      addedNodes.forEach((node) => {
        if (!(node instanceof Element)) return;
        if (node.matches(searchSelector)) prepareSearch(node);
        node.querySelectorAll(searchSelector).forEach(prepareSearch);
        if (node.matches(toolbarSelector)) toolbars.add(node);
        node.querySelectorAll(toolbarSelector).forEach((toolbar) => toolbars.add(toolbar));
      });
    });
    toolbars.forEach(normalize);
    movePageSizes();
  }).observe(document.body, { childList: true, subtree: true });
})();
