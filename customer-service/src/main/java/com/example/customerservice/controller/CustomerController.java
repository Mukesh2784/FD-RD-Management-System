package com.example.customerservice.controller;


import com.example.customerservice.dto.*;
import com.example.customerservice.service.CustomerService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/v1/customers")
public class CustomerController {

    private final CustomerService service;

    public CustomerController(CustomerService service){
        this.service=service;
    }

    @PostMapping
    public ResponseEntity<CustomerResponse> create(@Valid @RequestBody CustomerRequest request){
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @GetMapping("/{code}")
    public CustomerResponse get(@PathVariable String code){
        return service.get(code);
    }

    @GetMapping
    public List<CustomerResponse> list(){
        return service.list();
    }

    @PutMapping("/{code}")
    public CustomerResponse update(@PathVariable String code,@Valid @RequestBody CustomerRequest request){
        return service.update(code,request);
    }

    @PatchMapping("/{code}/verify-kyc")
    public CustomerResponse verify(@PathVariable String code){
        return service.verifyKyc(code);
    }

    @PatchMapping("/{code}/reject-kyc")
    public CustomerResponse reject(@PathVariable String code){
        return service.rejectKyc(code);
    }

    @PatchMapping("/{code}/activate")
    public CustomerResponse activate(@PathVariable String code){
        return service.activate(code);
    }

    @PatchMapping("/{code}/deactivate")
    public CustomerResponse deactivate(@PathVariable String code){
        return service.deactivate(code);
    }

    @GetMapping("/{code}/eligibility")
    public EligibilityResponse eligibility(@PathVariable String code){
        return service.eligibility(code);
    }
}
