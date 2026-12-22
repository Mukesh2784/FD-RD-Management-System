package com.example.productrateservice.controller;

import com.example.productrateservice.dto.DepositProductRequest;
import com.example.productrateservice.dto.DepositProductResponse;
import com.example.productrateservice.service.DepositProductService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/deposit-products")
public class DepositProductController {

    private final DepositProductService depositProductService;

    public DepositProductController(DepositProductService depositProductService){
        this.depositProductService = depositProductService;
    }

    @GetMapping("/{productCode}")
    public ResponseEntity<DepositProductResponse> getProductByCode(@PathVariable String productCode){
        return ResponseEntity.ok(depositProductService.getProductByCode(productCode));
    }

    @GetMapping()
    public ResponseEntity<List<DepositProductResponse>> getAllProducts(){
        return ResponseEntity.ok(depositProductService.getAllProducts());
    }

    @PostMapping()
    public ResponseEntity<DepositProductResponse> createProduct(@Valid @RequestBody DepositProductRequest depositProductRequest){
        DepositProductResponse depositProductResponse = depositProductService.createProduct(depositProductRequest);
        return ResponseEntity.status(HttpStatus.CREATED).body(depositProductResponse);
    }

    @PutMapping("/{productCode}")
    public ResponseEntity<DepositProductResponse> updateProduct(@Valid @RequestBody DepositProductRequest depositProductRequest, @PathVariable String productCode){
         DepositProductResponse depositProductResponse = depositProductService.updateProduct(depositProductRequest, productCode);
        return ResponseEntity.status(HttpStatus.OK).body(depositProductResponse);
    }


    @PatchMapping("/{productCode}/activate")
    public ResponseEntity<DepositProductResponse> activeProduct(@PathVariable String productCode){
        DepositProductResponse depositProductResponse = depositProductService.activateProduct(productCode);
        return ResponseEntity.status(HttpStatus.OK).body(depositProductResponse);
    }

    @PatchMapping("/{productCode}/deactivate")
    public ResponseEntity<DepositProductResponse> deactivateProduct(@PathVariable String productCode){
        DepositProductResponse depositProductResponse = depositProductService.deactivateProduct(productCode);
        return ResponseEntity.status(HttpStatus.OK).body(depositProductResponse);
    }
}
