/* UI affordances use the same server-evaluated grants as the navigation. */
(() => {
  const context = window.ellifoAccess || { grants: {}, entity: null };
  const can = permission => Boolean(context.grants[permission]);
  const allowed = node => (node.dataset.permission || '').split('|').some(can);
  function guard(node, permission) {
    node.dataset.permission = permission;
    apply(node);
    return node;
  }
  function apply(node) {
    if (!node.matches?.('[data-permission]')) return;
    const denied = !allowed(node);
    if (node.classList.contains('permission-denied') !== denied)
      node.classList.toggle('permission-denied', denied);
    if (denied) {
      node.setAttribute('aria-hidden', 'true');
      if ('disabled' in node) node.disabled = true;
    }
  }
  function scan(root) {
    apply(root);
    root.querySelectorAll?.('[data-permission]').forEach(apply);
  }
  // A class rule cannot be undone by page scripts that set hidden=false or disabled=false.
  const style = document.createElement('style');
  style.textContent = '.permission-denied{display:none!important}';
  document.head.append(style);
  window.EllifoPermissions = { can, guard, restricted: Boolean(context.restricted), student: Boolean(context.student) };
  const preventDeniedAction = event => {
    const control = event.target.closest?.('[data-permission]');
    if (control && !allowed(control)) {
      event.preventDefault();
      event.stopImmediatePropagation();
    }
  };
  document.addEventListener('click', preventDeniedAction, true);
  document.addEventListener('submit', preventDeniedAction, true);
  scan(document);
  document.addEventListener('DOMContentLoaded', () => {
    scan(document);
    document.querySelectorAll('.side-nav .nav-group').forEach(group => {
      if (!group.querySelector('.nav-children a')) group.remove();
    });
  });
  new MutationObserver(records => {
    for (const record of records) {
      if (record.type === 'attributes') apply(record.target);
      else record.addedNodes.forEach(scan);
    }
  }).observe(document.documentElement, { childList: true, subtree: true,
    attributes: true, attributeFilter: ['data-permission', 'class'] });
})();
