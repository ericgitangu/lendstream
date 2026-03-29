package com.nanolend.readmodel.projection;

import com.nanolend.readmodel.domain.EventType;
import com.nanolend.readmodel.domain.LoanEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class Customer360Projection {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public void handle(LoanEvent event) {
        if (event.getCustomerNumber() == null) {
            log.warn("Skipping Customer360 update — event has no customerNumber: {}", event.getId());
            return;
        }

        switch (event.getEventType()) {
            case EventType.LOAN_CREATED -> handleLoanCreated(event);
            case EventType.LOAN_TOPUP_CREATED -> handleLoanCreated(event);
            case EventType.LOAN_APPROVED -> handleLoanApproved(event);
            case EventType.LOAN_REJECTED -> handleLoanRejected(event);
            case EventType.LOAN_COMPLETED -> handleLoanCompleted(event);
            case EventType.LOAN_SCORED -> handleLoanScored(event);
            case EventType.LOAN_REPAYMENT -> handleRepayment(event);
            default -> log.debug("Customer360Projection ignoring event type: {}", event.getEventType());
        }
    }

    private void handleLoanCreated(LoanEvent event) {
        log.info("Customer360: new loan for customer={}", event.getCustomerNumber());

        BigDecimal amount = event.getAmount() != null ? event.getAmount() : BigDecimal.ZERO;
        Timestamp ts = toTimestamp(event.getTimestamp());

        jdbcTemplate.update("""
                INSERT INTO customer_360
                    (customer_number, customer_name, total_loans, active_loans, total_borrowed, total_repaid, avg_score, last_loan_date, last_score)
                VALUES (?, ?, 1, 1, ?, 0, COALESCE(?, 0), ?, ?)
                ON CONFLICT (customer_number) DO UPDATE SET
                    customer_name = COALESCE(EXCLUDED.customer_name, customer_360.customer_name),
                    total_loans = customer_360.total_loans + 1,
                    active_loans = customer_360.active_loans + 1,
                    total_borrowed = customer_360.total_borrowed + ?,
                    last_loan_date = ?,
                    last_score = COALESCE(?, customer_360.last_score)
                """,
                event.getCustomerNumber(),
                event.getCustomerName(),
                amount,
                event.getScore() != null ? event.getScore().doubleValue() : null,
                ts,
                event.getScore(),
                // ON CONFLICT values
                amount,
                ts,
                event.getScore());
    }

    private void handleLoanApproved(LoanEvent event) {
        log.info("Customer360: loan approved for customer={}", event.getCustomerNumber());
        appendCreditEvolution(event, "APPROVED");
    }

    private void handleLoanRejected(LoanEvent event) {
        log.info("Customer360: loan rejected for customer={}", event.getCustomerNumber());

        // Rejected loans are no longer active
        jdbcTemplate.update("""
                UPDATE customer_360
                SET active_loans = GREATEST(active_loans - 1, 0)
                WHERE customer_number = ?
                """,
                event.getCustomerNumber());

        appendCreditEvolution(event, "REJECTED");
    }

    private void handleLoanCompleted(LoanEvent event) {
        log.info("Customer360: loan completed for customer={}", event.getCustomerNumber());

        BigDecimal repaidAmount = event.getAmount() != null ? event.getAmount() : BigDecimal.ZERO;

        jdbcTemplate.update("""
                UPDATE customer_360
                SET active_loans = GREATEST(active_loans - 1, 0),
                    total_repaid = total_repaid + ?
                WHERE customer_number = ?
                """,
                repaidAmount,
                event.getCustomerNumber());

        appendCreditEvolution(event, "COMPLETED");
    }

    private void handleLoanScored(LoanEvent event) {
        if (event.getScore() == null) return;

        log.info("Customer360: score updated for customer={}, score={}",
                event.getCustomerNumber(), event.getScore());

        jdbcTemplate.update("""
                UPDATE customer_360
                SET last_score = ?,
                    avg_score = CASE
                        WHEN avg_score IS NULL OR avg_score = 0 THEN ?
                        ELSE (avg_score + ?) / 2.0
                    END
                WHERE customer_number = ?
                """,
                event.getScore(),
                event.getScore().doubleValue(),
                event.getScore().doubleValue(),
                event.getCustomerNumber());

        appendCreditEvolution(event, "SCORED");
    }

    private void handleRepayment(LoanEvent event) {
        BigDecimal repaidAmount = event.getAmount() != null ? event.getAmount() : BigDecimal.ZERO;

        log.info("Customer360: repayment for customer={}, amount={}",
                event.getCustomerNumber(), repaidAmount);

        jdbcTemplate.update("""
                UPDATE customer_360
                SET total_repaid = total_repaid + ?
                WHERE customer_number = ?
                """,
                repaidAmount,
                event.getCustomerNumber());
    }

    private void appendCreditEvolution(LoanEvent event, String action) {
        try {
            Map<String, Object> entry = new HashMap<>();
            entry.put("loanId", event.getLoanId());
            entry.put("action", action);
            entry.put("score", event.getScore());
            entry.put("amount", event.getAmount());
            entry.put("timestamp", event.getTimestamp() != null ? event.getTimestamp().toString() : Instant.now().toString());

            String entryJson = objectMapper.writeValueAsString(entry);

            jdbcTemplate.update("""
                    UPDATE customer_360
                    SET credit_evolution = COALESCE(credit_evolution, '[]'::jsonb) || ?::jsonb
                    WHERE customer_number = ?
                    """,
                    entryJson,
                    event.getCustomerNumber());

        } catch (Exception e) {
            log.error("Failed to append credit evolution for customer {}: {}",
                    event.getCustomerNumber(), e.getMessage());
        }
    }

    private static Timestamp toTimestamp(Instant instant) {
        return instant != null ? Timestamp.from(instant) : Timestamp.from(Instant.now());
    }
}
