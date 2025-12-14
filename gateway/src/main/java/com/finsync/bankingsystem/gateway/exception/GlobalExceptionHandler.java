package com.finsync.bankingsystem.gateway.exception;

import com.finsync.bankingsystem.gateway.dto.common.ApiError;
import com.finsync.bankingsystem.gateway.dto.common.ErrorResponse;
import com.finsync.bankingsystem.gateway.dto.common.MetaData;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Global exception handler for all API controllers.
 * Converts exceptions into standardized ErrorResponse format.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

        /**
         * Handle RuntimeException that wraps ApiException enums.
         * Note: BusinessException has been eliminated.
         */
        @ExceptionHandler(RuntimeException.class)
        public ResponseEntity<ErrorResponse> handleRuntimeException(
                        RuntimeException ex, WebRequest request) {

                String requestId = extractRequestId(request);

                // Handle Generic Wrapper
                if (ex instanceof ApiException.Wrapper wrapper) {
                        ApiException apiException = wrapper.getApiException();
                        log.error("API exception: {} - {}", apiException.getStatus(), ex.getMessage(), ex);

                        ApiError apiError = ApiError.builder()
                                        .code(apiException.getCode())
                                        .status(apiException.getStatus())
                                        .message(ex.getMessage())
                                        .retryable(apiException.isRetryable())
                                        .supportContact("support@finsync.com")
                                        .build();

                        MetaData metadata = MetaData.builder()
                                        .requestId(requestId)
                                        .build();

                        ErrorResponse errorResponse = ErrorResponse.builder()
                                        .error(apiError)
                                        .metadata(metadata)
                                        .build();

                        return ResponseEntity
                                        .status(apiException.getHttpStatus())
                                        .body(errorResponse);
                }

                // Check if RuntimeException wraps an ApiException (Legacy support)
                if (ex.getCause() instanceof ApiException apiException) {
                        log.error("API exception: {} - {}", apiException.getStatus(), ex.getMessage(), ex);

                        ApiError apiError = ApiError.builder()
                                        .code(apiException.getCode())
                                        .status(apiException.getStatus())
                                        .message(ex.getMessage())
                                        .retryable(apiException.isRetryable())
                                        .supportContact("support@finsync.com")
                                        .build();

                        MetaData metadata = MetaData.builder()
                                        .requestId(requestId)
                                        .build();

                        ErrorResponse errorResponse = ErrorResponse.builder()
                                        .error(apiError)
                                        .metadata(metadata)
                                        .build();

                        return ResponseEntity
                                        .status(apiException.getHttpStatus())
                                        .body(errorResponse);
                }
                // Generic runtime exception
                log.error("Runtime exception: ", ex);

                ApiError apiError = ApiError.builder()
                                .code(HttpStatus.INTERNAL_SERVER_ERROR.value())
                                .status("RUNTIME_ERROR")
                                .message(ex.getMessage() != null ? ex.getMessage() : "An error occurred")
                                .retryable(true)
                                .supportContact("support@finsync.com")
                                .build();

                MetaData metadata = MetaData.builder()
                                .requestId(requestId)
                                .build();

                ErrorResponse errorResponse = ErrorResponse.builder()
                                .error(apiError)
                                .metadata(metadata)
                                .build();

                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }

        /**
         * Handle validation errors (Bean Validation).
         */
        @ExceptionHandler(MethodArgumentNotValidException.class)
        public ResponseEntity<ErrorResponse> handleValidationException(
                        MethodArgumentNotValidException ex, WebRequest request) {

                String requestId = extractRequestId(request);

                Map<String, Object> fieldErrors = new HashMap<>();
                ex.getBindingResult().getAllErrors().forEach(error -> {
                        String fieldName = ((FieldError) error).getField();
                        String errorMessage = error.getDefaultMessage();
                        fieldErrors.put(fieldName, errorMessage);
                });

                log.warn("Validation error: {}", fieldErrors);

                ApiError apiError = ApiError.builder()
                                .code(HttpStatus.BAD_REQUEST.value())
                                .status("VALIDATION_ERROR")
                                .message("Invalid request parameters")
                                .details(fieldErrors)
                                .retryable(false)
                                .supportContact("support@finsync.com")
                                .build();

                MetaData metadata = MetaData.builder()
                                .requestId(requestId)
                                .build();

                ErrorResponse errorResponse = ErrorResponse.builder()
                                .error(apiError)
                                .metadata(metadata)
                                .build();

                return ResponseEntity
                                .status(HttpStatus.BAD_REQUEST)
                                .body(errorResponse);
        }

        /**
         * Handle generic exceptions.
         */
        @ExceptionHandler(Exception.class)
        public ResponseEntity<ErrorResponse> handleGenericException(
                        Exception ex, WebRequest request) {

                String requestId = extractRequestId(request);

                log.error("Unexpected exception: ", ex);

                ApiError apiError = ApiError.builder()
                                .code(HttpStatus.INTERNAL_SERVER_ERROR.value())
                                .status("INTERNAL_ERROR")
                                .message("An unexpected error occurred. Please contact support.")
                                .retryable(true)
                                .supportContact("support@finsync.com")
                                .build();

                MetaData metadata = MetaData.builder()
                                .requestId(requestId)
                                .build();

                ErrorResponse errorResponse = ErrorResponse.builder()
                                .error(apiError)
                                .metadata(metadata)
                                .build();

                return ResponseEntity
                                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                                .body(errorResponse);
        }

        /**
         * Extract or generate request ID from request headers.
         */
        private String extractRequestId(WebRequest request) {
                String requestId = request.getHeader("X-Request-ID");
                return requestId != null ? requestId : UUID.randomUUID().toString();
        }
}
