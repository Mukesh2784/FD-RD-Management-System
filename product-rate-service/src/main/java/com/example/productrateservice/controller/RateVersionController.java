package com.example.productrateservice.controller;

import com.example.productrateservice.dto.RateVersionRequest;
import com.example.productrateservice.dto.RateVersionResponse;
import com.example.productrateservice.enums.ApprovalStatus;
import com.example.productrateservice.service.RateVersionService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/rate-versions")
public class RateVersionController {

    private final RateVersionService rateVersionService;

    public RateVersionController(RateVersionService rateVersionService) {
        this.rateVersionService = rateVersionService;
    }

    @PostMapping
    public ResponseEntity<RateVersionResponse> createDraftRate(@Valid @RequestBody RateVersionRequest request) {
        RateVersionResponse response = rateVersionService.createDraftRate(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<RateVersionResponse> getRateVersionById(@PathVariable Long id) {
        return ResponseEntity.ok(rateVersionService.getRateVersionById(id));
    }

    @GetMapping("/product/{productId}")
    public ResponseEntity<List<RateVersionResponse>> getRatesByProduct(@PathVariable Long productId) {
        return ResponseEntity.ok(rateVersionService.getRatesByProduct(productId));
    }

    @GetMapping("/status/{approvalStatus}")
    public ResponseEntity<List<RateVersionResponse>> getRatesByStatus(@PathVariable ApprovalStatus approvalStatus) {
        return ResponseEntity.ok(rateVersionService.getRatesByStatus(approvalStatus));
    }

    @PatchMapping("/{id}/submit")
    public ResponseEntity<RateVersionResponse> submitRateForApproval(@PathVariable Long id) {
        return ResponseEntity.ok(rateVersionService.submitRateForApproval(id));
    }

    @PatchMapping("/{id}/approve")
    public ResponseEntity<RateVersionResponse> approveRate(@PathVariable Long id) {
        return ResponseEntity.ok(rateVersionService.approveRate(id));
    }


    @PatchMapping("/{id}/reject")
    public ResponseEntity<RateVersionResponse> rejectRate(@PathVariable Long id) {
        return ResponseEntity.ok(rateVersionService.rejectRate(id));
    }

    @GetMapping("/applicable")
    public ResponseEntity<RateVersionResponse> getApplicableRate(@RequestParam String productCode,
            @RequestParam String customerSegment,
            @RequestParam String currency,
            @RequestParam BigDecimal amount,
            @RequestParam Integer tenureMonths,
            @RequestParam LocalDate asOfDate) {

        RateVersionResponse response = rateVersionService.getApplicableRate(
                productCode,
                customerSegment,
                currency,
                amount,
                tenureMonths,
                asOfDate
        );
        return ResponseEntity.ok(response);
    }
}