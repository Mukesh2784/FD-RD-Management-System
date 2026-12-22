package com.example.interestmaturityservice.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class InterestCalculatorTest {
    private final InterestCalculator calculator = new InterestCalculator();

    @Test
    public void fdSimpleInterest() {
        var r = calculator.calculate("FD", new BigDecimal("50000"), new BigDecimal("6.5"), 12);
        assertEquals(new BigDecimal("3250.00"), r.interest());
        assertEquals(new BigDecimal("53250.00"), r.maturityAmount());
    }

    @Test
    public void rdMonthlyInstallments() {
        var r = calculator.calculate("RD", new BigDecimal("1000"), new BigDecimal("6"), 12);
        assertEquals(new BigDecimal("390.00"), r.interest());
        assertEquals(new BigDecimal("12390.00"), r.maturityAmount());
    }

    @Test
    public void rejectsNegativeAmount() {
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate("FD", new BigDecimal("-1"), BigDecimal.ONE, 12));
    }
}
