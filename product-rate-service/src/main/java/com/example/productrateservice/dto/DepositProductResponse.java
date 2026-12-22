package com.example.productrateservice.dto;

import com.example.productrateservice.enums.DepositType;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
public class DepositProductResponse {

    private Long id;

    private String productCode;

    private String productName;

    private DepositType productType;

    private BigDecimal minDepositAmount;

    private BigDecimal maxDepositAmount;

    private Integer minTenureMonths;

    private Integer maxTenureMonths;

    private Boolean active;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

}
