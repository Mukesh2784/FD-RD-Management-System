# Interest & Maturity Service (Microservice 4)

Java 21 / Spring Boot 4.2.0 / H2 / JWT, **local demonstration only**.

## Important calculation assumptions
- **FD:** simple interest = principal × (annualRate/100) × tenureMonths/12.
- **RD:** `amount` from Deposit Account Service is interpreted as **monthly installment**. Installments are assumed paid at the start of each month, with simple interest: installment × (annualRate/100) × [N(N+1)/2]/12. Principal = installment × N.
- These are illustrative formulas, **not actual bank contractual compounding rules**. No daily accrual, penalties, taxes, actual installment payment verification, payout, or automatic maturity settlement.
- Results are snapshots/history, not a payment or account-status mutation.
- Rate and maturity date are read from Deposit Account Service. The approved rate was snapshotted when the account was created.

## Setup
1. Open extracted `interest-maturity-service` in IntelliJ with Java 21 and Maven.
2. Set `JWT_SECRET` to the same value as Product & Rate Service; optionally `SPRING_PROFILES_ACTIVE=demo` for local H2 console.
3. Start Deposit Account Service on 8082 (and Product & Rate Service on 8081 when opening new accounts).
4. Run `mvn clean verify`; start `InterestMaturityServiceApplication` on 8084.
5. Obtain a fresh `admin001` token via Product & Rate Service login, use as Bearer token for both APIs.
6. **Create a new ACTIVE deposit account** in Microservice 2. Previously closed account ID 1 cannot be calculated.

## Endpoints
- `POST http://localhost:8084/api/v1/maturity/calculate/{accountId}` with Bearer token and no body: 201 with calculation record.
- `GET http://localhost:8084/api/v1/maturity/history/{accountId}` with Bearer token: 200 list.

## Security and integration limits
- Existing Microservice 1 demo tokens have audience `product-rate-service`. This service accepts that audience and uses the same signing key for **local demo compatibility only**, not production security isolation.
- No customer-ownership checks; only PRODUCT_ADMIN can calculate/view history. No service identity, no idempotency, no account maturity state update.
- Use no real customer financial information. Keep `data/` and secrets out of GitHub.
