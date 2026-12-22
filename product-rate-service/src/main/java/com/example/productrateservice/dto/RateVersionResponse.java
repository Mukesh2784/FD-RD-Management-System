package com.example.productrateservice.dto;

import com.example.productrateservice.enums.ApprovalStatus;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
public class RateVersionResponse {

    private Long id;

    private String productCode;

    private String customerSegment;

    private String currency;

    private Integer minTenureMonths;

    private Integer maxTenureMonths;

    private BigDecimal minAmount;

    private BigDecimal maxAmount;

    private BigDecimal annualInterestRate;

    private LocalDate effectiveFrom;

    private LocalDate effectiveTo;

    private Integer versionNumber;

    private ApprovalStatus approvalStatus;

    private String createdBy;

    private String approvedBy;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}