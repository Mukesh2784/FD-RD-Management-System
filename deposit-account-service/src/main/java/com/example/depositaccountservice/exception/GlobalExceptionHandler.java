package com.example.depositaccountservice.exception;

import com.example.depositaccountservice.client.ProductRateClient.UpstreamException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    public record ApiError(LocalDateTime timestamp,int status,String error,String message,String path) {

    }

    private ResponseEntity<ApiError> response(HttpStatus status,String message,HttpServletRequest req){
        return ResponseEntity.status(status).body(new ApiError(LocalDateTime.now(),status.value(),status.getReasonPhrase(),message,req.getRequestURI()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> badRequestHandler(IllegalArgumentException e,HttpServletRequest req){
        return response(HttpStatus.BAD_REQUEST,e.getMessage(),req);
    }

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ApiError> notFoundHandler(NotFoundException e,HttpServletRequest req){
        return response(HttpStatus.NOT_FOUND,e.getMessage(),req);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> invalidHandler(MethodArgumentNotValidException e,HttpServletRequest req){
        String msg=e.getBindingResult().getFieldErrors().stream().map(x->x.getField()+": "+x.getDefaultMessage()).collect(Collectors.joining(", "));
        return response(HttpStatus.BAD_REQUEST,msg,req);
    }

    @ExceptionHandler(UpstreamException.class)
    public ResponseEntity<ApiError> upstreamHandler(UpstreamException e,HttpServletRequest req){
            HttpStatus status = e.getStatus() == 404 ? HttpStatus.NOT_FOUND :
                    e.getStatus() == 401 || e.getStatus() == 403 ? HttpStatus.BAD_GATEWAY :
                    e.getStatus() == 400 ? HttpStatus.BAD_REQUEST : HttpStatus.SERVICE_UNAVAILABLE;
        return response(status,e.getMessage(),req);
    }
}
