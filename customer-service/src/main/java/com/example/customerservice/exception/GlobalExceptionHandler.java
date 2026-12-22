package com.example.customerservice.exception;

import com.example.customerservice.service.CustomerService.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    public record ApiError(LocalDateTime timestamp,int status,String error,String message,String path) {

    }

    private ResponseEntity<ApiError> error(HttpStatus status,String message,HttpServletRequest req){
        return ResponseEntity.status(status).body(new ApiError(LocalDateTime.now(),status.value(),status.getReasonPhrase(),message,req.getRequestURI()));
    }

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ApiError> notFound(NotFoundException e,HttpServletRequest req){
        return error(HttpStatus.NOT_FOUND,e.getMessage(),req);
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ApiError> conflict(ConflictException e,HttpServletRequest req){
        return error(HttpStatus.CONFLICT,e.getMessage(),req);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> unique(DataIntegrityViolationException e,HttpServletRequest req){
        return error(HttpStatus.CONFLICT,"Customer code, email, or mobile already exists",req);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> invalid(IllegalArgumentException e,HttpServletRequest req){
        return error(HttpStatus.BAD_REQUEST,e.getMessage(),req);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> validation(MethodArgumentNotValidException e,HttpServletRequest req){
        String msg=e.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(f->f.getField()+": "+f.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return error(HttpStatus.BAD_REQUEST,msg,req);
    }
}
