# Deposit Account Service (Microservice 2)

Java 21 / Spring Boot 4.2.0 / Maven / H2 / JWT, local demonstration implementation.

## Setup

1. Keep Product & Rate Service running at http://localhost:8081 with the `demo` profile.
2. Set `JWT_SECRET` in IntelliJ to **the same existing secret** as Microservice 1. Do not commit its value.
3. Set `SPRING_PROFILES_ACTIVE=demo` for local H2 console access (optional).
4. Run `mvn clean verify`, then run `DepositAccountServiceApplication` on port 8082.
5. Log in to Microservice 1 as `admin001` using `POST /api/v1/auth/login`; use its Bearer token for Microservice 2.

The demo validates the **product-rate-service** JWT audience because the existing login service issues only that audience. It forwards the token to Microservice 1. This is a deliberately shared demo security boundary, **not production service-to-service security**.

## Endpoints

- `POST http://localhost:8082/api/v1/deposit-accounts` (PRODUCT_ADMIN)
- `GET http://localhost:8082/api/v1/deposit-accounts/1` (authenticated)
- `GET http://localhost:8082/api/v1/deposit-accounts?customerId=C001` (authenticated)
- `PATCH http://localhost:8082/api/v1/deposit-accounts/1/close` (PRODUCT_ADMIN)

Example POST body (FD001 must be active with matching approved rate):

```json
{"customerId":"C001","productCode":"FD001","customerSegment":"GENERAL","currency":"INR","amount":50000,"tenureMonths":12,"openingDate":"2026-12-20"}
```

## Scope / limitations

- `amount` is a deposit/plan amount for demo purposes. RD installments, actual payments, interest accrual, maturity payout, KYC, and financial settlement are **not implemented**.
- `close` only changes account status; it does not disburse money.
- Customer ID is not validated against Customer Service yet.
- The account records an interest rate snapshot and rate version ID at opening.
- This is not a production banking application; add idempotency, audit trails, authorization by customer ownership, and integration tests before deployment.
- H2 file DB is stored under `data/` and should not be committed.
