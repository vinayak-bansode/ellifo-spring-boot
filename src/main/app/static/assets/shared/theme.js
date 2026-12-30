/* Resolve a theme token when a native color field, editor iframe, export, or
   calendar library needs an actual CSS color rather than a var() expression. */
const ellifoPalettes = {teal:null, blue:['#eff6ff','#dbeafe','#bfdbfe','#93c5fd','#60a5fa','#3b82f6','#2563eb','#1d4ed8','#1e40af','#1e3a8a'], violet:['#f5f3ff','#ede9fe','#ddd6fe','#c4b5fd','#a78bfa','#8b5cf6','#7c3aed','#6d28d9','#5b21b6','#4c1d95']};
function applyEllifoTheme(name) {
  if (!Object.hasOwn(ellifoPalettes,name)) name='teal';
  const palette=ellifoPalettes[name];
  [50,100,200,300,400,500,600,700,800,900].forEach((shade,index)=>{const key='--color-primary-'+shade; if(palette) document.documentElement.style.setProperty(key,palette[index]);else document.documentElement.style.removeProperty(key);});
  document.documentElement.dataset.theme=name;
  try { localStorage.setItem('ellifo-theme',name); } catch (_) {}
  const meta=document.querySelector('meta[name="theme-color"]');if(meta)meta.content=getComputedStyle(document.documentElement).getPropertyValue('--color-primary-600').trim();
  window.dispatchEvent(new CustomEvent('ellifo:themechange',{detail:{theme:name}}));
}
try { applyEllifoTheme(localStorage.getItem('ellifo-theme') || 'teal'); } catch (_) {applyEllifoTheme('teal');}
window.EllifoTheme = Object.freeze({
  set: applyEllifoTheme,
  themes: Object.freeze(Object.keys(ellifoPalettes)),
  color(token) {
    const name = token.startsWith('--') ? token : `--color-${token}`;
    return getComputedStyle(document.documentElement).getPropertyValue(name).trim();
  },
});

const ellifoThemeMeta = document.querySelector('meta[name="theme-color"]');
if (ellifoThemeMeta) ellifoThemeMeta.content = window.EllifoTheme.color('canvas');

document.querySelectorAll('[data-theme-select]').forEach(select=>{select.value=document.documentElement.dataset.theme||'teal';select.addEventListener('change',()=>window.EllifoTheme.set(select.value));});
