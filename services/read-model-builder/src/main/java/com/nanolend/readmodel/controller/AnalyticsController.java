package com.nanolend.readmodel.controller;

import com.nanolend.readmodel.dto.Customer360DTO;
import com.nanolend.readmodel.dto.DailyStatsDTO;
import com.nanolend.readmodel.dto.LoanEventDTO;
import com.nanolend.readmodel.dto.LoanSummaryDTO;
import com.nanolend.readmodel.dto.SummaryStatsDTO;
import com.nanolend.readmodel.repository.AnalyticsRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    private final AnalyticsRepository analyticsRepository;

    @GetMapping("/loans")
    public ResponseEntity<List<LoanSummaryDTO>> getLoans(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String customerNumber) {

        log.debug("Fetching loans with filters: status={}, customerNumber={}", status, customerNumber);

        List<LoanSummaryDTO> loans;

        if (status != null && customerNumber != null) {
            loans = analyticsRepository.findLoansByStatusAndCustomer(status, customerNumber);
        } else if (status != null) {
            loans = analyticsRepository.findLoansByStatus(status);
        } else if (customerNumber != null) {
            loans = analyticsRepository.findLoansByCustomer(customerNumber);
        } else {
            loans = analyticsRepository.findAllLoans();
        }

        return ResponseEntity.ok(loans);
    }

    @GetMapping("/loans/{loanId}")
    public ResponseEntity<LoanSummaryDTO> getLoanById(@PathVariable Long loanId) {
        log.debug("Fetching loan detail for loanId={}", loanId);

        return analyticsRepository.findLoanById(loanId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/loans/{loanId}/events")
    public ResponseEntity<List<LoanEventDTO>> getLoanEvents(@PathVariable Long loanId) {
        log.debug("Fetching event timeline for loanId={}", loanId);
        List<LoanEventDTO> events = analyticsRepository.findEventsByLoanId(loanId);
        return ResponseEntity.ok(events);
    }

    @GetMapping("/stats/daily")
    public ResponseEntity<List<DailyStatsDTO>> getDailyStats(
            @RequestParam(defaultValue = "30") int days) {

        log.debug("Fetching daily stats for last {} days", days);

        List<DailyStatsDTO> stats = analyticsRepository.findDailyStats(days);
        return ResponseEntity.ok(stats);
    }

    @GetMapping("/stats/summary")
    public ResponseEntity<SummaryStatsDTO> getSummaryStats() {
        log.debug("Fetching aggregated summary stats");

        SummaryStatsDTO summary = analyticsRepository.getSummaryStats();
        return ResponseEntity.ok(summary);
    }

    @GetMapping("/customers/{customerNumber}")
    public ResponseEntity<Customer360DTO> getCustomer360(
            @PathVariable String customerNumber) {

        log.debug("Fetching customer 360 for customerNumber={}", customerNumber);

        return analyticsRepository.findCustomer360(customerNumber)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/customers")
    public ResponseEntity<List<Customer360DTO>> getAllCustomers() {
        log.debug("Fetching all customers");

        List<Customer360DTO> customers = analyticsRepository.findAllCustomers();
        return ResponseEntity.ok(customers);
    }
}
