package com.example.productrateservice.exception;

public class RateVersionNotFoundException extends RuntimeException {

    public RateVersionNotFoundException(String message) {
        super(message);
    }
}
