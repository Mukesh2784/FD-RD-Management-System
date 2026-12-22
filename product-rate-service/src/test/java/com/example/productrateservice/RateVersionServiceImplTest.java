package com.example.productrateservice;

import com.example.productrateservice.dto.RateVersionResponse;
import com.example.productrateservice.entity.DepositProduct;
import com.example.productrateservice.entity.RateVersion;
import com.example.productrateservice.enums.ApprovalStatus;
import com.example.productrateservice.repository.DepositProductRepository;
import com.example.productrateservice.repository.RateVersionRepository;

import com.example.productrateservice.service.RateVersionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class RateVersionServiceImplTest {

    @Mock
    private RateVersionRepository rateVersionRepository;

    @Mock
    private DepositProductRepository depositProductRepository;

    @InjectMocks
    private RateVersionServiceImpl rateVersionService;

    private DepositProduct product;
    private RateVersion rateVersion;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "checker001",
                        null,
                        List.of()));

        product = new DepositProduct();
        product.setId(1L);
        product.setProductCode("FD001");
        product.setActive(true);
        product.setMinDepositAmount(new BigDecimal("10000"));
        product.setMaxDepositAmount(new BigDecimal("1000000"));
        product.setMinTenureMonths(6);
        product.setMaxTenureMonths(12);

        rateVersion = new RateVersion();

        rateVersion.setId(1L);
        rateVersion.setDepositProduct(product);
        rateVersion.setCustomerSegment("GENERAL");
        rateVersion.setCurrency("INR");
        rateVersion.setMinAmount(new BigDecimal("10000"));
        rateVersion.setMaxAmount(new BigDecimal("1000000"));
        rateVersion.setMinTenureMonths(6);
        rateVersion.setMaxTenureMonths(12);
        rateVersion.setAnnualInterestRate(new BigDecimal("6.50"));
        rateVersion.setEffectiveFrom(LocalDate.of(2026, 12, 20));
        rateVersion.setVersionNumber(1);
        rateVersion.setCreatedBy("maker001");
        rateVersion.setApprovalStatus(ApprovalStatus.PENDING_APPROVAL);
    }

    @org.junit.jupiter.api.AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void approveRate_ShouldApprovePendingRate() {
        when(rateVersionRepository.findById(1L)).thenReturn(Optional.of(rateVersion));
        when(rateVersionRepository.findByApprovalStatus(ApprovalStatus.APPROVED)).thenReturn(List.of());
        when(rateVersionRepository.save(any(RateVersion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        RateVersionResponse response = rateVersionService.approveRate(1L);
        assertEquals(ApprovalStatus.APPROVED, response.getApprovalStatus());
        assertEquals("checker001", response.getApprovedBy());
        verify(rateVersionRepository)
                .save(any(RateVersion.class));
    }

    @Test
    void approveRate_ShouldRejectInvalidState() {
        rateVersion.setApprovalStatus(ApprovalStatus.REJECTED);
        when(rateVersionRepository.findById(1L)).thenReturn(Optional.of(rateVersion));
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> rateVersionService.approveRate(1L));
        assertEquals("Only PENDING_APPROVAL rates can be approved", exception.getMessage());
        verify(rateVersionRepository, never())
                .save(any(RateVersion.class));
    }

    @Test
    void approveRate_ShouldRejectOverlappingApprovedRate() {

        RateVersion existingApprovedRate = new RateVersion();

        existingApprovedRate.setId(2L);
        existingApprovedRate.setDepositProduct(product);
        existingApprovedRate.setCustomerSegment("GENERAL");
        existingApprovedRate.setCurrency("INR");
        existingApprovedRate.setMinAmount(new BigDecimal("20000"));
        existingApprovedRate.setMaxAmount(new BigDecimal("500000"));
        existingApprovedRate.setMinTenureMonths(6);
        existingApprovedRate.setMaxTenureMonths(12);
        existingApprovedRate.setEffectiveFrom(LocalDate.of(2026, 12, 20));
        existingApprovedRate.setApprovalStatus(ApprovalStatus.APPROVED);

        when(rateVersionRepository.findById(1L)).thenReturn(Optional.of(rateVersion));
        when(rateVersionRepository.findByApprovalStatus(ApprovalStatus.APPROVED)).thenReturn(List.of(existingApprovedRate));
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> rateVersionService.approveRate(1L));
        assertEquals("An overlapping approved rate already exists for this product", exception.getMessage());
        verify(rateVersionRepository, never())
                .save(any(RateVersion.class));
    }

    @Test
    void getApplicableRate_ShouldReturnMatchingApprovedRate() {
        rateVersion.setApprovalStatus(ApprovalStatus.APPROVED);
        when(depositProductRepository.findByProductCode("FD001")).thenReturn(Optional.of(product));
        when(rateVersionRepository.findByDepositProduct_IdAndApprovalStatus(1L, ApprovalStatus.APPROVED)).thenReturn(List.of(rateVersion));
        RateVersionResponse response = rateVersionService.getApplicableRate(
                        "FD001",
                        "GENERAL",
                        "INR",
                        new BigDecimal("50000"),
                        12,
                        LocalDate.of(2026, 12, 20));
        assertNotNull(response);
        assertEquals(0, new BigDecimal("6.50").compareTo(response.getAnnualInterestRate()));
        assertEquals(ApprovalStatus.APPROVED, response.getApprovalStatus());
    }
}
