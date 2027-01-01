# Ellifo Spring Boot

Ellifo's Java 17 / Spring Boot product includes the Thymeleaf frontend, REST API,
MySQL persistence, email templates and Playwright PDF generation.

## Local development

The common `application.properties` selects the `local` profile by default. Local
connection settings are in `src/main/resources/application-local.properties`.
These files use literal property values. Set the correct local database/mail
settings there before running:

```bash
mvn spring-boot:run
```

The local app listens on port 3001. Hibernate validates the existing database;
it does not create or automatically change your production schema.

## Ubuntu production

The complete project is cloned at `/home/ubuntu/ellifo/spring`.
PM2's `deploy/start.sh` builds the JAR and runs it with
`--spring.profiles.active=prod`. Actual production credentials are literal values
in `/home/ubuntu/ellifo/spring/config/application-prod.properties`, ignored by Git.

```bash
cd /home/ubuntu/ellifo/spring
git pull --ff-only
pm2 restart ellifo-spring
```

HTML/CSS/JS and PDF/email template changes are read directly from source after an
edit or pull; those changes do not need a restart. Java/configuration changes need
the PM2 restart, which performs the build automatically.

See [the Ubuntu deployment guide](docs/ubuntu-pm2-deployment.md) for source paths,
first setup, profiles, PDF resources, backups and rollback.

## PDF browser setup

On Ubuntu, run this once and again after upgrading Playwright:

```bash
bash deploy/setup-browser.sh
```

This installs matching Chromium and Linux dependencies. PM2 startup skips browser
downloads and reuses that installation. PDF rendering accepts trusted templates and
local assets; remote resources remain blocked.

## Verification

The test suite uses H2 in MySQL mode and mocked mail delivery. Live-resource tests
check that edits are picked up by the same running services, including actual
Chromium PDF rendering when explicitly enabled:

```bash
mvn -Dtest=LiveResourceServiceTest,LiveMailTemplateTest,LivePdfResourcesTest \
  -Dpdf.render.test=true test
```

Real SMTP delivery, OAuth integrations and production MySQL workflows require their
configured services and separate end-to-end verification.

Production entry-point and Google callback regression checks:

```bash
mvn -Dtest=ProductionEntryPointsTest,WebsiteUiControllerTest,GoogleLoginTest test
node --test scripts/test-google-signin.cjs
```
