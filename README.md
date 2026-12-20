# Ellifo Spring Boot backend starter

Minimal Java 17 / Spring Boot 3.5.16 project: Spring MVC, Spring Data JPA (Hibernate),
MySQL, Spring Security JWT, Lombok, Thymeleaf email, and Playwright HTML-to-PDF.

## Architecture

```text
src/main/java/com/ellifo/backend/
├── EllifoApplication.java
├── controller/    # HTTP endpoints only
├── service/       # Authentication, JWT issuance, user/organization lookups
├── repository/    # Spring Data JPA
├── entity/        # Organization, User, common ID/timestamps, subscription enum
├── dto/           # Java records for API contracts
├── config/        # Spring Security and optional initial user
└── component/     # EmailComponent, PdfComponent

src/main/resources/
├── application.yml
└── templates/
    ├── mail/welcome.html
    └── pdf/organization.html
```

Only standard Spring/JPA/Hibernate/Jackson annotations and Lombok getters,
setters, and constructor generation are used. No custom annotations, CRUD
framework, extra controllers for mail/PDF, or UI.

## Prerequisites

- Java 17+ and Maven 3.9+
- MySQL 8
- Chromium installed through Playwright for PDF generation
- A Gmail account with an app password (when enabled by the account's policies)
  if you want to send mail through Gmail SMTP

## Run locally

Create a MySQL database and a restricted database user using your MySQL administrator:

```sql
CREATE DATABASE ellifo CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'ellifo'@'localhost' IDENTIFIED BY '<your-strong-db-password>';
GRANT ALL PRIVILEGES ON ellifo.* TO 'ellifo'@'localhost';
```

Set environment variables in your terminal or IDE (Spring Boot does not
automatically load a .env file). Example for Bash:

```bash
export DB_URL='jdbc:mysql://localhost:3306/ellifo'
export DB_USERNAME='ellifo'
export DB_PASSWORD='<your-strong-db-password>'
export JWT_SECRET="$(openssl rand -base64 32)"
export DB_DDL_AUTO='update' # ONLY for a new/local empty database
export BOOTSTRAP_EMAIL='admin@example.com'
export BOOTSTRAP_PASSWORD='<your-unique-12+-character-password>'

mvn clean test
mvn spring-boot:run
```

The bootstrap inserts an initial account only if its email does not already
exist. Both variables are optional; it never resets an existing password.
Remove the bootstrap credentials after initialization. Persist the generated
JWT secret in a secure secret manager across deployments; regenerating it
invalidates all previously issued tokens. Do not commit secrets.

For an existing database use the **default `DB_DDL_AUTO=validate`**. Do not run
automatic schema updates against production. Inspect schema differences and use
reviewed migrations separately. In an existing Sequelize deployment, keep
its current database and adapt/validate mapping against it before use.

To build the executable JAR:

```bash
mvn clean package
java -jar target/ellifo-spring-boot-0.0.1-SNAPSHOT.jar
```

## API contracts

Base URL: `http://localhost:8080`

| Method | Path | Authentication | Purpose |
|---|---|---|---|
| GET | /api/health | None | Liveness |
| POST | /api/auth/login | None | Validate credentials and issue JWT |
| GET | /api/me | Bearer JWT | Read your own user/organization profile |

### Public health check

```bash
curl http://localhost:8080/api/health
```

```json
{"status":"UP"}
```

### Login

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"admin@example.com","password":"<your-bootstrap-password>"}'
```

Success (200):

```json
{
  "accessToken": "<signed-JWT>",
  "tokenType": "Bearer",
  "expiresIn": 900
}
```

Invalid login: 401. Invalid request body: 400.
Copy the returned access token to use the protected endpoint.

### Protected user profile

```bash
curl http://localhost:8080/api/me \
  -H 'Authorization: Bearer <accessToken>'
