package com.example.interestmaturityservice.controller;

import com.example.interestmaturityservice.dto.CalculationResponse;
import com.example.interestmaturityservice.service.MaturityService;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/maturity")
public class MaturityController {

    private final MaturityService service;

    public MaturityController(MaturityService service) {
        this.service = service;
    }

    @PostMapping("/calculate/{accountId}")
    public ResponseEntity<CalculationResponse> calculate(@PathVariable Long accountId,
                                                         @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        if (!authorization.startsWith("Bearer "))
         throw new IllegalArgumentException("Bearer token required");
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.calculate(accountId, authorization.substring(7)));
    }

    @GetMapping("/history/{accountId}")
    public List<CalculationResponse> history(@PathVariable Long accountId) {
        return service.history(accountId);
    }
}
