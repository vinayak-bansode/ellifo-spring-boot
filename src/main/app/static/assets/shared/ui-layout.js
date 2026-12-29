/* Group real DOM nodes (rather than only changing CSS order), preserving each
   control's event listeners, field names, values, and keyboard navigation. */
(() => {
  const normalize = (toolbar) => {
    const search = [...toolbar.children].find((child) => child.matches('.module-search'));
    if (!search) return;
    let controls = [...toolbar.children].find((child) => child.matches('.toolbar-controls'));
    if (!controls) {
      controls = document.createElement('div');
      controls.className = 'toolbar-controls';
      toolbar.append(controls);
    }
    if (toolbar.firstElementChild !== search) toolbar.prepend(search);
    [...toolbar.children].forEach((child) => {
      if (child !== search && child !== controls) controls.append(child);
    });
  };
  document.querySelectorAll('.app-page .module-toolbar').forEach(normalize);
  // Enquiries and Admissions build their toolbars after their page script loads.
  new MutationObserver((changes) => {
    const toolbars = new Set();
    changes.forEach(({ target, addedNodes }) => {
      if (target instanceof Element && target.matches('.app-page .module-toolbar')) toolbars.add(target);
      addedNodes.forEach((node) => {
        if (!(node instanceof Element)) return;
        if (node.matches('.app-page .module-toolbar')) toolbars.add(node);
        node.querySelectorAll('.app-page .module-toolbar').forEach((toolbar) => toolbars.add(toolbar));
      });
    });
    toolbars.forEach(normalize);
  }).observe(document.body, { childList: true, subtree: true });
})();
