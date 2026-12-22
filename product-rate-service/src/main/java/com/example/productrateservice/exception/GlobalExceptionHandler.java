package com.example.productrateservice.exception;

import com.example.productrateservice.dto.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(DuplicateProductException.class)
    public ResponseEntity<ApiErrorResponse> productCodeHandler(DuplicateProductException exception, HttpServletRequest httpServletRequest){
        ApiErrorResponse apiErrorResponse =  buildApiErrorResponse(HttpStatus.CONFLICT, exception.getMessage(), httpServletRequest.getRequestURI());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(apiErrorResponse);
    }


    @ExceptionHandler(ProductNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> productNotFoundHandler(ProductNotFoundException exception, HttpServletRequest httpServletRequest){
        ApiErrorResponse apiErrorResponse =  buildApiErrorResponse(HttpStatus.NOT_FOUND, exception.getMessage(), httpServletRequest.getRequestURI());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(apiErrorResponse);
    }


    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorResponse> illegalArgumentHandler(IllegalArgumentException exception, HttpServletRequest httpServletRequest){
        ApiErrorResponse apiErrorResponse =  buildApiErrorResponse(HttpStatus.BAD_REQUEST, exception.getMessage(), httpServletRequest.getRequestURI());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(apiErrorResponse);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidationException(MethodArgumentNotValidException exception, HttpServletRequest httpServletRequest){

        String errorMessage = exception
                .getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining(", "));

        ApiErrorResponse apiErrorResponse = buildApiErrorResponse(HttpStatus.BAD_REQUEST, errorMessage, httpServletRequest.getRequestURI());

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(apiErrorResponse);
    }

    @ExceptionHandler(RateVersionNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> rateVersionNotFoundHandler(RateVersionNotFoundException exception, HttpServletRequest request) {
        ApiErrorResponse response = buildApiErrorResponse(HttpStatus.NOT_FOUND, exception.getMessage(), request.getRequestURI());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ApiErrorResponse> handleBadCredentials(BadCredentialsException exception, HttpServletRequest request) {
        ApiErrorResponse response = buildApiErrorResponse(HttpStatus.UNAUTHORIZED, "Invalid username or password", request.getRequestURI());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
    }

    @ExceptionHandler(ApplicableRateNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleApplicableRateNotFound(ApplicableRateNotFoundException exception, HttpServletRequest request) {
        ApiErrorResponse response = buildApiErrorResponse(HttpStatus.NOT_FOUND, exception.getMessage(), request.getRequestURI());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    @ExceptionHandler(AmbiguousRateException.class)
    public ResponseEntity<ApiErrorResponse> handleAmbiguousRate(AmbiguousRateException exception, HttpServletRequest request) {
        ApiErrorResponse response = buildApiErrorResponse(HttpStatus.CONFLICT, exception.getMessage(), request.getRequestURI());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    private ApiErrorResponse buildApiErrorResponse(HttpStatus status, String message, String path){
        ApiErrorResponse apiErrorResponse = new ApiErrorResponse();
        apiErrorResponse.setTimestamp(LocalDateTime.now());
        apiErrorResponse.setStatus(status.value());
        apiErrorResponse.setError(status.getReasonPhrase());
        apiErrorResponse.setMessage(message);
        apiErrorResponse.setPath(path);
        return apiErrorResponse;
    }


}
