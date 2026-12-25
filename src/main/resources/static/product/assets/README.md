# Product page files

Page-specific files are kept together with their Thymeleaf page under
`templates/product/<page>/`:

- `auth/` contains `login.html`, `register.html`, and their shared auth CSS and JS.
- `dashboard/` contains `dashboard.html`, `dashboard.css`, and `dashboard.js`.
- `classes/` contains `classes.html`, `classes.css`, and `classes.js`.
- `subjects/` contains `subjects.html`, `subjects.css`, and `subjects.js`.

Spring serves only `.css` and `.js` files from these view folders through
`/product/page-assets/**`. The page templates themselves remain server-rendered
and are not exposed as static resources.

Site-wide styles, scripts, fonts, and images stay under `static/product/assets/`.
The `shared/` folder contains the navigation shell, shared controls, and common
product styles. Page routes and form handlers are in
`ProductAcademicUiController`; API and persistence rules stay in the existing
service classes.
