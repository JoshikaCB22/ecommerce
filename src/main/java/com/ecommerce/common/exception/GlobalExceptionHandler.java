package com.ecommerce.common.exception;

import com.ecommerce.common.dto.ErrorResponse;
import com.ecommerce.common.dto.ErrorResponse.ErrorDetail;
import com.ecommerce.common.dto.ErrorResponse.FieldError;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.web.servlet.NoHandlerFoundException;

/**
 * Global exception handler enforcing consistent JSON error envelope.
 * Requirements 10.1, 10.2, 10.3, 10.4: Standard error responses, no stack traces, 413 on size limit.
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * Handle 404 No Handler Found.
     */
    @ExceptionHandler(NoHandlerFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoHandlerFound(NoHandlerFoundException ex) {
        ErrorDetail errorDetail = new ErrorDetail("NOT_FOUND", "The requested resource was not found.");
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorResponse(errorDetail));
    }

    /**
     * Handle validation errors (400 Bad Request with field details).
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationException(MethodArgumentNotValidException ex) {
        BindingResult bindingResult = ex.getBindingResult();
        List<FieldError> fieldErrors = bindingResult.getFieldErrors().stream()
                .map(error -> new FieldError(error.getField(), error.getDefaultMessage()))
                .collect(Collectors.toList());

        ErrorDetail errorDetail = new ErrorDetail("VALIDATION_ERROR", "Request validation failed.", fieldErrors);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ErrorResponse(errorDetail));
    }

    /**
     * Handle custom business logic exceptions.
     */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusinessException(BusinessException ex) {
        ErrorDetail errorDetail = new ErrorDetail(ex.getCode(), ex.getMessage(), ex.getDetails());
        return ResponseEntity.status(ex.getStatus()).body(new ErrorResponse(errorDetail));
    }

    /**
     * Handle authentication errors (401 Unauthorized).
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthenticationException(AuthenticationException ex) {
        ErrorDetail errorDetail = new ErrorDetail("UNAUTHORIZED", "Authentication failed.");
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ErrorResponse(errorDetail));
    }

    /**
     * Handle authorization errors (403 Forbidden).
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDeniedException(AccessDeniedException ex) {
        ErrorDetail errorDetail = new ErrorDetail("FORBIDDEN", "Insufficient permissions.");
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new ErrorResponse(errorDetail));
    }

    /**
     * Handle payload too large (413).
     * Requirement 10.4: Enforce 1 MB request body size limit and return 413 on violation.
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException ex) {
        ErrorDetail errorDetail = new ErrorDetail("PAYLOAD_TOO_LARGE", "Request body exceeds the 1 MB limit.");
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(new ErrorResponse(errorDetail));
    }

    /**
     * Catch-all handler for unhandled exceptions (500 Internal Server Error).
     * Requirement 10.3: No stack traces exposed to the client.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGenericException(Exception ex) {
        logger.error("Unhandled exception caught:", ex);
        ErrorDetail errorDetail = new ErrorDetail("INTERNAL_SERVER_ERROR", "An unexpected error occurred.");
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(new ErrorResponse(errorDetail));
    }
}
