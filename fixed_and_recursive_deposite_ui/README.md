# FD & RD Banking Portal

React frontend for authentication and fixed/recurring deposit operations.

## Local setup

```powershell
npm install
Copy-Item .env.example .env
npm run dev
```

The frontend calls each service directly:

| Service | Environment variable | Default API base URL |
| --- | --- | --- |
| Authentication | `VITE_API_BASE_URL` | `http://localhost:8080/api/v1` |
| Products and rates | `VITE_PRODUCT_RATE_API_URL` | `http://localhost:8081/api/v1` |
| Deposit accounts | `VITE_DEPOSIT_API_URL` | `http://localhost:8082/api/v1` |
| Customers | `VITE_CUSTOMER_API_URL` | `http://localhost:8083/api/v1` |
| Maturity | `VITE_MATURITY_API_URL` | `http://localhost:8084/api/v1` |
| Transactions | `VITE_TRANSACTION_API_URL` | `http://127.0.0.1:8085/api/v1` |

These base URLs include `/api/v1`, not the resource name. Authentication, including CSRF and OTP recovery, now uses port **8080**, not 8081. Existing `.env` files take precedence over `.env.example`; update `VITE_API_BASE_URL` there if needed. The old `VITE_API_GATEWAY_URL` setting is no longer used. Restart Vite after environment changes.

The development server uses `http://localhost:3000`. Open this exact origin rather than `127.0.0.1` or port 5173. Every business service must allow this origin and the `Authorization` and `Content-Type` headers in its CORS configuration. The auth service must additionally allow credentialed requests and `X-XSRF-TOKEN`; set `AUTH_CORS_ALLOWED_ORIGIN` to the frontend origin. Auth cookies use `Secure` and `SameSite=Strict`, so verify browser behavior on localhost or use local HTTPS. Business services use bearer authentication without browser cookie credentials.

Login, registration, and local password-recovery requests obtain and send CSRF tokens. If token acquisition fails, the protected POST request is not sent. Stop any old Vite server running on port 5173 and start this project with `npm run dev`, then use `http://localhost:3000`.

Create a customer account at `/register` or use an account already provisioned in the backend. No demo login is provided.

## API-backed portal workspaces

The portal has a full-width desktop workspace, collapsible mobile navigation, scrollable data tables, and responsive two-column forms (single-column on mobile).

After login, role-aware navigation provides:

- Customer records: customer create/list/get/update, KYC verify/reject, activate/deactivate, eligibility.
- Deposit products: FD/RD product list/get/create/update/activate/deactivate and applicable-rate lookup.
- Deposit accounts: list by customer ID, retrieve by account ID, open and close.
- Rate management: list by approval status or product ID, retrieve by rate ID, create draft, submit, approve and reject.
- Transactions: record a transaction, retrieve by ID, and list an account's history.
- Maturity: calculate and list calculation history by account ID.

Business requests use their service base URL and the in-memory bearer token. Customer, product and account reads are available to all authenticated users. Customer/product/account mutations, all transactions, and all maturity operations require `PRODUCT_ADMIN`. Rate management reads require `RATE_MAKER`, `RATE_CHECKER`, or `AUDITOR`; makers create and submit, and checkers approve/reject. Applicable-rate lookup is available on the product page. Backend authorization and maker/checker ownership checks remain authoritative.

The UI recognizes `PRODUCT_ADMINISTRATOR` as an alias of `PRODUCT_ADMIN`, including the `ROLE_`-prefixed forms returned by authentication. This normalization applies consistently to navigation, route guards, and action buttons. It does not change registration payloads, JWTs, or backend permissions.

Forms validate required fields, customer mobile/date of birth, amount/tenure ranges, rate currency/effective dates, and FD/RD installment requirements. Edit forms keep customer/product codes and product type read-only. Request errors remain visible inside open dialogs. New deposit accounts load active products; transaction entry verifies the account type, active status, amount and installment bounds before recording. FD requests omit `installmentNumber`. Account listing requires a customer code as `customerId`; the current auth profile does not expose a customer-service ID mapping, so the code must be provided.

The maturity response does not include currency, so maturity values are displayed as amounts in the account's currency without assuming INR. Account and transaction responses supply their currency, which is used when formatting those amounts.

Screens in the wireframe for which no API was provided (tax statements, maturity instructions, notifications, audit trail, reports, reconciliation, premature-closure workflow, and aggregate dashboard metrics) are intentionally not populated with mock data or actions.

## Authentication

