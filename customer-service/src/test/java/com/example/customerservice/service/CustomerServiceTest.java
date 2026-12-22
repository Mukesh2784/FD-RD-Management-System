package com.example.customerservice.service;

import com.example.customerservice.entity.*;
import com.example.customerservice.repository.CustomerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock
    CustomerRepository repository;

    @InjectMocks
    CustomerService service;

    @Test void eligibleOnlyWhenActiveAndVerified(){
        Customer c=new Customer();c.customerCode="C001";c.active=true;c.kycStatus=KycStatus.VERIFIED;
        when(repository.findByCustomerCode("C001")).thenReturn(Optional.of(c));
        assertTrue(service.eligibility("C001").eligible());
        c.active=false;
        assertFalse(service.eligibility("C001").eligible());
    }

    @Test void cannotVerifyRejectedKyc(){
        Customer c=new Customer();c.customerCode="C001";c.kycStatus=KycStatus.REJECTED;
        when(repository.findByCustomerCode("C001")).thenReturn(Optional.of(c));
        assertThrows(IllegalArgumentException.class,()->service.verifyKyc("C001"));
    }
}
