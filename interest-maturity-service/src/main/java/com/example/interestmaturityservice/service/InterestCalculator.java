package com.example.interestmaturityservice.service;

import java.math.*;

import org.springframework.stereotype.Component;

@Component
public class InterestCalculator {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private static final BigDecimal TWELVE = new BigDecimal("12");

    public Result calculate(String type, BigDecimal amount, BigDecimal annualRate, int months) {

        if (amount == null || amount.signum() <= 0)
         throw new IllegalArgumentException("Amount must be positive");

        if (annualRate == null || annualRate.signum() < 0)
            throw new IllegalArgumentException("Rate cannot be negative");

        if (months <= 0)
         throw new IllegalArgumentException("Tenure must be positive");

        BigDecimal rate = annualRate.divide(HUNDRED, 12, RoundingMode.HALF_UP);
        BigDecimal interest, principal;

        if ("FD".equals(type)) {
            principal = amount;
            interest = amount.multiply(rate).multiply(BigDecimal.valueOf(months)).divide(TWELVE, 2, RoundingMode.HALF_UP);
        } else if ("RD".equals(type)) {
            principal = amount.multiply(BigDecimal.valueOf(months));
            BigDecimal sumMonths = BigDecimal.valueOf((long) months * (months + 1) / 2);
            interest = amount.multiply(rate).multiply(sumMonths).divide(TWELVE, 2, RoundingMode.HALF_UP);
        } else throw new IllegalArgumentException("Only FD and RD supported");
        return new Result(principal.setScale(2, RoundingMode.HALF_UP),
                interest, principal.add(interest).setScale(2, RoundingMode.HALF_UP));
    }

    public record Result(BigDecimal principal, BigDecimal interest, BigDecimal maturityAmount) {
    }
}
