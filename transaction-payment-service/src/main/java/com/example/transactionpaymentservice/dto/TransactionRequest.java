package com.example.transactionpaymentservice.dto;

import com.example.transactionpaymentservice.entity.TransactionType;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record TransactionRequest(

        @NotNull
        @Positive
        Long accountId,

        @NotBlank
        @Pattern(regexp = "[A-Za-z0-9_-]{6,64}")
        String referenceCode,

        @NotNull
        TransactionType type,

        @NotNull
        @DecimalMin(value = "0.0", inclusive = false)
        BigDecimal amount,
        Integer installmentNumber) {
}
