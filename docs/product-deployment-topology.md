# Ellifo product deployment topology

The intended deployment keeps the downloaded public landing website, server-rendered product UI, and API in one Spring Boot application:

- `ellifo.com/` serves the public landing website copied from `D:\VB\website-main` into Spring static resources.
- `*.ellifo.com/` resolves a school slug and sends the user to that school’s product login.
- `ellifo.com/api/*` is the public API route. During migration it can still point to Node; the target is to route it to the Spring Boot API after the parity and data cutover work is complete.
- Product pages call the same Spring deployment at `/api/*` through the API prefix mapping. There is no product browser dependency on Node and no cross-origin token storage.

The login/register forms call the existing Spring `/auth/login` and `/auth/register` contracts. The returned access JWT is validated by Spring and placed in a server-side session. Product pages then use the session; the REST API remains bearer-token based for mobile and other clients. CSRF is enabled for the session-backed `/product/**` routes.

`PRODUCT_API_BASE_URL` controls the API URL emitted on the auth forms. Use `/api` for the local and production product host. `PRODUCT_TENANT_DOMAIN_SUFFIX` defaults to `localhost` locally and should be set to `ellifo.com` in production. The tenant slug is read from the leftmost subdomain and resolved against the active organization slug. For example, an organization whose stored slug is `aps` signs in at `aps.localhost:3001` locally and `aps.ellifo.com` in production.

On this Windows environment the system DNS resolver did not resolve nested `*.localhost` names automatically during the check. For one local tenant, add `127.0.0.1 aps.localhost` to the Windows hosts file. For arbitrary tenant slugs, configure a local wildcard DNS resolver for `*.localhost` to loop back; the hosts file itself does not support wildcard entries.

Before production cutover, configure the reverse proxy and TLS for wildcard product hosts, preserve the established `/api/*` public paths, confirm the Spring JWT issuer/audience/key configuration matches tokens minted by the active Spring auth endpoint, and verify all active Flutter/mobile/API contracts against Spring. Move production data and validate migrations before routing writes to Spring. The local H2 test profile is disposable and does not exercise production data.

New registrations require a unique school code of 2–6 lowercase letters, digits, or internal hyphens (for example, `apsc`). Registration suggests initials from the institution name; users can edit the suggestion. Existing longer tenant slugs remain readable so their login links continue to work.
