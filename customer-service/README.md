# Customer Service (FD/RD Microservice 3)

Local-demo Spring Boot 4.2.0 / Java 21 / Maven / H2 project.

## Start
1. Open this folder in IntelliJ as a Maven project.
2. Set `spring.security.oauth2.resourceserver.jwt.public-key-location` to the RSA public key corresponding to the issuer's RS256 signing key. Keep the private key out of this service and do not commit it.
3. Set `SPRING_PROFILES_ACTIVE=demo` for local H2 console access (optional).
4. Run `mvn clean verify`, then `CustomerServiceApplication` (port 8083).
5. Obtain an RS256 token from your configured issuer with the expected issuer, audience, and role claims.
6. Use `Authorization: Bearer <token>` for Customer Service calls.

## Endpoints
For local development, CORS permits HTTP and HTTPS origins on `localhost` and `127.0.0.1` at any port. Cross-origin cookies are not enabled.

- `POST /api/v1/customers` (`ROLE_ADMIN` or `ROLE_PRODUCT_ADMINISTRATOR`)
- `GET /api/v1/customers` (authenticated)
- `GET /api/v1/customers/C001` (authenticated)
- `PUT /api/v1/customers/C001` (`ROLE_ADMIN` or `ROLE_PRODUCT_ADMINISTRATOR`)
- `PATCH /api/v1/customers/C001/verify-kyc` (`ROLE_ADMIN` or `ROLE_PRODUCT_ADMINISTRATOR`)
- `PATCH /api/v1/customers/C001/reject-kyc` (`ROLE_ADMIN` or `ROLE_PRODUCT_ADMINISTRATOR`)
- `PATCH /api/v1/customers/C001/activate` (`ROLE_ADMIN` or `ROLE_PRODUCT_ADMINISTRATOR`)
- `PATCH /api/v1/customers/C001/deactivate` (`ROLE_ADMIN` or `ROLE_PRODUCT_ADMINISTRATOR`)
- `GET /api/v1/customers/C001/eligibility` (authenticated)

## Example create body
```json
{"customerCode":"C001","fullName":"Demo Customer","email":"demo.customer@example.com","mobileNumber":"9876543210","dateOfBirth":"1995-01-15"}
```

## Scope and important limits
- KYC status is a **simulated workflow**, not actual identity verification. No PAN/Aadhaar document handling.
- Eligibility means `active && kycStatus == VERIFIED` only; no age, tax, residency, or other regulatory eligibility rules are implied.
- Customer Service has a separate H2 file DB; Deposit Account Service does not yet call this service. Its `customerId` is not validated here automatically.
- JWTs must be signed with RS256 and match the configured issuer and audience; HS256 tokens are not accepted.
- Demo read APIs permit any valid token, not customer-level data ownership. Do not deploy with real personal data without fine-grained authorization, audit controls, and security review.
- Do not commit `data/`, secrets, or build outputs.
