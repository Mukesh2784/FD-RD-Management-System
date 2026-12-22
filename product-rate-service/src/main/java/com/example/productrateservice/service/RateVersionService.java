package com.example.productrateservice.service;

import com.example.productrateservice.dto.RateVersionRequest;
import com.example.productrateservice.dto.RateVersionResponse;
import com.example.productrateservice.enums.ApprovalStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface RateVersionService {

    RateVersionResponse createDraftRate(RateVersionRequest request);

    RateVersionResponse getRateVersionById(Long id);

    List<RateVersionResponse> getRatesByProduct(Long productId);

    List<RateVersionResponse> getRatesByStatus(ApprovalStatus approvalStatus);

    RateVersionResponse submitRateForApproval(Long id);

    RateVersionResponse approveRate(Long id);

    RateVersionResponse rejectRate(Long id);

    RateVersionResponse getApplicableRate(String productCode, String customerSegment, String currency, BigDecimal amount, Integer tenureMonths, LocalDate asOfDate);
}
