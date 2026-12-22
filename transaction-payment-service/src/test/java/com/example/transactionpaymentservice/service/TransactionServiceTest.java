package com.example.transactionpaymentservice.service;

import com.example.transactionpaymentservice.client.DepositAccountClient;
import com.example.transactionpaymentservice.dto.TransactionRequest;
import com.example.transactionpaymentservice.entity.*;
import com.example.transactionpaymentservice.repository.PaymentTransactionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class TransactionServiceTest {

    @Mock
    DepositAccountClient client;
    @Mock
    PaymentTransactionRepository repository;
    @InjectMocks
    TransactionService service;

    @Test
    public void rejectsClosedAccount() {
        var req = new TransactionRequest(1L, "REF-000001", TransactionType.FD_FUNDING, new BigDecimal("50000"), null);
        when(repository.findByReferenceCode(req.referenceCode())).thenReturn(Optional.empty());
        when(client.get(1L, "token")).thenReturn(new DepositAccountClient.AccountSnapshot(1L, "DEP-1", "C001", "FD", "INR", new BigDecimal("50000"), 12, "CLOSED"));
        assertThrows(IllegalArgumentException.class, () -> service.record(req, "token"));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    public void duplicateReferenceReturnsExistingRecord() {
        PaymentTransaction t = new PaymentTransaction();
        t.id = 1L;
        t.accountId = 1L;
        t.referenceCode = "REF-000001";
        t.type = TransactionType.FD_FUNDING;
        t.amount = new BigDecimal("50000");
        when(repository.findByReferenceCode(t.referenceCode)).thenReturn(Optional.of(t));
        var result = service.record(new TransactionRequest(1L, t.referenceCode, t.type, t.amount, null), "token");
        assertEquals(1L, result.id());
        verifyNoInteractions(client);
    }
}
