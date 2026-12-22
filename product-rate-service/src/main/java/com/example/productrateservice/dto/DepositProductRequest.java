package com.example.productrateservice.dto;

import com.example.productrateservice.enums.DepositType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class DepositProductRequest {

    @NotBlank(message = "Product code is required")
    private String productCode;

    @NotBlank(message = "Product name is required")
    private String productName;

    @NotNull(message = "Product type is required")
    private DepositType productType;

    @NotNull(message = "Minimum deposit amount is required")
    @DecimalMin(value = "0.0", inclusive = false, message = "Minimum deposit amount must be greater than 0")
    private BigDecimal minDepositAmount;

    @NotNull(message = "Maximum deposit amount is required")
    @DecimalMin(value = "0.0", inclusive = false, message = "Maximum deposit amount must be greater than 0")
    private BigDecimal maxDepositAmount;

    @NotNull(message = "Minimum tenure months is required")
    @Positive(message = "Minimum tenure months must be a positive integer")
    private Integer minTenureMonths;

    @NotNull(message = "Maximum tenure months is required")
    @Positive(message = "Maximum tenure months must be a positive integer")
    private Integer maxTenureMonths;
}
