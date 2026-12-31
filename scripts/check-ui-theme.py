#!/usr/bin/env python3
"""Guard theme coverage, token references, and readable first-party CSS."""
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1] / 'src/main/app'
THEME = ROOT / 'static/assets/shared/theme-colors.css'
css_files = [p for p in ROOT.rglob('*.css') if 'vendor' not in p.parts]
all_css = '\n'.join(p.read_text() for p in css_files)
defined = set(re.findall(r'(--(?:color|font|icon)-[\w-]+)\s*:', all_css))
errors = []
for p in css_files:
    source = p.read_text()
    clean = re.sub(r'/\*[\s\S]*?\*/', '', source)
    if p != THEME:
        if re.search(r'#[\da-fA-F]{3,8}\b|rgba?\(|%23[\da-fA-F]{3,8}\b', clean):
            errors.append(f'{p.relative_to(ROOT)}: hardcoded color outside theme')
        for size in re.findall(r'font-size\s*:\s*([\d.]+)px', clean):
            if 0 < float(size) < 12:
                errors.append(f'{p.relative_to(ROOT)}: text below 12px')
    for name in re.findall(r'var\((--(?:color|font|icon)-[\w-]+)', clean):
        if name not in defined:
            errors.append(f'{p.relative_to(ROOT)}: undefined token {name}')

# JavaScript must use tokens too, including canvas/native color values.
for p in ROOT.rglob('*.js'):
    if 'vendor' in p.parts:
        continue
    if re.search(r'#[\da-fA-F]{3,8}\b|rgba?\(', p.read_text()):
        errors.append(f'{p.relative_to(ROOT)}: hardcoded JavaScript color')

pages = 0
for p in ROOT.rglob('*.html'):
    source = p.read_text()
    if '<head' not in source or p.parent.name == 'fragments':
        continue
    pages += 1
    styles = [link for link in re.findall(r'<link\b[^>]*>', source) if 'stylesheet' in link]
    if not styles or 'theme-colors.css' not in styles[0]:
        errors.append(f'{p.relative_to(ROOT)}: theme must be the first stylesheet')
    if 'page-toolbar-alignment.css' in source and 'app-ui.css' not in styles[-1]:
        errors.append(f'{p.relative_to(ROOT)}: app-ui must be the final stylesheet')
    if 'theme.js' not in source:
        errors.append(f'{p.relative_to(ROOT)}: missing theme resolver')
# Contrast checks on central colors used for normal sized text.
values = dict(re.findall(r'--(color-[\w-]+):\s*(#[\da-fA-F]{6});', THEME.read_text()))
def luminance(value):
    channels = [int(value[i:i+2], 16) / 255 for i in (1, 3, 5)]
    channels = [v / 12.92 if v <= .04045 else ((v + .055) / 1.055) ** 2.4 for v in channels]
    return sum(v * w for v, w in zip(channels, (.2126, .7152, .0722)))
for foreground, background in [('primary-600', 'white'), ('navy', 'white'), ('navy', 'secondary'), ('secondary-text', 'secondary-soft'), ('slate-500', 'white'), ('green-700', 'green-50'), ('amber-800', 'amber-50'), ('red-700', 'red-50'), ('blue-700', 'blue-50')]:
    lights = sorted([luminance(values['color-' + foreground]), luminance(values['color-' + background])])
    contrast = (lights[1] + .05) / (lights[0] + .05)
    if contrast < 4.5:
        errors.append(f'{foreground}/{background}: contrast {contrast:.2f} below 4.5:1')

if errors:
    raise SystemExit('\n'.join(errors))
print(f'PASS: {pages} page templates, {len(css_files)} stylesheets, theme token references, color centralization, typography floor, and text contrast.')
