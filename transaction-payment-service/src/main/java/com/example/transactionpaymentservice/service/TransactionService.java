package com.example.transactionpaymentservice.service;

import com.example.transactionpaymentservice.client.DepositAccountClient;
import com.example.transactionpaymentservice.dto.*;
import com.example.transactionpaymentservice.entity.*;
import com.example.transactionpaymentservice.exception.ConflictException;
import com.example.transactionpaymentservice.exception.NotFoundException;
import com.example.transactionpaymentservice.repository.PaymentTransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class TransactionService {

    private final DepositAccountClient client;

    private final PaymentTransactionRepository repository;

    public TransactionService(DepositAccountClient client, PaymentTransactionRepository repository) {
        this.client = client;
        this.repository = repository;
    }

    @Transactional
    public TransactionResponse record(TransactionRequest req, String token) {

        Optional<PaymentTransaction> existing = repository.findByReferenceCode(req.referenceCode());

        if (existing.isPresent()) {
            PaymentTransaction t = existing.get();
            if (!t.accountId.equals(req.accountId())
                    || t.type != req.type()
                    || t.amount.compareTo(req.amount()) != 0
                    || !Objects.equals(t.installmentNumber, req.installmentNumber()))
                throw new ConflictException("Reference code already used for another transaction");
            return TransactionResponse.from(t);
        }

        var a = client.get(req.accountId(), token);

        if (!req.accountId().equals(a.id()))
            throw new IllegalArgumentException("Account ID mismatch");

        if (!"ACTIVE".equals(a.status()))
            throw new IllegalArgumentException("Only ACTIVE accounts accept transactions");

        if (a.amount() == null || a.tenureMonths() == null)
            throw new IllegalArgumentException("Incomplete account data");

        if (req.type() == TransactionType.FD_FUNDING) {
            if (!"FD".equals(a.productType()))
                throw new IllegalArgumentException("FD_FUNDING requires an FD account");

            if (req.installmentNumber() != null)
                throw new IllegalArgumentException("FD funding cannot have installment number");

            if (req.amount().compareTo(a.amount()) != 0)
                throw new IllegalArgumentException("FD funding must match account amount");

            if (repository.existsByAccountIdAndType(a.id(), TransactionType.FD_FUNDING))
                throw new ConflictException("FD already funded");
        } else if (req.type() == TransactionType.RD_INSTALLMENT) {
            if (!"RD".equals(a.productType()))
                throw new IllegalArgumentException("RD_INSTALLMENT requires an RD account");
            if (req.installmentNumber() == null || req.installmentNumber() < 1 || req.installmentNumber() > a.tenureMonths())
                throw new IllegalArgumentException("Installment number must be within 1 and tenure months");
            if (req.amount().compareTo(a.amount()) != 0)
                throw new IllegalArgumentException("RD installment must match monthly account amount");
            if (repository.existsByAccountIdAndTypeAndInstallmentNumber(a.id(), TransactionType.RD_INSTALLMENT, req.installmentNumber()))
                throw new ConflictException("RD installment already recorded");
        } else {
            throw new IllegalArgumentException("Unsupported transaction type");
        }
        PaymentTransaction t = new PaymentTransaction();
        t.referenceCode = req.referenceCode();
        t.accountId = a.id();
        t.accountNumber = a.accountNumber();
        t.customerId = a.customerId();
        t.type = req.type();
        t.amount = req.amount();
        t.currency = a.currency();
        t.installmentNumber = req.installmentNumber();
        return TransactionResponse.from(repository.saveAndFlush(t));
    }

    @Transactional(readOnly = true)
    public TransactionResponse get(Long id) {
        return TransactionResponse.from(repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Transaction not found: " + id)));
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> history(Long accountId) {
        return repository.findByAccountIdOrderByIdAsc(accountId).stream().map(TransactionResponse::from).toList();
    }
}
