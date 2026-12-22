package com.example.productrateservice.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
public class RateVersionRequest {

    @NotBlank(message = "Product code is required")
    private String productCode;

    @NotBlank(message = "Customer segment is required")
    private String customerSegment;

    @NotBlank(message = "Currency is required")
    @Pattern(regexp = "^[A-Z]{3}$", message = "Currency must be a three-letter uppercase code")
    private String currency;

    @NotNull(message = "Minimum tenure months is required")
    @Positive(message = "Minimum tenure months must be positive")
    private Integer minTenureMonths;

    @NotNull(message = "Maximum tenure months is required")
    @Positive(message = "Maximum tenure months must be positive")
    private Integer maxTenureMonths;

    @NotNull(message = "Minimum amount is required")
    @DecimalMin(value = "0.0", inclusive = false, message = "Minimum amount must be greater than zero")
    private BigDecimal minAmount;

    @NotNull(message = "Maximum amount is required")
    @DecimalMin(value = "0.0", inclusive = false, message = "Maximum amount must be greater than zero")
    private BigDecimal maxAmount;

    @NotNull(message = "Annual interest rate is required")
    @DecimalMin(value = "0.0", message = "Annual interest rate cannot be negative")
    private BigDecimal annualInterestRate;

    @NotNull(message = "Effective from date is required")
    private LocalDate effectiveFrom;

    private LocalDate effectiveTo;
}