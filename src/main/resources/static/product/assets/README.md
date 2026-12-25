# Product page files

Each page keeps its own styles and browser behavior in a named folder:

- `auth/` contains login and registration styles and registration-specific interactions.
- `dashboard/` contains the dashboard charts and refresh behavior.
- `classes/` contains class search, card actions, and the class form dialog.
- `subjects/` contains subject search, filtering, sorting, paging, and the subject form dialog.
- `shared/` contains the navigation shell, shared controls, and common product styles.

The matching Thymeleaf pages are under `templates/product/<page>/`. Page routes and form handlers are in `ProductAcademicUiController`; API and persistence rules stay in the existing service classes.
