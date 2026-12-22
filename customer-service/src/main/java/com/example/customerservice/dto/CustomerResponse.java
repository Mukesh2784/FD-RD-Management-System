package com.example.customerservice.dto;

import com.example.customerservice.entity.*;
import java.time.*;

public record CustomerResponse(
         Long id,

         String customerCode,

         String fullName,

         String email,

         String mobileNumber,

         LocalDate dateOfBirth,

         KycStatus kycStatus,

         boolean active,

         LocalDateTime createdAt,

         LocalDateTime updatedAt)
{
    public static CustomerResponse from(Customer c){
        return new CustomerResponse(c.id,c.customerCode,c.fullName,c.email,
        c.mobileNumber,c.dateOfBirth,c.kycStatus,c.active,c.createdAt,c.updatedAt);
    }
}
