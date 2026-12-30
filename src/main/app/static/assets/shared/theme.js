/* Resolve a theme token when a native color field, editor iframe, export, or
   calendar library needs an actual CSS color rather than a var() expression. */
window.EllifoTheme = Object.freeze({
  color(token) {
    const name = token.startsWith('--') ? token : `--color-${token}`;
    return getComputedStyle(document.documentElement).getPropertyValue(name).trim();
  },
});

const ellifoThemeMeta = document.querySelector('meta[name="theme-color"]');
if (ellifoThemeMeta) ellifoThemeMeta.content = window.EllifoTheme.color('canvas');
