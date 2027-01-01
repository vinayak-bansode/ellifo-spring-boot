# Ubuntu deployment from Git with PM2

The complete Spring installation is `/home/ubuntu/ellifo/spring`: code, private
`config/`, deployment `backups/`, uploads, data and build output live inside this
one directory. Private configuration and backups are ignored by Git.
Nginx proxies product/tenant/API traffic to Spring on `127.0.0.1:3001`.
The public marketing website remains in `/home/ubuntu/ellifo/website`.

## Properties and profiles

All three application properties files contain literal settings, without environment
placeholder expressions.

- `src/main/resources/application.properties`: common settings; local profile by default.
- `src/main/resources/application-local.properties`: local database/mail settings.
- `src/main/resources/application-prod.properties`: production ports, domains and live source paths.
- `/home/ubuntu/ellifo/spring/config/application-prod.properties`: actual production
  credentials, inside the checkout, ignored by Git and readable only by ubuntu.

`deploy/start.sh` explicitly passes `--spring.profiles.active=prod` and loads that
external config directory. This overrides the local profile selected in the common
file. Production credentials are plain property values; no runtime.env is used.
Property changes need a restart. Production schema handling remains `validate`.

The platform-admin panel uses the existing `sent_messages` history table and
`message_templates` rows with `organization_id = -1`. School message templates
remain scoped to their own organization. No new message-history table or data
migration is required. Historical messages can reference deleted enquiries or
templates; those messages remain visible with their stored recipient and template
name.

The panel's email action sends through the configured SMTP account. WhatsApp
prepares chat links and records their preparation; it cannot verify whether an
administrator pressed Send or whether the recipient received the message.

## Update the server

```bash
cd /home/ubuntu/ellifo/spring
git pull --ff-only
```

Product HTML/CSS/JS and PDF/email templates are read directly from this checkout.
After pulling or editing those source files, refresh the browser or generate a new
PDF. No sync command, Maven build or restart is required for those edits.

For Java or configuration changes:

```bash
pm2 restart ellifo-spring
pm2 logs ellifo-spring --lines 100
curl --fail http://127.0.0.1:3001/api/auth/health
```

Every PM2 start/restart runs `mvn -B -q -DskipTests package`, then executes the built
JAR with Java 17 and the prod profile. Allow time for Maven and Spring startup.
Tests are run separately, not on every restart. PM2 watch is disabled, so frontend
edits do not restart the process. Git pulls are explicit, not performed on crashes.
A single Java process has brief downtime while rebuilding/restarting.

## Files to edit

| Change | Edit inside the Git checkout |
| --- | --- |
| Product Thymeleaf HTML and page CSS/JS | `src/main/app/` |
| Shared product assets | `src/main/app/static/assets/` |
| PDF/report HTML and inline CSS | `src/main/resources/templates/` |
| External PDF CSS, images and fonts | `src/main/resources/static/` |
| Bundled images and spreadsheet templates | `src/main/resources/uploads/` |

`web/product`, `web/templates`, and the top-level resource template views (such as
`web/public`) are runtime symlinks to source. Existing Thymeleaf view names stay
unchanged. They are not copies.
Java PDF loaders read `src/main/resources` directly and fall back to the JAR when
an external resource is absent. Email templates are uncached in production.

For example, create `src/main/resources/static/assets/reports/report.css` and link
it from a report template:

```html
<link rel="stylesheet" href="/assets/reports/report.css">
```

CSS-relative image/font URLs resolve beside the CSS file. Use `/uploads/...` for
bundled resource images. PDF rendering serves local files internally; remote URLs
remain blocked, while existing data URLs continue to work. Save changes between
bulk jobs to avoid mixing designs in one batch. Existing saved PDFs do not change;
generate a new PDF to see an edit.

## First setup or recovery

Install Java 17 JDK, Maven and rsync. Clone the repository into the path above.
Create the private external production properties file and restrict its permissions:

```bash
mkdir -p /home/ubuntu/ellifo/spring/config
chmod 700 /home/ubuntu/ellifo/spring/config
chmod 600 /home/ubuntu/ellifo/spring/config/application-prod.properties
```

Run `bash deploy/setup-browser.sh` once to install matching Chromium and its Linux
dependencies. Run it again after upgrading Playwright. The startup script sets
`PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD=1` to avoid installing unused browsers on every launch.

```bash
pm2 start deploy/ecosystem.config.cjs
pm2 save
```

The existing `pm2-ubuntu` system service restores the saved process list on reboot.
Keep Node.js installed because PM2 needs it. Do not modify the pocketvps process.
Keep uploads/data outside versioned source files and preserve them across updates.

## Cutover and rollback

Before changing Nginx, back up MySQL, existing configuration, the PM2 process list
and legacy application files. Validate against a database copy first. Keep the
legacy Node/Flutter files during the rollback window.

Test Nginx before reloading:

```bash
sudo nginx -t
sudo systemctl reload nginx
```

Verify HTTPS product login, tenant routing, APIs and PDF generation before stopping
`ellifo-backend`. For rollback, restart that process and restore the backed-up Nginx
configuration, accounting for any new Spring database writes. Do not restore an old
database backup over new production writes without a separate recovery plan.

## APS platform administration

Sign in normally at `https://aps.ellifo.com/login`, then open
`https://aps.ellifo.com/super-admin/panel` or Settings → Platform admin.
There is no separate platform-admin OTP step.

The Java allowlist in `PlatformAdminAccess` permits only
`vinayakbansode5@gmail.com` and `area.xperties@gmail.com`. Each request also checks
the authenticated database account, its active APS membership, the APS host,
token expiry, and pending password changes. Existing global admin tokens do not
bypass these checks. The panel and its APIs are unavailable on other hosts.

The panel uses the normal APS session; cookie-based admin changes require the
CSRF token rendered into the page. Stateless API access still requires a validated
bearer token and the same host/account/membership checks. The old admin-OTP login
endpoints are not exposed. No other project's panel routes are added.

Regression checks:

```bash
mvn -Dtest=PlatformAdminAccessTest,PlatformAdminSecurityTest test
```
