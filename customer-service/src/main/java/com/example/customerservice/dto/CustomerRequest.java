package com.example.customerservice.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record CustomerRequest(

    @NotBlank String customerCode,

    @NotBlank String fullName,

    @NotBlank @Email String email,

    @NotBlank @Pattern(regexp="^[0-9]{10}$",message="Mobile number must contain 10 digits") String mobileNumber,

    @NotNull @Past LocalDate dateOfBirth) {

}
