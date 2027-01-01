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
  const localPage = href => {
    const url = new URL(href, window.location.href);
    if (url.origin !== window.location.origin || !['http:', 'https:'].includes(url.protocol)) return null;
    const base = context.contextPath || '/';
    if (!url.pathname.startsWith(base)) return null;
    const path = '/' + url.pathname.slice(base.length);
    if (/^\/(api|product|assets|uploads|public|auth|ui)(\/|$)/.test(path)
        || path.startsWith('/reports/download/')
        || path.startsWith('/templates/download/')
        || ['/login', '/register', '/logout'].includes(path)) return null;
    return { url, target: path + url.search };
  };
  const navigationDenial = page => {
    const target = page.target.split('?', 1)[0];
    const hasId = page.url.searchParams.has('id');
    for (const rule of context.navigation || []) {
      if (!new RegExp(rule.pattern).test(target)) continue;
      return hasId ? rule.editDenial || rule.denial : rule.denial;
    }
    return null;
  };
  window.ellifoNavigate = href => {
    const page = localPage(href);
    if (!page) { window.location.assign(href); return true; }
    const denial = navigationDenial(page);
    if (denial) {
      window.showToast?.(denial, 'error');
      return false;
    }
    window.location.assign(page.url.href);
    return true;
  };
  const preventDeniedAction = event => {
    const link = event.target.closest?.('a[data-navigation-denied="true"]');
    if (link) {
      event.preventDefault();
      event.stopImmediatePropagation();
      window.showToast?.('You do not have access to this page.', 'error');
      return;
    }
    const control = event.target.closest?.('[data-permission]');
    if (control && !allowed(control)) {
      event.preventDefault();
      event.stopImmediatePropagation();
      window.showToast?.('You do not have permission to perform this action.', 'error');
    }
  };
  document.addEventListener('click', preventDeniedAction, true);
  document.addEventListener('auxclick', preventDeniedAction, true);
  document.addEventListener('submit', preventDeniedAction, true);
  // Delegate so tabs, breadcrumbs, cards and dynamically added links share one check.
  document.addEventListener('click', event => {
    if (event.defaultPrevented || event.button !== 0 || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
    const link = event.target.closest?.('a[href]');
    if (!link || link.hasAttribute('download') || (link.target && link.target !== '_self')) return;
    const href = link.getAttribute('href');
    if (!href || href.startsWith('#') || !localPage(href)) return;
    const url = new URL(href, window.location.href);
    if (url.pathname === window.location.pathname && url.search === window.location.search && url.hash) return;
    event.preventDefault();
    window.ellifoNavigate(url.href);
  });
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
