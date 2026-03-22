package com.nanolend.loan.controller;

import com.nanolend.loan.dto.*;
import com.nanolend.loan.entity.LoanStatus;
import com.nanolend.loan.service.LoanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/loans")
@RequiredArgsConstructor
@Tag(name = "Loans", description = "Loan management endpoints")
public class LoanController {

    private final LoanService loanService;

    @PostMapping
    @Operation(summary = "Create a new loan application")
    public ResponseEntity<LoanDTO> createLoan(@Valid @RequestBody CreateLoanRequest request) {
        log.info("POST /api/v1/loans - customer: {}, amount: {}", request.getCustomerNumber(), request.getAmount());
        LoanDTO loan = loanService.createLoan(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(loan);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get loan by ID")
    public ResponseEntity<LoanDTO> getLoan(@PathVariable Long id) {
        log.info("GET /api/v1/loans/{}", id);
        LoanDTO loan = loanService.getLoan(id);
        return ResponseEntity.ok(loan);
    }

    @GetMapping
    @Operation(summary = "Get loans by customer number")
    public ResponseEntity<List<LoanDTO>> getLoansByCustomer(@RequestParam String customerNumber) {
        log.info("GET /api/v1/loans?customerNumber={}", customerNumber);
        List<LoanDTO> loans = loanService.getLoansByCustomer(customerNumber);
        return ResponseEntity.ok(loans);
    }

    @PostMapping("/{id}/repayments")
    @Operation(summary = "Make a repayment on a loan")
    public ResponseEntity<RepaymentResponse> makeRepayment(@PathVariable Long id,
                                                            @Valid @RequestBody RepaymentRequest request) {
        log.info("POST /api/v1/loans/{}/repayments - amount: {}", id, request.getAmount());
        RepaymentResponse response = loanService.makeRepayment(id, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}/repayments")
    @Operation(summary = "Get repayment history for a loan")
    public ResponseEntity<List<RepaymentResponse>> getRepayments(@PathVariable Long id) {
        log.info("GET /api/v1/loans/{}/repayments", id);
        List<RepaymentResponse> repayments = loanService.getRepayments(id);
        return ResponseEntity.ok(repayments);
    }

    @GetMapping("/topup/eligibility")
    @Operation(summary = "Check top-up loan eligibility for a customer")
    public ResponseEntity<TopUpEligibilityResponse> checkTopUpEligibility(@RequestParam String customerNumber) {
        log.info("GET /api/v1/loans/topup/eligibility?customerNumber={}", customerNumber);
        TopUpEligibilityResponse response = loanService.checkTopUpEligibility(customerNumber);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/topup")
    @Operation(summary = "Create a top-up loan")
    public ResponseEntity<LoanDTO> createTopUpLoan(@Valid @RequestBody TopUpLoanRequest request) {
        log.info("POST /api/v1/loans/topup - customer: {}, amount: {}", request.getCustomerNumber(), request.getAmount());
        LoanDTO loan = loanService.createTopUpLoan(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(loan);
    }

    @PutMapping("/{id}/status")
    @Operation(summary = "Update loan status")
    public ResponseEntity<LoanDTO> updateLoanStatus(@PathVariable Long id,
                                                     @RequestBody Map<String, String> body) {
        String statusStr = body.get("status");
        log.info("PUT /api/v1/loans/{}/status - status: {}", id, statusStr);
        LoanStatus status = LoanStatus.valueOf(statusStr.toUpperCase());
        LoanDTO loan = loanService.updateLoanStatus(id, status);
        return ResponseEntity.ok(loan);
    }
}
