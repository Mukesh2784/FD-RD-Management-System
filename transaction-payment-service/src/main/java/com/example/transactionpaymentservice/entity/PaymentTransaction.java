package com.example.transactionpaymentservice.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.*;

@Entity
@Table(name = "payment_transaction", uniqueConstraints = @UniqueConstraint(name = "uk_payment_reference", columnNames = "reference_code"))
public class PaymentTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "reference_code", nullable = false, unique = true)
    public String referenceCode;

    @Column(nullable = false)
    public Long accountId;

    @Column(nullable = false)
    public String accountNumber;

    @Column(nullable = false)
    public String customerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public TransactionType type;

    @Column(nullable = false, precision = 19, scale = 2)
    public BigDecimal amount;

    @Column(nullable = false)
    public String currency;

    public Integer installmentNumber;

    @Column(nullable = false)
    public String status = "RECORDED";

    @Column(nullable = false)
    public LocalDateTime createdAt;

    @PrePersist
    void created() {
        createdAt = LocalDateTime.now();
    }
}
