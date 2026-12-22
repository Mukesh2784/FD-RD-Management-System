package com.example.transactionpaymentservice.exception;

import com.example.transactionpaymentservice.service.TransactionService.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {
    public record ApiError(LocalDateTime timestamp, int status, String error, String message, String path) {
    }

    private ResponseEntity<ApiError> error(HttpStatus status, String msg, HttpServletRequest r) {
        return ResponseEntity.status(status).body(new ApiError(LocalDateTime.now(), status.value(), status.getReasonPhrase(), msg, r.getRequestURI()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ApiError> bad(IllegalArgumentException e, HttpServletRequest r) {
        return error(HttpStatus.BAD_REQUEST, e.getMessage(), r);
    }

    @ExceptionHandler(NotFoundException.class)
    ResponseEntity<ApiError> missing(NotFoundException e, HttpServletRequest r) {
        return error(HttpStatus.NOT_FOUND, e.getMessage(), r);
    }

    @ExceptionHandler({ConflictException.class, DataIntegrityViolationException.class})
    ResponseEntity<ApiError> conflict(Exception e, HttpServletRequest r) {
        return error(HttpStatus.CONFLICT, "Duplicate or conflicting transaction", r);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> invalid(MethodArgumentNotValidException e, HttpServletRequest r) {
        String msg = e.getBindingResult().getFieldErrors().stream().map(f -> f.getField() + ": " + f.getDefaultMessage()).collect(Collectors.joining(", "));
        return error(HttpStatus.BAD_REQUEST, msg, r);
    }

    @ExceptionHandler(UpstreamException.class)
    ResponseEntity<ApiError> upstream(UpstreamException e, HttpServletRequest r) {
        HttpStatus status = e.status() == 404 ? HttpStatus.NOT_FOUND : e.status() == 401 || e.status() == 403 ? HttpStatus.BAD_GATEWAY : HttpStatus.SERVICE_UNAVAILABLE;
        return error(status, e.getMessage(), r);
    }
}