- `GET /auth/csrf` obtains an in-memory CSRF token.
- Registration first calls `GET /auth/csrf`, then `POST /auth/register` with its token in `X-XSRF-TOKEN` and the browser-managed cookie. Registration does not send a bearer token. Successful registration returns to sign-in; it does not create a login session.
- `POST /auth/login` sends email and password with the CSRF header.
- `POST /auth/refresh` uses the CSRF token and HttpOnly refresh cookie. Concurrent refresh requests in a browser tab share one request.
- `POST /auth/logout` sends the bearer token, CSRF token, and refresh cookie.
- `POST /auth/forgot-password` and `POST /auth/reset-password` use the CSRF token and cookie for local OTP recovery.
- `GET /auth/me` obtains the current user profile.

### Local test-account roles

When running `npm run dev`, the Create Account form includes an Account Roles multi-select: `CUSTOMER`, `ADMIN`, `DEPOSIT_STAFF`, `DEPOSIT_CHECKER`, `PRODUCT_ADMINISTRATOR`, `RATE_ADMIN`, `RATE_MAKER`, `RATE_CHECKER`, and `AUDITOR`. These match the nine backend roles, using the existing request convention without the `ROLE_` prefix. It defaults to `["CUSTOMER"]` and requires at least one selection. Development registration submits the selected values in a `roles` array alongside `fullName`, `email`, and `password`, for example `"roles": ["PRODUCT_ADMINISTRATOR", "RATE_MAKER", "RATE_CHECKER", "AUDITOR"]`. This replaces the earlier single `role` field and the outdated `PRODUCT_ADMIN` registration value.

Adding role choices does not grant extra frontend permissions to `ADMIN`, `DEPOSIT_STAFF`, `DEPOSIT_CHECKER`, or `RATE_ADMIN`. Their permissions must be defined by the backend contract; existing screen permissions remain unchanged.

The supplied registration contract previously assigned `ROLE_CUSTOMER` automatically. The `roles` request field is a proposed frontend contract until supported by the auth backend; the frontend cannot grant roles or change JWT claims. The auth backend must store the requested roles and return the assigned roles in the login profile and JWT authorities used by the business services. A successful account-creation response does not confirm that requested staff roles were assigned. Verify the actual roles after signing in. The backend must restrict elevated-role creation to its disposable local-test environment or an authorized administrator flow. The UI development check is not a security boundary.

Select Product Administrator, Rate Maker, and Rate Checker for one local account that can access all management screens. Product Administrators operate customers/products/accounts/transactions/maturity; Rate Makers create and submit drafts; Rate Checkers approve/reject another user's submitted drafts. A second account is still required to test the complete approval workflow because a maker cannot approve their own rate, even when they also have RATE_CHECKER. Auditors have read-only rate access. No fictional "all roles" role is submitted.

Production builds (`npm run build`) hide the selector and omit both `roles` and the legacy `role` field from registration requests, preserving customer-only public registration. Never allow public users to grant themselves staff roles on the backend.

Access tokens are kept in memory, not browser storage. An expired token is refreshed when a protected API request returns 401. On a direct dashboard reload, the frontend attempts to restore the session using the refresh cookie and `/auth/me`. When logout fails, local authentication is cleared and the user is warned that server-side revocation was not confirmed.

A protected request is retried at most once after refresh. If a business service still returns 401 after a successful refresh, its data remains unavailable and the page displays a service-specific authentication error without signing the user out. A 403, server error, or connection error on the retry also stays on the page. Failed session refresh and repeated 401s from the auth service still clear the local session.

If login succeeds on port 8080 but a business API returns 401, check the failed request's `Authorization` header locally (do not share the token), then inspect that service's authentication logs and JWT configuration. Its trusted signing keys/JWKS URL, issuer, and any required audience must match the auth service; check for stale references to the former auth port 8081. Do not disable JWT validation or CSRF to resolve a token-validation error. A 401 response is distinct from a missing-role 403 or a browser CORS failure.

## Local OTP recovery

Use only disposable local accounts. In the backend's IntelliJ run configuration, enable the `local-otp` profile and set `AUTH_LOCAL_OTP_ENABLED=true`, then restart the backend. Request an OTP on the Forgot Password page; the local response supplies the code and expiration for display. Enter the code and a new password on the next screen. The challenge and OTP stay in component memory and are lost on reload; request another code if needed.

Email delivery and reset links are not available. Outside local OTP mode, the backend disables password reset until a secure delivery mechanism is added.

## Checks

```powershell
npm run lint
npm run build
node --test tests\auth.test.js
```
