package com.example.customerservice.entity;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name="customer")
public class Customer {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    public Long id;

    @Column(nullable=false,unique=true)
    public String customerCode;

    @Column(nullable=false)
    public String fullName;

    @Column(nullable=false,unique=true)
    public String email;

    @Column(nullable=false,unique=true)
    public String mobileNumber;

    @Column(nullable=false)
    public LocalDate dateOfBirth;

    @Enumerated(EnumType.STRING) @Column(nullable=false)
    public KycStatus kycStatus=KycStatus.PENDING;

    @Column(nullable=false)
    public boolean active=true;

    @Column(nullable=false,updatable=false)
    public LocalDateTime createdAt;

    @Column(nullable=false)
    public LocalDateTime updatedAt;

    @PrePersist
    public void created(){
        createdAt=LocalDateTime.now();updatedAt=createdAt;
    }

    @PreUpdate
    public void updated(){
        updatedAt=LocalDateTime.now();
    }
}
