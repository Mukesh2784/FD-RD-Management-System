package com.example.productrateservice.exception;

public class ApplicableRateNotFoundException extends RuntimeException {

    public ApplicableRateNotFoundException(String message) {
        super(message);
    }
}
