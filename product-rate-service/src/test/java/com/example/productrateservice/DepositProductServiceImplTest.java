package com.example.productrateservice;

import com.example.productrateservice.dto.DepositProductRequest;
import com.example.productrateservice.dto.DepositProductResponse;
import com.example.productrateservice.entity.DepositProduct;
import com.example.productrateservice.enums.DepositType;
import com.example.productrateservice.exception.DuplicateProductException;
import com.example.productrateservice.repository.DepositProductRepository;

import com.example.productrateservice.service.DepositProductServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class DepositProductServiceImplTest {

    @Mock
    private DepositProductRepository depositProductRepository;

    @InjectMocks
    private DepositProductServiceImpl depositProductService;

    private DepositProductRequest request;

    @BeforeEach
    void setUp() {

        request = new DepositProductRequest();

        request.setProductCode("FD001");
        request.setProductName("Fixed Deposit");
        request.setProductType(DepositType.FD);

        request.setMinDepositAmount(new BigDecimal("10000"));
        request.setMaxDepositAmount(new BigDecimal("1000000"));

        request.setMinTenureMonths(6);
        request.setMaxTenureMonths(12);
    }

    @Test
    void createProduct_ShouldReturnCreatedProduct() {

        when(depositProductRepository.existsByProductCode("FD001"))
                .thenReturn(false);

        when(depositProductRepository.save(any(DepositProduct.class)))
                .thenAnswer(invocation -> {
                    DepositProduct product = invocation.getArgument(0);
                    product.setId(1L);
                    return product;
                });
        DepositProductResponse response = depositProductService.createProduct(request);
        assertNotNull(response);
        assertEquals("FD001", response.getProductCode());
        assertEquals(DepositType.FD, response.getProductType());
        assertEquals(false, response.getActive());
        verify(depositProductRepository, times(1))
                .save(any(DepositProduct.class));
    }

    @Test
    void createProduct_ShouldThrowException_WhenProductAlreadyExists() {
        when(depositProductRepository.existsByProductCode("FD001")).thenReturn(true);
        assertThrows(DuplicateProductException.class, () -> depositProductService.createProduct(request));
        verify(depositProductRepository, never())
                .save(any(DepositProduct.class));
    }

    @Test
    void createProduct_ShouldRejectInvalidAmountRange() {
        request.setMinDepositAmount(new BigDecimal("100000"));
        request.setMaxDepositAmount(new BigDecimal("10000"));
        when(depositProductRepository.existsByProductCode("FD001")).thenReturn(false);
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> depositProductService.createProduct(request));
        assertEquals("Maximum deposit must be greater than or equal to minimum deposit", exception.getMessage());
        verify(depositProductRepository, never())
                .save(any(DepositProduct.class));
    }
}
