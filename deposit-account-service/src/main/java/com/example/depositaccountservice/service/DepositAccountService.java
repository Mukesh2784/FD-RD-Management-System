package com.example.depositaccountservice.service;

import com.example.depositaccountservice.client.CustomerClient;
import com.example.depositaccountservice.client.ProductRateClient;
import com.example.depositaccountservice.dto.AccountResponse;
import com.example.depositaccountservice.dto.OpenAccountRequest;
import com.example.depositaccountservice.entity.AccountStatus;
import com.example.depositaccountservice.entity.DepositAccount;
import com.example.depositaccountservice.exception.NotFoundException;
import com.example.depositaccountservice.repository.DepositAccountRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class DepositAccountService {

    private final DepositAccountRepository repository;

    private final ProductRateClient productRateClient;

    private final CustomerClient customerClient;

    public DepositAccountService(
            DepositAccountRepository repository,
            ProductRateClient productRateClient,
            CustomerClient customerClient) {
        this.repository = repository;
        this.productRateClient = productRateClient;
        this.customerClient = customerClient;
    }

    @Transactional
    public AccountResponse open(OpenAccountRequest request, String bearer) {

        // Step 1: Check customer eligibility

        var customer = customerClient.checkEligibility(
                request.customerId(),
                bearer
        );
        if (!request.customerId().equals(customer.customerCode())) {
            throw new IllegalArgumentException(
                    "Customer eligibility response does not match requested customer");
        }
        if (!Boolean.TRUE.equals(customer.active())) {
            throw new IllegalArgumentException(
                    "Customer is inactive");
        }
        if (!"VERIFIED".equals(customer.kycStatus())) {
            throw new IllegalArgumentException(
                    "Customer KYC is not verified");
        }
        if (!Boolean.TRUE.equals(customer.eligible())) {
            throw new IllegalArgumentException(
                    "Customer is not eligible for deposit account");
        }

        // Step 2: Validate deposit product
        var product = productRateClient.product(
                request.productCode(),
                bearer
        );
        if (!Boolean.TRUE.equals(product.active())) {
            throw new IllegalArgumentException(
                    "Product is inactive");
        }
        if (!"FD".equals(product.productType())
                && !"RD".equals(product.productType())) {
            throw new IllegalArgumentException(
                    "Unsupported deposit product type");
        }
        // Step 3: Validate deposit amount

        if (request.amount().compareTo(
                product.minDepositAmount()) < 0
                || request.amount().compareTo(
                product.maxDepositAmount()) > 0) {
            throw new IllegalArgumentException(
                    "Amount outside product limits");
        }
        // Step 4: Validate tenure

        if (request.tenureMonths()
                < product.minTenureMonths()
                || request.tenureMonths()
                > product.maxTenureMonths()) {
            throw new IllegalArgumentException(
                    "Tenure outside product limits");
        }

        // Step 5: Validate opening date

        if (request.openingDate().isAfter(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "Opening date cannot be in the future");
        }

        // Step 6: Retrieve approved interest rate

        var rate = productRateClient.applicable(
                request.productCode(),
                request.customerSegment(),
                request.currency(),
                request.amount(),
                request.tenureMonths(),
                request.openingDate(),
                bearer
        );

        if (!"APPROVED".equals(rate.approvalStatus())
                || rate.annualInterestRate() == null
                || rate.id() == null) {
            throw new IllegalArgumentException(
                    "An approved rate is required");
        }

        // Step 7: Create deposit account

        DepositAccount account = new DepositAccount();

        account.accountNumber =
                "DEP-" + UUID.randomUUID()
                        .toString()
                        .replace("-", "")
                        .substring(0, 16)
                        .toUpperCase();

        account.customerId = request.customerId();
        account.productCode = request.productCode();
        account.productType = product.productType();
        account.customerSegment = request.customerSegment();
        account.currency = request.currency();
        account.amount = request.amount();
        account.tenureMonths = request.tenureMonths();
        account.annualInterestRate = rate.annualInterestRate();
        account.rateVersionId = rate.id();
        account.openingDate = request.openingDate();
        account.maturityDate = request.openingDate()
                .plusMonths(request.tenureMonths());
        account.status = AccountStatus.ACTIVE;

        // Step 8: Save account

        DepositAccount savedAccount = repository.save(account);
        return AccountResponse.from(savedAccount);
    }

    @Transactional(readOnly = true)
    public AccountResponse get(Long id) {

        DepositAccount account = repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Deposit account not found: " + id));
        return AccountResponse.from(account);
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> listByCustomer(String customerId) {

        return repository.findByCustomerId(customerId)
                .stream()
                .map(AccountResponse::from)
                .toList();
    }

    @Transactional
    public AccountResponse close(Long id) {

        DepositAccount account = repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Deposit account not found: " + id));
        if (account.status != AccountStatus.ACTIVE) {
            throw new IllegalArgumentException("Only ACTIVE accounts can be closed");
        }
        account.status = AccountStatus.CLOSED;
        account.closedAt = LocalDate.now();
        DepositAccount savedAccount = repository.save(account);
        return AccountResponse.from(savedAccount);
    }

}