package com.example.productrateservice.service;

import com.example.productrateservice.dto.DepositProductRequest;
import com.example.productrateservice.dto.DepositProductResponse;
import com.example.productrateservice.entity.DepositProduct;
import com.example.productrateservice.exception.DuplicateProductException;
import com.example.productrateservice.exception.ProductNotFoundException;
import com.example.productrateservice.repository.DepositProductRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class DepositProductServiceImpl implements DepositProductService{

    private final DepositProductRepository depositProductRepository;

    public DepositProductServiceImpl(DepositProductRepository depositProductRepository) {
        this.depositProductRepository = depositProductRepository;
    }

    @Override
    public DepositProductResponse createProduct(DepositProductRequest depositProductRequest) {

        if(depositProductRepository.existsByProductCode(depositProductRequest.getProductCode())){
            throw new DuplicateProductException(("Product code " + depositProductRequest.getProductCode() + " already exists"));
        }

        if(depositProductRequest.getMaxDepositAmount().compareTo(depositProductRequest.getMinDepositAmount()) < 0){
            throw new IllegalArgumentException("Maximum deposit must be greater than or equal to minimum deposit");
        }

        if(depositProductRequest.getMaxTenureMonths().compareTo(depositProductRequest.getMinTenureMonths()) < 0){
            throw new IllegalArgumentException("Maximum tenure must be greater than or equal to minimum tenure");
        }

        DepositProduct depositProduct = getDepositProduct(depositProductRequest);

        DepositProduct savedProduct = depositProductRepository.save(depositProduct);

        return getDepositProductResponse(savedProduct);
    }

    private DepositProduct getDepositProduct(DepositProductRequest depositProductRequest) {
        DepositProduct depositProduct = new DepositProduct();

        depositProduct.setProductCode(depositProductRequest.getProductCode());
        depositProduct.setProductName(depositProductRequest.getProductName());
        depositProduct.setProductType(depositProductRequest.getProductType());
        depositProduct.setMinDepositAmount(depositProductRequest.getMinDepositAmount());
        depositProduct.setMaxDepositAmount(depositProductRequest.getMaxDepositAmount());
        depositProduct.setMinTenureMonths(depositProductRequest.getMinTenureMonths());
        depositProduct.setMaxTenureMonths(depositProductRequest.getMaxTenureMonths());
        return depositProduct;
    }

     private DepositProductResponse getDepositProductResponse(DepositProduct depositProduct) {
        DepositProductResponse depositProductResponse = new DepositProductResponse();

        depositProductResponse.setId(depositProduct.getId());
        depositProductResponse.setProductCode(depositProduct.getProductCode());
        depositProductResponse.setProductName(depositProduct.getProductName());
        depositProductResponse.setProductType(depositProduct.getProductType());
        depositProductResponse.setMinDepositAmount(depositProduct.getMinDepositAmount());
        depositProductResponse.setMaxDepositAmount(depositProduct.getMaxDepositAmount());
        depositProductResponse.setMinTenureMonths(depositProduct.getMinTenureMonths());
        depositProductResponse.setMaxTenureMonths(depositProduct.getMaxTenureMonths());
        depositProductResponse.setActive(depositProduct.getActive());
        depositProductResponse.setCreatedAt(depositProduct.getCreatedAt());
        depositProductResponse.setUpdatedAt(depositProduct.getUpdatedAt());
        return depositProductResponse;
    }

    @Override
    public DepositProductResponse getProductByCode(String productCode) {

      return getDepositProductResponse(depositProductRepository.findByProductCode(productCode).orElseThrow(
                () -> new ProductNotFoundException("Product code " + productCode + " does not exist")));
    }

    @Override
    public List<DepositProductResponse> getAllProducts() {

        List<DepositProduct> depositProducts = depositProductRepository.findAll();
        return depositProducts
                .stream()
                .map(product -> getDepositProductResponse(product))
                .toList();
    }

    @Override
    public DepositProductResponse updateProduct(DepositProductRequest depositProductRequest, String productCode) {
        DepositProduct depositProduct = depositProductRepository.findByProductCode(productCode).orElseThrow(
                () -> new ProductNotFoundException("Product code " + productCode + " does not exist"));

        if (!productCode.equals(depositProductRequest.getProductCode())) {
            throw new IllegalArgumentException("Product code cannot be changed");
        }

        if (depositProduct.getProductType() != depositProductRequest.getProductType()) {
            throw new IllegalArgumentException("Product type cannot be changed");
        }

        if (depositProductRequest.getMaxDepositAmount().compareTo(depositProductRequest.getMinDepositAmount()) < 0) {
            throw new IllegalArgumentException("Maximum deposit must be greater than or equal to minimum deposit");
        }

        if (depositProductRequest.getMaxTenureMonths().compareTo(depositProductRequest.getMinTenureMonths()) < 0) {
            throw new IllegalArgumentException("Maximum tenure must be greater than or equal to minimum tenure");
        }

        depositProduct.setMinDepositAmount(depositProductRequest.getMinDepositAmount());
        depositProduct.setMaxDepositAmount(depositProductRequest.getMaxDepositAmount());
        depositProduct.setMaxTenureMonths(depositProductRequest.getMaxTenureMonths());
        depositProduct.setProductName(depositProductRequest.getProductName());
        depositProduct.setMinTenureMonths(depositProductRequest.getMinTenureMonths());

        DepositProduct updateProduct = depositProductRepository.save(depositProduct);
        return getDepositProductResponse(updateProduct);


    }

    @Override
    public DepositProductResponse activateProduct(String productCode) {
        DepositProduct depositProduct = depositProductRepository.findByProductCode(productCode).orElseThrow(
                () -> new ProductNotFoundException("Product code " + productCode + " does not exist"));

         if(!Boolean.TRUE.equals(depositProduct.getActive())){
             depositProduct.setActive(true);
             depositProduct = depositProductRepository.save(depositProduct);
         }
         return getDepositProductResponse(depositProduct);
    }

    @Override
    public DepositProductResponse deactivateProduct(String productCode) {
        DepositProduct depositProduct = depositProductRepository.findByProductCode(productCode).orElseThrow(
                () -> new ProductNotFoundException("Product code " + productCode + " does not exist"));

         if(Boolean.TRUE.equals(depositProduct.getActive())){
             depositProduct.setActive(false);
            depositProduct = depositProductRepository.save(depositProduct);
         }
         return getDepositProductResponse(depositProduct);
    }
}
