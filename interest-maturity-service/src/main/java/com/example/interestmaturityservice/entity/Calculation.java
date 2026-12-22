package com.example.interestmaturityservice.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.*;

@Entity
@Table(name = "maturity_calculation")
public class Calculation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false)
    public Long accountId;

    @Column(nullable = false)
    public String accountNumber;

    @Column(nullable = false)
    public String productType;

    @Column(nullable = false, precision = 19, scale = 2)
    public BigDecimal principal;

    @Column(nullable = false, precision = 9, scale = 6)
    public BigDecimal annualInterestRate;

    @Column(nullable = false)
    public Integer tenureMonths;

    @Column(nullable = false, precision = 19, scale = 2)
    public BigDecimal interest;

    @Column(nullable = false, precision = 19, scale = 2)
    public BigDecimal maturityAmount;

    @Column(nullable = false)
    public LocalDate maturityDate;

    @Column(nullable = false)
    public Long rateVersionId;

    @Column(nullable = false)
    public LocalDateTime calculatedAt;

    @PrePersist
    void created() {
        calculatedAt = LocalDateTime.now();
    }
}
