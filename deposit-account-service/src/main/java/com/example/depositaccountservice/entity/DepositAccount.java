package com.example.depositaccountservice.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;


@Entity
@Table(name="deposit_account")
public class DepositAccount {

    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    public Long id;

    @Column(nullable=false,unique=true)
    public String accountNumber;

    @Column(nullable=false)
    public String customerId;

    @Column(nullable=false)
    public String productCode;

    @Column(nullable=false)
    public String productType;

    @Column(nullable=false)
    public String customerSegment;

    @Column(nullable=false)
    public String currency;

    @Column(nullable=false,precision=19,scale=2)
    public BigDecimal amount;

    @Column(nullable=false)
    public Integer tenureMonths;

    @Column(nullable=false,precision=9,scale=6)
    public BigDecimal annualInterestRate;

    @Column(nullable=false)
    public Long rateVersionId;

    @Column(nullable=false)
    public LocalDate openingDate;

    @Column(nullable=false)
    public LocalDate maturityDate;

    @Enumerated(EnumType.STRING) @Column(nullable=false)
    public AccountStatus status=AccountStatus.ACTIVE;

    @Column(nullable=false)
    public LocalDateTime createdAt;

    public LocalDate closedAt;

    @PrePersist
    public void onCreate(){
        createdAt=LocalDateTime.now();
    }
}
