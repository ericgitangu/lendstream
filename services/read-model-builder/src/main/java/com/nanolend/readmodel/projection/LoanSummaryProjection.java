package com.nanolend.readmodel.projection;

import com.nanolend.readmodel.domain.EventType;
import com.nanolend.readmodel.domain.LoanEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.Instant;

@Slf4j
@Component
@RequiredArgsConstructor
public class LoanSummaryProjection {

    private final JdbcTemplate jdbcTemplate;

    public void handle(LoanEvent event) {
        switch (event.getEventType()) {
            case EventType.LOAN_CREATED -> insertLoan(event);
            case EventType.LOAN_TOPUP_CREATED -> insertTopupLoan(event);
            case EventType.LOAN_SCORING -> updateStatus(event, "SCORING");
            case EventType.LOAN_SCORED -> updateScored(event);
            case EventType.LOAN_APPROVED -> updateStatus(event, "APPROVED");
            case EventType.LOAN_REJECTED -> updateStatus(event, "REJECTED");
            case EventType.LOAN_COMPLETED -> updateCompleted(event);
            case EventType.LOAN_FAILED -> updateStatus(event, "FAILED");
            case EventType.LOAN_CANCELLED -> updateStatus(event, "CANCELLED");
            case EventType.LOAN_REPAYMENT -> updateRepayment(event);
            default -> log.debug("LoanSummaryProjection ignoring event type: {}", event.getEventType());
        }
    }

    private void insertLoan(LoanEvent event) {
        log.info("Inserting loan summary for loanId={}, customer={}",
                event.getLoanId(), event.getCustomerNumber());

        jdbcTemplate.update("""
                INSERT INTO loan_summary_view
                    (loan_id, customer_number, customer_name, amount, approved_amount, score, interest_rate, due_date, status, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (loan_id) DO UPDATE SET
                    customer_number = EXCLUDED.customer_number,
                    customer_name = EXCLUDED.customer_name,
                    amount = EXCLUDED.amount,
                    approved_amount = EXCLUDED.approved_amount,
                    score = EXCLUDED.score,
                    interest_rate = EXCLUDED.interest_rate,
                    due_date = EXCLUDED.due_date,
                    status = EXCLUDED.status,
                    updated_at = EXCLUDED.updated_at
                """,
                event.getLoanId(),
                event.getCustomerNumber(),
                event.getCustomerName(),
                event.getAmount(),
                event.getApprovedAmount(),
                event.getScore(),
                event.getInterestRate(),
                toNullableTimestamp(event.getDueDate()),
                event.getStatus() != null ? event.getStatus() : "APPLIED",
                toTimestamp(event.getTimestamp()),
                toTimestamp(event.getTimestamp()));
    }

    private void insertTopupLoan(LoanEvent event) {
        log.info("Inserting top-up loan summary for loanId={}, parentLoanId={}, customer={}",
                event.getLoanId(), event.getParentLoanId(), event.getCustomerNumber());

        // Record the top-up loan itself
        jdbcTemplate.update("""
                INSERT INTO loan_summary_view
                    (loan_id, customer_number, customer_name, amount, approved_amount, score, interest_rate, due_date, status, created_at, updated_at, parent_loan_id, loan_type)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'TOPUP')
                ON CONFLICT (loan_id) DO UPDATE SET
                    customer_number = EXCLUDED.customer_number,
                    customer_name = EXCLUDED.customer_name,
                    amount = EXCLUDED.amount,
                    approved_amount = EXCLUDED.approved_amount,
                    score = EXCLUDED.score,
                    interest_rate = EXCLUDED.interest_rate,
                    due_date = EXCLUDED.due_date,
                    status = EXCLUDED.status,
                    updated_at = EXCLUDED.updated_at,
                    parent_loan_id = EXCLUDED.parent_loan_id,
                    loan_type = EXCLUDED.loan_type
                """,
                event.getLoanId(),
                event.getCustomerNumber(),
                event.getCustomerName(),
                event.getAmount(),
                event.getApprovedAmount(),
                event.getScore(),
                event.getInterestRate(),
                toNullableTimestamp(event.getDueDate()),
                event.getStatus() != null ? event.getStatus() : "APPLIED",
                toTimestamp(event.getTimestamp()),
                toTimestamp(event.getTimestamp()),
                event.getParentLoanId());

        // Increase the parent loan's approved_amount by the top-up approved amount
        if (event.getParentLoanId() != null && event.getApprovedAmount() != null) {
            jdbcTemplate.update("""
                    UPDATE loan_summary_view
                    SET approved_amount = COALESCE(approved_amount, 0) + ?,
                        updated_at = ?
                    WHERE loan_id = ?
                    """,
                    event.getApprovedAmount(),
                    toTimestamp(event.getTimestamp()),
                    event.getParentLoanId());
            log.info("Parent loan {} approved_amount increased by {}", event.getParentLoanId(), event.getApprovedAmount());
        }
    }

    private void updateStatus(LoanEvent event, String status) {
        log.info("Updating loan summary status for loanId={} to {}", event.getLoanId(), status);

        jdbcTemplate.update("""
                UPDATE loan_summary_view
                SET status = ?, updated_at = ?
                WHERE loan_id = ?
                """,
                status,
                toTimestamp(event.getTimestamp()),
                event.getLoanId());
    }

    private void updateScored(LoanEvent event) {
        log.info("Updating loan summary with score for loanId={}, score={}, rate={}",
                event.getLoanId(), event.getScore(), event.getInterestRate());

        jdbcTemplate.update("""
                UPDATE loan_summary_view
                SET score = ?, interest_rate = ?, approved_amount = ?, status = ?, updated_at = ?
                WHERE loan_id = ?
                """,
                event.getScore(),
                event.getInterestRate(),
                event.getApprovedAmount(),
                event.getStatus() != null ? event.getStatus() : "PROCESSING",
                toTimestamp(event.getTimestamp()),
                event.getLoanId());
    }

    private void updateCompleted(LoanEvent event) {
        log.info("Marking loan completed for loanId={}", event.getLoanId());

        jdbcTemplate.update("""
                UPDATE loan_summary_view
                SET status = 'COMPLETED', updated_at = ?, completed_at = ?
                WHERE loan_id = ?
                """,
                toTimestamp(event.getTimestamp()),
                toTimestamp(event.getTimestamp()),
                event.getLoanId());
    }

    private void updateRepayment(LoanEvent event) {
        log.info("Updating repayment for loanId={}, totalRepaid={}", event.getLoanId(), event.getTotalRepaid());

        jdbcTemplate.update("""
                UPDATE loan_summary_view
                SET total_repaid = ?, status = ?, updated_at = ?
                WHERE loan_id = ?
                """,
                event.getTotalRepaid(),
                event.getStatus() != null ? event.getStatus() : "APPROVED",
                toTimestamp(event.getTimestamp()),
                event.getLoanId());
    }

    private static Timestamp toTimestamp(Instant instant) {
        return instant != null ? Timestamp.from(instant) : Timestamp.from(Instant.now());
    }

    private static Timestamp toNullableTimestamp(Instant instant) {
        return instant != null ? Timestamp.from(instant) : null;
    }
}
