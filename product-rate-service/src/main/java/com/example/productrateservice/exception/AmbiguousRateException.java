package com.example.productrateservice.exception;

public class AmbiguousRateException extends RuntimeException {

    public AmbiguousRateException(String message) {
        super(message);
    }
}
