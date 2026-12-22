package com.example.depositaccountservice.dto;

import com.example.depositaccountservice.entity.DepositAccount;
import com.example.depositaccountservice.entity.AccountStatus;
import java.math.BigDecimal;
import java.time.LocalDate;


public record AccountResponse(
        Long id,

        String accountNumber,

        String customerId,

        String productCode,

        String productType,

        String customerSegment,

        String currency,

        BigDecimal amount,

        Integer tenureMonths,

        BigDecimal annualInterestRate,

        Long rateVersionId,

        LocalDate openingDate,

        LocalDate maturityDate,

        AccountStatus status,

        LocalDate closedAt)
{
    public static AccountResponse from(DepositAccount a) {
        return new AccountResponse(a.id,a.accountNumber,a.customerId,a.productCode,a.productType,
            a.customerSegment,a.currency,a.amount,a.tenureMonths,a.annualInterestRate,a.rateVersionId,
            a.openingDate,a.maturityDate,a.status,a.closedAt);
    }
}
