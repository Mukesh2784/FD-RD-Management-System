package com.example.depositaccountservice.repository;

import com.example.depositaccountservice.entity.DepositAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DepositAccountRepository extends JpaRepository<DepositAccount,Long> {

    List<DepositAccount> findByCustomerId(String customerId);

}
