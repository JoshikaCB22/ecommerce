package com.ecommerce.common.filter;

import com.ecommerce.common.dto.ErrorResponse;
import com.ecommerce.common.dto.ErrorResponse.ErrorDetail;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Enforces a 1 MB maximum request body size and returns 413 with JSON error envelope on violation.
 * Requirement 10.4: Enforce 1 MB request body size limit and return 413 on violation.
 *
 * Note: This filter works in concert with application.properties settings
 * (spring.servlet.multipart.max-request-size and server.tomcat.max-http-form-post-size).
 * It handles the case where Tomcat/Jackson throws a size-exceeded exception during body parsing.
 */
@Component
public class RequestSizeLimitFilter extends OncePerRequestFilter {

    private static final Logger logger = LoggerFactory.getLogger(RequestSizeLimitFilter.class);
    private static final long MAX_CONTENT_LENGTH = 1024 * 1024; // 1 MB

    private final ObjectMapper objectMapper;

    public RequestSizeLimitFilter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        long contentLength = request.getContentLengthLong();
        if (contentLength > MAX_CONTENT_LENGTH) {
            logger.warn("Request body size {} bytes exceeds 1 MB limit", contentLength);
            sendPayloadTooLargeResponse(response);
            return;
        }

        try {
            filterChain.doFilter(request, response);
        } catch (Exception ex) {
            // Catch cases where Tomcat aborts with a size-exceeded exception mid-stream
            if (isPayloadTooLargeException(ex)) {
                logger.warn("Request body exceeded size limit during processing");
                sendPayloadTooLargeResponse(response);
            } else {
                throw ex;
            }
        }
    }

    private boolean isPayloadTooLargeException(Throwable ex) {
        if (ex == null) return false;
        String msg = ex.getMessage();
        if (msg != null && (msg.contains("exceeds the maximum") || msg.contains("maxRequestSize")
                || msg.contains("content length") || msg.contains("too large"))) {
            return true;
        }
        return isPayloadTooLargeException(ex.getCause());
    }

    private void sendPayloadTooLargeResponse(HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.PAYLOAD_TOO_LARGE.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        ErrorDetail errorDetail = new ErrorDetail("PAYLOAD_TOO_LARGE", "Request body exceeds the 1 MB limit.");
        objectMapper.writeValue(response.getWriter(), new ErrorResponse(errorDetail));
    }
}
