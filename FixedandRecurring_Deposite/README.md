# FD/RD authentication service

Spring Boot 4.2.1 / Java 17 authentication service. The API gateway must route
`/api/v1/auth/**` to this service without changing the path. Public registration
creates customer accounts only by default; the Flyway migrations seed roles, not users.

**Deployment status:** The MySQL migrations, MySQL-specific rate-limit SQL,
gateway, and real browser cookie flow have not been verified in
this environment. Complete integration testing and a security review before
deployment. Tests using H2 do not establish MySQL compatibility.

## Configuration

The default JDBC URL targets MySQL 8 on localhost and requests creation of
`auth_db` if it does not exist. This requires the database user to have
database-creation privileges; otherwise create it separately. The default
username is `root`, intended only for local development. Supply configuration
as environment variables or through a secret manager:

| Variable | Purpose |
|---|---|
| `AUTH_DB_URL` | Optional JDBC URL override |
| `AUTH_DB_USERNAME` | Optional database username override; defaults to `root` |
| `AUTH_DB_PASSWORD` | Required database password |
| `AUTH_SHOW_SQL` | SQL logging, defaults to `true`; set to `false` outside local development |
| `AUTH_JWT_PRIVATE_KEY` | `file:` URL of a PKCS#8 RSA private PEM, stored outside the project |
| `AUTH_JWT_PUBLIC_KEY` | `file:` URL of the matching X.509 RSA public PEM |
| `AUTH_JWT_KEY_ID` | Nonempty identifier for this key |
| `AUTH_JWT_PREVIOUS_PUBLIC_KEY`, `AUTH_JWT_PREVIOUS_KEY_ID` | Optional previous public key and its distinct key ID, used together during rotation |
| `AUTH_CORS_ALLOWED_ORIGIN` | Exact frontend origin; defaults to `http://localhost:3000` |

Use RSA keys of at least 2048 bits and secure the private key with restrictive
filesystem permissions. For example, on Windows the key URI can be
`file:C:\secure\auth-public.pem`. Hibernate validates mappings; Flyway owns
schema changes. Spring Cloud Eureka is inherited from the project; configure
your discovery server or set `EUREKA_CLIENT_ENABLED=false`.

### Local-only test OTP

For disposable local accounts and data only, IntelliJ's application run
configuration can use **Active profiles** `local-otp` and environment variable
`AUTH_LOCAL_OTP_ENABLED=true`. Restart the service. Email delivery and its
configuration have been removed; no email credentials are required.
Database connectivity and the existing RSA key configuration are still required.
Without local OTP mode, password-reset endpoints return HTTP 503 after CSRF
validation. A secure delivery mechanism must be implemented before deployment.
For local role-dropdown testing only, also set
`AUTH_LOCAL_REGISTRATION_ROLES_ENABLED=true` while using the `local-otp` profile.
This option is rejected unless local OTP mode is explicitly enabled and the
service binds to `127.0.0.1`. Registration accepts a `roles` array with one to nine
of these values:
`ROLE_PRODUCT_ADMINISTRATOR`, `ROLE_RATE_MAKER`, `ROLE_RATE_CHECKER`,
`ROLE_AUDITOR`, `ROLE_CUSTOMER`, `ROLE_ADMIN`, `ROLE_DEPOSIT_STAFF`,
`ROLE_DEPOSIT_CHECKER`, and `ROLE_RATE_ADMIN` in this mode. For example:
`{"fullName":"Test User","email":"test@example.test","password":"<test-password>","roles":["ROLE_RATE_MAKER","ROLE_AUDITOR"]}`.
The UI's unprefixed values are also accepted, including `PRODUCT_ADMIN` as an
alias for `ROLE_PRODUCT_ADMINISTRATOR`. Duplicate selections are stored only once.
The IntelliJ `FixedRecurringDeposit` run configuration enables this local-only
option; stop and restart that configuration after changing it.
The login response returns the roles saved on that account; roles must not be sent
as part of the login request. Calls selecting roles must
connect directly from loopback without forwarding headers. Keep this option
disabled outside disposable local testing. With the option disabled, omitted or
customer-only roles create a customer account; requests selecting other roles
return HTTP 403 with `ROLE_SELECTION_DISABLED` rather than silently creating a
customer. Existing accounts are not reassigned by restarting; use a fresh
disposable account to verify registration.

The service binds to `127.0.0.1`; call it directly at
`http://localhost:8081` rather than through the API gateway or a proxy. Requests
with a non-loopback peer or common forwarding headers are rejected. Do not expose
the local port through a proxy, tunnel, container port mapping, or other
forwarder: a forwarder that omits those headers can bypass the peer check.
Never enable this mode on production infrastructure or against real account
data: anyone with local access can retrieve an OTP for any enabled account.
The application rejects startup if the flag and profile are not both set, another
profile is also active, or the bind address is not `127.0.0.1`.

1. `GET /api/v1/auth/csrf`, retain its cookie, and send `data.token` as
   `X-XSRF-TOKEN` on both POSTs below. For React, configure Axios
   `withCredentials: true` and use the same `localhost` hostname as the
   frontend. The browser must permit Secure cookies on localhost.
2. `POST /api/v1/auth/forgot-password` with
   `{"email":"customer@example.test"}` returns `data.challengeId`,
   `data.otp` (a six-character string), and `data.expiresAt`. An unknown or
   disabled test account returns 404. Display the OTP only for local testing;
   never log it or store it in browser storage.
