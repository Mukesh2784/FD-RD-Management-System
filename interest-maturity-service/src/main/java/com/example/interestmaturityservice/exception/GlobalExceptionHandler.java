package com.example.interestmaturityservice.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@RestControllerAdvice
public class GlobalExceptionHandler {

    public record ApiError(LocalDateTime timestamp, int status, String error, String message, String path) {
    }

    private ResponseEntity<ApiError> error(HttpStatus status, String msg, HttpServletRequest httpServletRequest) {
        return ResponseEntity.status(status)
                .body(new ApiError(LocalDateTime.now(), status.value(), status.getReasonPhrase(), msg, httpServletRequest.getRequestURI()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ApiError> bad(IllegalArgumentException e, HttpServletRequest httpServletRequest) {
        return error(HttpStatus.BAD_REQUEST, e.getMessage(), httpServletRequest);
    }

    @ExceptionHandler(UpstreamException.class)
    ResponseEntity<ApiError> upstream(UpstreamException e, HttpServletRequest httpServletRequest) {
        HttpStatus status = e.status() == 404 ? HttpStatus.NOT_FOUND : e.status() == 401 || e.status() == 403 ? HttpStatus.BAD_GATEWAY : HttpStatus.SERVICE_UNAVAILABLE;
        return error(status, e.getMessage(), httpServletRequest);
    }
}
