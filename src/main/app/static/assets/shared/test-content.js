/* Shared, sanitized HTML/MathML and LaTeX rendering for test authors and students. */
(() => {
  window.MathJax = {
    startup: { typeset: false },
    tex: { inlineMath: [['\\(', '\\)'], ['$', '$']], displayMath: [['\\[', '\\]'], ['$$', '$$']],
      processEscapes: true, packages: ['base', 'ams', 'newcommand', 'noundefined'] },
    svg: { fontCache: 'local' }, options: { enableMenu: false },
  };
  let queue = Promise.resolve();
  function render(host, value) {
    const source = String(value || '');
    const content = window.DOMPurify ? DOMPurify.sanitize(source, {
      USE_PROFILES: { html: true, mathMl: true },
      FORBID_TAGS: ['style', 'form', 'input', 'button', 'iframe', 'object', 'embed'],
      FORBID_ATTR: ['style', 'srcset'],
    }) : null;
    queue = queue.catch(() => {}).then(async () => {
      if (!host.isConnected) return;
      const math = window.MathJax;
      if (math?.startup?.promise) await math.startup.promise;
      math?.typesetClear?.([host]);
      if (content === null) host.textContent = source;
      else host.innerHTML = content;
      host.classList.add('test-rich-content');
      host.removeAttribute('data-math-error');
      if (math?.typesetPromise) await math.typesetPromise([host]);
    }).catch(() => { host.setAttribute('data-math-error', 'true'); });
    return queue;
  }
  window.EllifoTestContent = { render };
})();
