package com.example.productrateservice.repository;

import com.example.productrateservice.entity.DepositProduct;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface DepositProductRepository extends JpaRepository<DepositProduct, Long> {

   Optional<DepositProduct> findByProductCode(String productCode);

    boolean existsByProductCode(String productCode);

}