```

Success (200), example for the bootstrap account:

```json
{
  "id": 1,
  "firstName": "Initial",
  "lastName": "Admin",
  "email": "admin@example.com",
  "userType": "SCHOOL",
  "role": "ADMIN",
  "organizationId": null,
  "organizationName": null,
  "verified": true,
  "mustChangePassword": false
}
```

Missing, invalid, expired, or tampered token: 401. A user that is inactive
or has an inactive/deleted organization is also denied.

### Security implementation

- BCrypt password hashing. Existing Node bcrypt hashes should be tested
  against the target database; plaintext passwords are not supported.
- Stateless Spring Security OAuth2 Resource Server with HS256 JWT.
  Verifies the signature, issuer, audience, expiry and numeric user ID.
  Default access token lifetime is 15 minutes; no refresh token is added.
- Login identifies a single user by case-insensitive email. The supplied
  Sequelize model does not declare email uniqueness, so ambiguous emails
  are rejected instead of assigning the wrong account.
- JWT subject is the user ID; profile is queried from the database.
  Password and other credentials are never included in the profile DTO.
- Role, verification, permissions and must-change-password fields are
  preserved for future workflows. This starter has no registration, password
  reset, verification, role-based rules, or refresh/revocation endpoints.
  Add those requirements before exposing other protected operations.
- Use HTTPS, login rate limiting and secret management in production.
  Add narrowly scoped CORS only when a separate frontend origin is known.

## Email (Thymeleaf + Gmail SMTP)

The component accepts the recipient Gmail address (or any other recipient),
subject, a trusted classpath template name, and dynamic variables. The SMTP
sender account is configured once using environment variables; it does not
change per recipient.

```bash
export MAIL_USERNAME='your-account@gmail.com'
export MAIL_PASSWORD='<gmail-app-password>'
```

Inject `EmailComponent` into the service that needs to send the mail, then call:

```java
emailComponent.send(
    "teacher@gmail.com",
    "Welcome to Ellifo",
    "mail/welcome",
    Map.of("name", "Rahul", "organizationName", "Example School")
);
```

The template is in `src/main/resources/templates/mail/welcome.html`.
For Gmail, use the account's supported SMTP authentication, not the regular
account password. An actual SMTP send needs valid credentials and outbound
network access. No emails are sent by startup or tests.

## PDF (Thymeleaf + Playwright)

Install Playwright's matching Chromium binary before starting the service.
The Maven Exec plugin command downloads any missing plugin/browser assets:

```bash
mvn exec:java -Dexec.mainClass=com.microsoft.playwright.CLI -Dexec.args="install chromium"
```

On Linux servers, install required browser OS libraries as well:

```bash
mvn exec:java -Dexec.mainClass=com.microsoft.playwright.CLI -Dexec.args="install --with-deps chromium"
```

The reusable component receives a **trusted HTML template string** plus a map
of dynamic data. It processes Thymeleaf expressions first, then renders the
result using Chromium and returns a PDF as `byte[]`.

```java
String template = """
    <html>
      <body><h1 th:text="${name}">School name</h1></body>
    </html>
    """;
byte[] pdf = pdfComponent.generate(template, Map.of("name", "Example School"));
```

Alternatively, load the included PDF template as a classpath resource:

```java
String template = new ClassPathResource("templates/pdf/organization.html")
        .getContentAsString(StandardCharsets.UTF_8);
byte[] pdf = pdfComponent.generate(template, Map.of(
        "name", "Example School",
        "email", "office@example.com",
        "city", "Pune",
        "organizationType", "SCHOOL"
));
Files.write(Path.of("organization.pdf"), pdf);
```

The examples assume the component is injected and the Java classes referenced
are imported. It can also be used with a file store or HTTP response.
Browser pages use JavaScript disabled, offline mode and network routes blocked;
use inline CSS and embedded data URLs for assets. Templates must be owned by
the application: **never pass request-supplied HTML/Thymeleaf expressions**
to either renderer. Each PDF invocation opens and closes its own browser;
introduce a controlled worker pool only if throughput requires it.

## Entity compatibility notes

- Both IDs use integer identity/auto-increment. Column names, sizes, Java
  defaults and nullability match the supplied models, including native JSON
  mappings, organization subscription status enum and 36-character UUID
  string public token.
- Java defaults are set on new entity instances, not migration/DDL defaults
  for records inserted outside JPA.
- `organizations`: unique UDISE, GST, PAN, slug, public token constraints;
  Hibernate soft deletes mark `deleted_at` and exclude such rows from normal
  reads. Do not use bulk delete JPQL or native DELETE for organizations;
  these can bypass soft deletes. Uniqueness persists after soft deletion.
- `users`: assumed Sequelize table name, with snake_case columns.
  There is no unique email constraint because the supplied model did not
  contain one.
- Both tables assume Sequelize's default `created_at` and `updated_at`.
- `organization_id` and `current_academic_year_id` remain nullable integer
  references; no extra entity was invented. Preserve the existing foreign keys
  on the target database; new dev schema created via Hibernate has no FK for
  these scalar references. Validate against real MySQL DDL before migration.
- Dates are `Instant` with JDBC timezone set to UTC. Organization trial and
  subscription fields are nullable as in the supplied Sequelize definitions.
- JSON values are mapped as Java maps/lists; missing features remain missing.
  Platform feature defaults or entitlement enforcement are not part of this
  starter.

## Tests

```bash
mvn clean test
# Optional browser-backed test after installing Chromium:
RUN_PDF_TEST=true mvn test
```

Normal tests use in-memory H2 in MySQL mode to exercise real HTTP requests,
JWT validation, persistence (including soft delete and JSON), and template
rendering with a mocked mail sender. The optional PDF test checks actual PDF
bytes. A live MySQL integration test and live Gmail SMTP send are not part
of the standard test suite.

## Reference documentation

- [Spring Security resource-server JWT](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html)
- [Spring Boot email](https://docs.spring.io/spring-boot/reference/io/email.html)
- [Thymeleaf 3.1](https://www.thymeleaf.org/doc/tutorials/3.1/usingthymeleaf.html)
- [Playwright for Java](https://playwright.dev/java/docs/intro)
- [Playwright PDF API](https://playwright.dev/java/docs/api/class-page#page-pdf)
