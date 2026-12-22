package com.example.transactionpaymentservice.controller;

import com.example.transactionpaymentservice.dto.*;
import com.example.transactionpaymentservice.service.TransactionService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/transactions")
public class TransactionController {
    private final TransactionService service;

    public TransactionController(TransactionService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<TransactionResponse> record(@Valid @RequestBody TransactionRequest request,
                                                      @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        if (!authorization.startsWith("Bearer "))
         throw new IllegalArgumentException("Bearer token required");
        return ResponseEntity.status(HttpStatus.CREATED).body(service.record(request, authorization.substring(7)));
    }

    @GetMapping("/{id}")
    public TransactionResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @GetMapping("/account/{accountId}")
    public List<TransactionResponse> history(@PathVariable Long accountId) {
        return service.history(accountId);
    }
}
