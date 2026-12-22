package com.example.productrateservice.entity;

import com.example.productrateservice.enums.ApprovalStatus;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "rate_version", uniqueConstraints = {@UniqueConstraint(name = "uk_product_rate_version", columnNames = {"product_id", "version_number"})})
@Getter
@Setter
@NoArgsConstructor
public class RateVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull(message = "Deposit product is required")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private DepositProduct depositProduct;

    @NotBlank(message = "Customer segment is required")
    @Column(nullable = false)
    private String customerSegment;

    @NotBlank(message = "Currency is required")
    @Pattern(regexp = "^[A-Z]{3}$", message = "Currency must be a three-letter uppercase code")
    @Column(nullable = false, length = 3)
    private String currency;

    @NotNull(message = "Minimum tenure months is required")
    @Column(nullable = false)
    @Positive(message = "Minimum tenure months must be a positive integer")
    private Integer minTenureMonths;

    @NotNull(message = "Maximum tenure months is required")
    @Column(nullable = false)
    @Positive(message = "Maximum tenure months must be a positive integer")
    private Integer maxTenureMonths;

    @NotNull(message = "Minimum amount is required")
    @Column(nullable = false, precision = 19, scale = 2)
    @Positive(message = "Minimum amount must be a positive number")
    private BigDecimal minAmount;

    @NotNull(message = "Maximum amount is required")
    @Column(nullable = false, precision = 19, scale = 2)
    @Positive(message = "Maximum amount must be a positive number")
    private BigDecimal maxAmount;

    @NotNull(message = "Annual interest rate is required")
    @DecimalMin(value = "0.0", message = "Interest rate cannot be negative")
    @Column(nullable = false, precision = 9, scale = 6)
    private BigDecimal annualInterestRate;

    @Column(nullable = false)
    @NotNull(message = "Effective from date is required")
    private LocalDate effectiveFrom;

    private LocalDate effectiveTo;

    @NotNull(message = "Version number is required")
    @Column(nullable = false)
    @Positive(message = "Version number must be a positive integer")
    private Integer versionNumber;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ApprovalStatus approvalStatus = ApprovalStatus.DRAFT;

    @NotBlank(message = "Created by is required")
    @Column(nullable = false)
    private String createdBy;

    private String approvedBy;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate(){
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate(){
        this.updatedAt = LocalDateTime.now();
    }
}
