package com.example.interestmaturityservice.service;

import com.example.interestmaturityservice.client.DepositAccountClient;
import com.example.interestmaturityservice.dto.CalculationResponse;
import com.example.interestmaturityservice.entity.Calculation;
import com.example.interestmaturityservice.repository.CalculationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class MaturityService {

    private final DepositAccountClient client;

    private final InterestCalculator calculator;

    private final CalculationRepository repository;

    public MaturityService(DepositAccountClient client, InterestCalculator calculator, CalculationRepository repository) {
        this.client = client;
        this.calculator = calculator;
        this.repository = repository;
    }

    @Transactional
    public CalculationResponse calculate(Long accountId, String token) {
        var a = client.get(accountId, token);

        if (!accountId.equals(a.id()))
         throw new IllegalArgumentException("Account ID mismatch");

        if (!"ACTIVE".equals(a.status()))
         throw new IllegalArgumentException("Only ACTIVE accounts can be calculated");

        if (a.amount() == null || a.annualInterestRate() == null
                || a.tenureMonths() == null || a.maturityDate() == null || a.rateVersionId() == null)
            throw new IllegalArgumentException("Incomplete account data");

        var result = calculator.calculate(a.productType(), a.amount(), a.annualInterestRate(), a.tenureMonths());

        Calculation c = new Calculation();
        c.accountId = a.id();
        c.accountNumber = a.accountNumber();
        c.productType = a.productType();
        c.principal = result.principal();
        c.annualInterestRate = a.annualInterestRate();
        c.tenureMonths = a.tenureMonths();
        c.interest = result.interest();
        c.maturityAmount = result.maturityAmount();
        c.maturityDate = a.maturityDate();
        c.rateVersionId = a.rateVersionId();
        return CalculationResponse.from(repository.save(c));
    }

    @Transactional(readOnly = true)
    public List<CalculationResponse> history(Long accountId) {
        return repository.findByAccountIdOrderByIdDesc(accountId).stream().map(CalculationResponse::from).toList();
    }
}
