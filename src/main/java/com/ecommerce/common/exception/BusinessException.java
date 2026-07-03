package com.ecommerce.common.exception;

import com.ecommerce.common.dto.ErrorResponse.FieldError;
import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.util.ArrayList;
import java.util.List;

/**
 * Custom exception for business logic errors.
 */
@Getter
public class BusinessException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final List<FieldError> details;

    public BusinessException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
        this.details = new ArrayList<>();
    }

    public BusinessException(HttpStatus status, String code, String message, List<FieldError> details) {
        super(message);
        this.status = status;
        this.code = code;
        this.details = details != null ? details : new ArrayList<>();
    }
}