3. `POST /api/v1/auth/reset-password` with
   `{"challengeId":"<challengeId>","otp":"<otp>","newPassword":"<new-password>"}`.
   The challenge and OTP expire after 15 minutes, are single-use, and are
   subject to request and verification rate limits. A successful reset
   invalidates refresh sessions.

The public verification key is available at `GET /api/v1/auth/jwks`. Configure
other services to accept RS256, issuer `fd-rd-auth-service`, audience
`fd-rd-platform`, expiration, and appropriate roles. Never distribute the
private key. For rotation, first publish the next public key and its ID using
the optional previous-key settings while retaining the current signing pair.
After verifier caches have refreshed, switch to the new signing pair and ID and
configure the former public key and ID as the previous key. Both public keys
are accepted throughout; keep the old key available for at least the access
token lifetime plus verifier JWKS cache time.

## React and gateway contract

Use the gateway base URL `http://localhost:8080/api/v1`; production traffic
must use HTTPS end-to-end or terminate TLS at a trusted gateway. Keep the access
token in memory, not local storage. Configure Axios with
`withCredentials: true`. Browser access requires the configured exact CORS
origin and credential-preserving gateway CORS settings.

1. `GET /auth/csrf` returns `data.headerName` and `data.token` and sets an
   HttpOnly, Secure, SameSite=Strict CSRF cookie. Keep the token in memory and
   send it in `X-XSRF-TOKEN` for all POST requests. Fetch a new token
   after a page reload or if the cookie is lost.
   `POST /auth/register` accepts
   `{"fullName":"Customer Name","email":"customer@example.test","password":"<test-password>"}`.
   It returns HTTP 201 and `data` containing `id`, `fullName`, `email`, and
   `roles`; no token or cookie is issued. Follow with login. Email is normalized
   to lowercase and a duplicate returns HTTP 409 with `EMAIL_ALREADY_EXISTS`.
   Outside explicitly enabled local role testing, only `ROLE_CUSTOMER` may be
   assigned; requests selecting other roles return `ROLE_SELECTION_DISABLED`.
   Passwords have the same requirements as password reset.
2. `POST /auth/login` with `{"email":"customer@example.test","password":"<test-password>"}`
   returns a bearer token, 900-second lifetime, and user profile. The refresh
   token is set as an HttpOnly, Secure, SameSite=Strict cookie scoped to
   `/api/v1/auth`.
3. `POST /auth/refresh` requires the refresh cookie and CSRF header, not a
   bearer token. It rotates the refresh token and returns the same token and
   profile shape as login. A replay revokes the whole token family, including
   a rotated token. Serialize refresh requests in the frontend: concurrent
   refreshes or retrying after a lost response can revoke the session.
4. `POST /auth/logout` requires the refresh cookie, CSRF header and
   `Authorization: Bearer <access-token>`. It revokes that refresh-token family
   and clears the cookie. Invalid or expired sessions return 401.
5. `POST /auth/forgot-password` and `POST /auth/reset-password` are available
   only in local OTP mode; see the direct localhost flow above.
6. The OTP and challenge expire after 15 minutes, are single-use, and are
   stored as a combined hash.
   A successful reset revokes the user's refresh sessions. Passwords must be at
   least eight characters with uppercase, lowercase, a digit, and a special
   character, and at most 72 UTF-8 bytes. The current password cannot be reused.
7. `GET /auth/me` requires a bearer token and returns only `id`, `fullName`,
   `email`, and `roles`. Roles have the `ROLE_` prefix.

Cookies require HTTPS in deployment. `SameSite=Strict` requires a same-site
frontend and gateway; a cross-site frontend needs a separately reviewed cookie
and CSRF design. Browsers may treat `localhost` as a secure context, but test
your specific development browser; use local HTTPS if needed. The gateway must
forward cookies, `Set-Cookie`, authorization and CSRF headers and must not cache
authentication responses.

Success responses use `{"success":true,"message":"...","data":{...}}`;
`data` is omitted for operations with no payload. Errors use
`{"success":false,"message":"...","errorCode":"...","timestamp":"..."}`.
Validation failures are 400, invalid credentials or sessions 401, missing CSRF
or denied access 403, and rate-limit failures 429. Refresh and reset do not
revoke already-issued stateless access JWTs: they remain valid until expiry,
at most 15 minutes. Downstream services must enforce their own authorization.

Five failed logins lock a known account for 15 minutes. Database-backed fixed
windows limit registration (10 per peer per hour), login (30 per peer per 15 minutes), refresh (120 per peer per 15
minutes), local forgot password (20 per peer and 3 per email per 15 minutes),
and local reset (20 per peer and 5 per challenge per 15 minutes). The service uses the actual TCP peer address, not
untrusted forwarded headers. Behind a gateway these limits aggregate users under
the gateway address: configure gateway-side per-client limits and trusted
proxy handling as well. Limit records are cleaned after their windows expire.

Registration immediately enables the account and does not verify email ownership.
Duplicate-email responses reveal whether an email is registered. Before production,
add an email-verification and anti-enumeration flow suitable for your banking policy.

An OpenAPI document is served at `/v3/api-docs` and Swagger UI at
`/swagger-ui/index.html`; both require a bearer token with `ROLE_ADMIN`.
`postman\Auth-Service.postman_collection.json` includes positive and negative
examples. Fill in only disposable test credentials; do not export populated secrets.

## Tests

Run `.\mvnw.cmd test` with `JAVA_HOME` pointing to Java 17. The application
context and HTTP integration tests use H2 in MySQL compatibility mode and
disable Flyway; they are not a replacement for tests on MySQL 8, including
concurrent refresh, rate limiting, and Flyway migrations.
