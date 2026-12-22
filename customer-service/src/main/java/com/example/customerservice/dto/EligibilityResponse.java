package com.example.customerservice.dto;

import com.example.customerservice.entity.KycStatus;

public record EligibilityResponse(

        String customerCode,

        boolean eligible,

        boolean active,

        KycStatus kycStatus,

        String reason) {

}
