package com.example.transactionpaymentservice.repository;

import com.example.transactionpaymentservice.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.*;

@Repository
public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {

    Optional<PaymentTransaction> findByReferenceCode(String referenceCode);

    List<PaymentTransaction> findByAccountIdOrderByIdAsc(Long accountId);

    boolean existsByAccountIdAndType(Long accountId, TransactionType type);

    boolean existsByAccountIdAndTypeAndInstallmentNumber(Long accountId, TransactionType type, Integer installmentNumber);
}
