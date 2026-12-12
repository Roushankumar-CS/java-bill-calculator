package com.example.billcalculator.web;

import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Maps validation and malformed-JSON errors on the API to clean HTTP 400 responses.
 */
@RestControllerAdvice(assignableTypes = {BillApiController.class, ToolkitApiController.class, MeterApiController.class})
public class ApiExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        if (message.isBlank()) {
            message = "Invalid input.";
        }
        return ResponseEntity.badRequest().body(errorBody(message));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleUnreadableJson() {
        return ResponseEntity.badRequest()
                .body(errorBody("Invalid JSON payload. Send {\"units\": 250} with a whole number from 0 to 100000."));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalArgument(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(errorBody(ex.getMessage()));
    }

    private static Map<String, Object> errorBody(String message) {
        return Map.of(
                "status", HttpStatus.BAD_REQUEST.value(),
                "error", message);
    }
}
