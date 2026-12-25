# Transaction & Payment Service (Microservice 5)

Java 21, Spring Boot 4.2.0, H2, JWT. **Local demo ledger only.**

## What it does
- Records simulated FD funding and RD installments in its own H2 database.
- Calls Deposit Account Service (port 8082) to validate account ID, status, product type, and amount.
- Records transaction history, validates installment number, and prevents duplicate reference codes.
- **No actual money moves.** `RECORDED` is not bank/payment-gateway confirmation. No payout, refunds, settlement, ledger reconciliation, or actual customer balance updates.

## Start
1. Open project in IntelliJ with Java 21 and Maven.
2. Set `JWT_SECRET` to the same value as Microservice 1; optionally `SPRING_PROFILES_ACTIVE=demo`.
3. Start Deposit Account Service on 8082. Create a **new ACTIVE** account; account ID 1 was closed in prior tests.
4. Run `mvn clean verify`, start `TransactionPaymentServiceApplication` on port 8085.
5. Obtain `admin001` Bearer JWT from Product & Rate Service login on 8081.

## Endpoints
- POST `http://localhost:8085/api/v1/transactions`
- GET `http://localhost:8085/api/v1/transactions/{id}`
- GET `http://localhost:8085/api/v1/transactions/account/{accountId}`

FD funding POST (replace accountId with a new ACTIVE FD account ID):
```json
{"accountId":2,"referenceCode":"FD-FUND-0001","type":"FD_FUNDING","amount":50000,"installmentNumber":null}
```
RD installment POST (account must be RD, amount is monthly installment):
```json
{"accountId":3,"referenceCode":"RD-INST-0001","type":"RD_INSTALLMENT","amount":1000,"installmentNumber":1}
```

## Important limitations
- No RD payment schedule or actual money movement; only simulated records.
- FD funding allowed once per account; RD installments once per installment number, but simultaneous requests need stronger database-level concurrency guarantees beyond the reference-code uniqueness constraint.
- `referenceCode` is an idempotency key for sequential retries; do not reuse for a different payment.
- The demo accepts the `product-rate-service` JWT audience and shared signing key for compatibility. **Not production security isolation.** Only `ROLE_DEPOSIT_STAFF`, `ROLE_DEPOSIT_CHECKER`, or `ROLE_ADMIN` roles are allowed to call these APIs.
- No integration with Interest & Maturity Service or real settlement; do not claim a transaction changes maturity or account balances.
- Do not commit `data/` or secrets to GitHub.
