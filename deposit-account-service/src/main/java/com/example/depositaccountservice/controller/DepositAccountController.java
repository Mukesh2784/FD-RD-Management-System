package com.example.depositaccountservice.controller;

import com.example.depositaccountservice.dto.*;
import com.example.depositaccountservice.service.DepositAccountService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.List;


@RestController
@RequestMapping("/api/v1/deposit-accounts")
public class DepositAccountController {

    private final DepositAccountService service;

    public DepositAccountController(DepositAccountService service){
        this.service=service;
    }

    @PostMapping
    public ResponseEntity<AccountResponse> open(@Valid @RequestBody OpenAccountRequest request,
           @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {

        if(!authorization.startsWith("Bearer ")) throw new IllegalArgumentException("Bearer token required");
        return ResponseEntity.status(HttpStatus.CREATED).body(service.open(request,authorization.substring(7)));
    }

    @GetMapping("/{id}")
    public AccountResponse get(@PathVariable Long id){
        return service.get(id);
    }

    @GetMapping
    public List<AccountResponse> list(@RequestParam String customerId){
        return service.listByCustomer(customerId);
    }

    @PatchMapping("/{id}/close")
    public AccountResponse close(@PathVariable Long id){
        return service.close(id);
    }
}
