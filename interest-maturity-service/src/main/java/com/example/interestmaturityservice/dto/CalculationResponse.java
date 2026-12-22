package com.example.interestmaturityservice.dto;

import com.example.interestmaturityservice.entity.Calculation;

import java.math.BigDecimal;
import java.time.*;

public record CalculationResponse(
        Long id,

        Long accountId,

        String accountNumber,

        String productType,

        BigDecimal principal,

        BigDecimal annualInterestRate,

        Integer tenureMonths,

        BigDecimal interest,

        BigDecimal maturityAmount,

        LocalDate maturityDate,

        Long rateVersionId,

        LocalDateTime calculatedAt)
{

    public static CalculationResponse from(Calculation c) {
        return new CalculationResponse(c.id, c.accountId, c.accountNumber,
                c.productType, c.principal, c.annualInterestRate, c.tenureMonths,
                c.interest, c.maturityAmount, c.maturityDate, c.rateVersionId, c.calculatedAt);
    }
}
