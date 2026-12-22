package com.example.depositaccountservice.service;

import com.example.depositaccountservice.client.CustomerClient;
import com.example.depositaccountservice.client.ProductRateClient;
import com.example.depositaccountservice.dto.OpenAccountRequest;
import com.example.depositaccountservice.entity.DepositAccount;
import com.example.depositaccountservice.repository.DepositAccountRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DepositAccountServiceTest {

    @Mock
    DepositAccountRepository repository;

    @Mock
    ProductRateClient client;

    @InjectMocks
    DepositAccountService service;

    @Mock
    CustomerClient customerClient;

    @Test
    void opensAccountWithApprovedRate() {
        when(customerClient.checkEligibility("C001", "token"))
                .thenReturn(
                        new CustomerClient.CustomerEligibilityResponse(
                                "C001",
                                true,
                                true,
                                "VERIFIED",
                                "Eligible for FD/RD"
                        )
                );
        LocalDate date=LocalDate.of(2026,12,20);

        var request=new OpenAccountRequest("C001","FD001","GENERAL","INR",new BigDecimal("50000"),12,date);

        when(client.product("FD001","token")).thenReturn(new ProductRateClient.ProductInfo("FD001","FD",true,
            new BigDecimal("10000"),new BigDecimal("1000000"),6,12));

        when(client.applicable("FD001","GENERAL","INR",new BigDecimal("50000"),12,date,"token"))
            .thenReturn(new ProductRateClient.RateInfo(1L,new BigDecimal("6.50"),"APPROVED"));

        when(repository.save(any(DepositAccount.class))).thenAnswer(invocation->{
            DepositAccount a=invocation.getArgument(0);a.id=1L;return a;});

        var response=service.open(request,"token");
        assertEquals(1L,response.id());
        assertEquals(1L,response.rateVersionId());
        assertEquals(date.plusMonths(12),response.maturityDate());
    }
}
