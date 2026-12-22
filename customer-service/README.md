# Customer Service (FD/RD Microservice 3)

Local-demo Spring Boot 4.2.0 / Java 21 / Maven / H2 project.

## Start
1. Open this folder in IntelliJ as a Maven project.
2. Set `JWT_SECRET` to the **same** value used in Product & Rate Service. Do not commit secrets.
3. Set `SPRING_PROFILES_ACTIVE=demo` for local H2 console access (optional).
4. Run `mvn clean verify`, then `CustomerServiceApplication` (port 8083).
5. Get a fresh `admin001` token from Product & Rate Service `POST http://localhost:8081/api/v1/auth/login`.
6. Use `Authorization: Bearer <token>` for Customer Service calls.

## Endpoints
- `POST /api/v1/customers` (PRODUCT_ADMIN)
- `GET /api/v1/customers` (authenticated)
- `GET /api/v1/customers/C001` (authenticated)
- `PUT /api/v1/customers/C001` (PRODUCT_ADMIN)
- `PATCH /api/v1/customers/C001/verify-kyc` (PRODUCT_ADMIN)
- `PATCH /api/v1/customers/C001/reject-kyc` (PRODUCT_ADMIN)
- `PATCH /api/v1/customers/C001/activate` (PRODUCT_ADMIN)
- `PATCH /api/v1/customers/C001/deactivate` (PRODUCT_ADMIN)
- `GET /api/v1/customers/C001/eligibility` (authenticated)

## Example create body
```json
{"customerCode":"C001","fullName":"Demo Customer","email":"demo.customer@example.com","mobileNumber":"9876543210","dateOfBirth":"1995-01-15"}
```

## Scope and important limits
- KYC status is a **simulated workflow**, not actual identity verification. No PAN/Aadhaar document handling.
- Eligibility means `active && kycStatus == VERIFIED` only; no age, tax, residency, or other regulatory eligibility rules are implied.
- Customer Service has a separate H2 file DB; Deposit Account Service does not yet call this service. Its `customerId` is not validated here automatically.
- Existing Microservice 1 demo tokens have audience `product-rate-service`. This project accepts that audience and uses the same signing key for **local demo compatibility only**, not production security isolation.
- Demo read APIs permit any valid token, not customer-level data ownership. Do not deploy with real personal data without fine-grained authorization, audit controls, and security review.
- Do not commit `data/`, secrets, or build outputs.
