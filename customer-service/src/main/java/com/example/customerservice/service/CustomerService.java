package com.example.customerservice.service;

import com.example.customerservice.dto.*;
import com.example.customerservice.entity.*;
import com.example.customerservice.exception.ConflictException;
import com.example.customerservice.exception.NotFoundException;
import com.example.customerservice.repository.CustomerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class CustomerService {

    private final CustomerRepository repository;

    public CustomerService(CustomerRepository repository){
        this.repository=repository;
    }

    private Customer find(String code){
        return repository.findByCustomerCode(code).orElseThrow(()->new NotFoundException("Customer not found: "+code));
    }

    @Transactional
    public CustomerResponse create(CustomerRequest request){

        if(repository.existsByCustomerCode(request.customerCode()))
            throw new ConflictException("Customer code already exists");

        if(repository.existsByEmail(request.email()))
            throw new ConflictException("Email already exists");

        if(repository.existsByMobileNumber(request.mobileNumber()))
            throw new ConflictException("Mobile number already exists");

        Customer c=new Customer();

        c.customerCode=request.customerCode();
        c.fullName=request.fullName();
        c.email=request.email();
        c.mobileNumber=request.mobileNumber();
        c.dateOfBirth=request.dateOfBirth();
        return CustomerResponse.from(repository.save(c));
    }

    @Transactional(readOnly=true)
    public CustomerResponse get(String code){
        return CustomerResponse.from(find(code));
    }

    @Transactional(readOnly=true)
    public List<CustomerResponse> list(){
        return repository.findAll().stream().map(CustomerResponse::from).toList();
    }

    @Transactional
    public CustomerResponse update(String code,CustomerRequest request){
        Customer c=find(code);
        if(!code.equals(request.customerCode()))
            throw new IllegalArgumentException("Customer code cannot be changed");

        if(!c.email.equals(request.email()) && repository.existsByEmail(request.email()))
            throw new ConflictException("Email already exists");

        if(!c.mobileNumber.equals(request.mobileNumber()) && repository.existsByMobileNumber(request.mobileNumber()))
            throw new ConflictException("Mobile number already exists");

        c.fullName=request.fullName();
        c.email=request.email();
        c.mobileNumber=request.mobileNumber();
        c.dateOfBirth=request.dateOfBirth();
        return CustomerResponse.from(repository.save(c));
    }

    @Transactional
    public CustomerResponse verifyKyc(String code){
        Customer c=find(code);
        if(c.kycStatus!=KycStatus.PENDING)
            throw new IllegalArgumentException("Only PENDING KYC can be verified");
        c.kycStatus=KycStatus.VERIFIED;
        return CustomerResponse.from(repository.save(c));
    }

    @Transactional
    public CustomerResponse rejectKyc(String code){
        Customer c=find(code);
        if(c.kycStatus!=KycStatus.PENDING)
            throw new IllegalArgumentException("Only PENDING KYC can be rejected");
        c.kycStatus=KycStatus.REJECTED;
        return CustomerResponse.from(repository.save(c));
    }

    @Transactional
    public CustomerResponse activate(String code){
        Customer c=find(code);
        c.active=true;
        return CustomerResponse.from(repository.save(c));
    }

    @Transactional
    public CustomerResponse deactivate(String code){
        Customer c=find(code);
        c.active=false;
        return CustomerResponse.from(repository.save(c));
    }

    @Transactional(readOnly=true)
    public EligibilityResponse eligibility(String code){
        Customer c=find(code);
        boolean eligible=c.active && c.kycStatus==KycStatus.VERIFIED;
        String reason=eligible?"Eligible for FD/RD":!c.active?"Customer is inactive":"KYC is not verified";
        return new EligibilityResponse(code,eligible,c.active,c.kycStatus,reason);
    }
}
