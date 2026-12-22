package com.example.productrateservice.entity;

import com.example.productrateservice.enums.DepositType;
import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class DepositProduct {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Product code is required")
    @Column(unique = true, nullable = false)
    private String productCode;

    @NotBlank(message = "Product name is required")
    @Column(nullable = false)
    private String productName;

    @Enumerated(EnumType.STRING)
    @NotNull(message = "Product type is required")
    @Column(nullable = false)
    private DepositType productType;

    @NotNull(message = "Minimum deposit amount is required")
    @DecimalMin(value = "0.0", inclusive = false, message = "Minimum deposit amount must be greater than 0.0")
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal minDepositAmount;

    @NotNull(message = "Maximum deposit amount is required")
    @DecimalMin(value = "0.0", inclusive = false, message = "Maximum deposit amount must be greater than 0.0")
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal maxDepositAmount;

    @NotNull(message = "Minimum tenure is required")
    @Positive(message = "Minimum tenure must be greater than 0")
    @Column(nullable = false)
    private Integer minTenureMonths;

    @NotNull(message = "Maximum tenure is required")
    @Positive(message = "Maximum tenure must be greater than 0")
    @Column(nullable = false)
    private Integer maxTenureMonths;

    @Column(nullable = false)
    private Boolean active = false;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;


    @PrePersist
    public void onCreate(){
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    public void onUpdate(){
        this.updatedAt = LocalDateTime.now();
    }
}
