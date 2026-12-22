package com.example.productrateservice.service;

import com.example.productrateservice.controller.DepositProductController;
import com.example.productrateservice.dto.DepositProductRequest;
import com.example.productrateservice.dto.DepositProductResponse;

import java.util.List;

public interface DepositProductService {

   DepositProductResponse createProduct(DepositProductRequest depositProductRequest);

   DepositProductResponse getProductByCode(String productCode);

   List<DepositProductResponse> getAllProducts();

   DepositProductResponse updateProduct(DepositProductRequest depositProductRequest, String productCode);

   DepositProductResponse activateProduct(String productCode);

    DepositProductResponse deactivateProduct(String productCode);
}
