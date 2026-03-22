package com.nanolend.loan.exception;

import com.nanolend.loan.dto.ErrorResponse;
import jakarta.persistence.EntityNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import java.util.stream.Collectors;

@Slf4j
@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(LoanRejectedException.class)
    public ResponseEntity<ErrorResponse> handleLoanRejected(LoanRejectedException ex) {
        log.warn("Loan rejected: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(ErrorResponse.of(ex.getMessage(), "LOAN_REJECTED"));
    }

    @ExceptionHandler(ActiveLoanExistsException.class)
    public ResponseEntity<ErrorResponse> handleActiveLoanExists(ActiveLoanExistsException ex) {
        log.warn("Active loan exists: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ErrorResponse.of(ex.getMessage(), "ACTIVE_LOAN_EXISTS"));
    }

    @ExceptionHandler(CustomerNotSubscribedException.class)
    public ResponseEntity<ErrorResponse> handleCustomerNotSubscribed(CustomerNotSubscribedException ex) {
        log.warn("Customer not subscribed: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(ErrorResponse.of(ex.getMessage(), "CUSTOMER_NOT_SUBSCRIBED"));
    }

    @ExceptionHandler(LoanNotRepayableException.class)
    public ResponseEntity<ErrorResponse> handleLoanNotRepayable(LoanNotRepayableException ex) {
        log.warn("Loan not repayable: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(ErrorResponse.of(ex.getMessage(), "LOAN_NOT_REPAYABLE"));
    }

    @ExceptionHandler(TopUpNotEligibleException.class)
    public ResponseEntity<ErrorResponse> handleTopUpNotEligible(TopUpNotEligibleException ex) {
        log.warn("Top-up not eligible: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(ErrorResponse.of(ex.getMessage(), "TOPUP_NOT_ELIGIBLE"));
    }

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleEntityNotFound(EntityNotFoundException ex) {
        log.warn("Entity not found: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ErrorResponse.of(ex.getMessage(), "NOT_FOUND"));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        String errors = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage())
                .collect(Collectors.joining(", "));
        log.warn("Validation error: {}", errors);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ErrorResponse.of(errors, "VALIDATION_ERROR"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneral(Exception ex) {
        log.error("Unexpected error", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ErrorResponse.of("An unexpected error occurred", "INTERNAL_ERROR"));
    }
}
