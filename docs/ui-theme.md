# Web UI theme

`src/main/app/static/assets/shared/theme-colors.css` is the source of truth for
first-party web colors and shared type/control sizes. Every full page loads it
before its page stylesheet. Third-party editor/vendor styles are left intact.

- Change `--color-brand`, `--color-brand-hover`, and brand surface/border tokens
  for shared actions and focus states. The `--color-primary-*` ramp supplies
  existing page components; edit the ramp here when changing the brand palette.
- Text, borders, surfaces, status meanings, and blue/violet accents have separate
  semantic roles. Keep foreground/background contrast when changing them.
- `--font-body` is 14px, `--font-detail` and `--font-label` are 13px, and
  `--font-caption` is 12px. Control height is 42px.
- Add new components using `var(--color-...)`; do not add raw color values in
  page CSS or JavaScript. Use `EllifoTheme.color('primary-600')` when a native
  color input or persisted record requires the actual color value.
- Rich text editors and exported syllabus previews load the same palette in
  their separate documents. User-selected event colors remain user data.

`app-ui.css` loads after page styles and the older toolbar alignment stylesheet.
It owns the final typography, search/control alignment, and responsive rules.
`ui-layout.js` groups existing module toolbar nodes into a right-hand control
container and handles toolbars built later by page scripts. It preserves their
listeners and values, and keeps search first in keyboard navigation.

Run `python3 scripts/check-ui-theme.py` to check stylesheet coverage, undefined
color/type/icon tokens, scattered color values, minimum text sizes, and contrast
for the shared text/status combinations. This audit does not replace browser
checks at desktop and mobile widths.

The local server serves compiled resources under `target/classes`. Rebuild or
refresh those resources after editing templates or assets; reloading the browser
alone cannot refresh an old compiled copy.

Shared shell typography uses `--font-family-ui` (Arial, the dashboard's original
fallback), with 13px/700 navigation and 12px submenu text. Do not load fonts in
individual product templates: doing so changed Classes to Inter while Dashboard
used Arial, making identical sidebar rules look heavier between routes.
Flutter declares Inter but currently bundles only its icon font; compare rendered
typefaces as well as declared font sizes when checking parity.

Brand color roles: `--color-brand` is the chosen primary action accent (teal by
default), `--color-navy` is stable dark blue for headings, information controls,
exports and view tabs, and `--color-secondary` is yellow with navy text for
highlighted enrollment/payment actions. Use secondary soft surfaces for stream
selections. Never put white text on secondary yellow. Green, amber, red and blue
status tokens retain their success, pending, error and published meanings across
workspace themes. Timetable subject colors are independent of the workspace accent.

Login and registration share these brand roles. Form labels use 14px, inputs
16px, action buttons 15px, and helper copy at least 12px. The current registration
step and final create action use yellow with navy text. Keep input font sizes at
16px on mobile to avoid browser zoom.
