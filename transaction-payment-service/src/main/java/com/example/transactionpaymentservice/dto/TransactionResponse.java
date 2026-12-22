package com.example.transactionpaymentservice.dto;

import com.example.transactionpaymentservice.entity.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionResponse(

        Long id,

        String referenceCode,

        Long accountId,

        String accountNumber,

        String customerId,

        TransactionType type,

        BigDecimal amount,

        String currency,

        Integer installmentNumber,

        String status,

        LocalDateTime createdAt) {

    public static TransactionResponse from(PaymentTransaction t) {
        return new TransactionResponse(t.id, t.referenceCode, t.accountId, t.accountNumber, t.customerId, t.type, t.amount, t.currency, t.installmentNumber, t.status, t.createdAt);
    }
}
