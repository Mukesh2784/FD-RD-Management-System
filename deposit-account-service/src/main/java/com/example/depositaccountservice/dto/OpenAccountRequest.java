package com.example.depositaccountservice.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;


public record OpenAccountRequest(

        @NotBlank String customerId,

        @NotBlank String productCode,

        @NotBlank String customerSegment,

        @NotBlank @Pattern(regexp="[A-Z]{3}") String currency,

        @NotNull @DecimalMin(value="0.0",inclusive=false) BigDecimal amount,

        @NotNull @Positive Integer tenureMonths,

        @NotNull LocalDate openingDate) {

}
