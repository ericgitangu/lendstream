package com.nanolend.readmodel.projection;

import com.nanolend.readmodel.domain.EventType;
import com.nanolend.readmodel.domain.LoanEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;

@Slf4j
@Component
@RequiredArgsConstructor
public class EventHistoryProjection {

    private final JdbcTemplate jdbcTemplate;

    public void handle(LoanEvent event) {
        String detail = buildDetail(event);
        BigDecimal amount = resolveAmount(event);
        Instant ts = event.getTimestamp() != null ? event.getTimestamp() : Instant.now();

        jdbcTemplate.update("""
                INSERT INTO loan_events (loan_id, event_type, detail, amount, created_at)
                VALUES (?, ?, ?, ?, ?)
                """,
                event.getLoanId(),
                event.getEventType(),
                detail,
                amount,
                Timestamp.from(ts));

        log.debug("Recorded event history: loanId={}, type={}", event.getLoanId(), event.getEventType());

        // For top-up events, also record under the parent loan so it appears in the parent's timeline
        if (EventType.LOAN_TOPUP_CREATED.equals(event.getEventType()) && event.getParentLoanId() != null) {
            String parentDetail = "Top-up of KES " + formatAmount(event.getAmount()) + " approved (Loan #" + event.getLoanId() + ")";
            jdbcTemplate.update("""
                    INSERT INTO loan_events (loan_id, event_type, detail, amount, created_at)
                    VALUES (?, ?, ?, ?, ?)
                    """,
                    event.getParentLoanId(),
                    event.getEventType(),
                    parentDetail,
                    amount,
                    Timestamp.from(ts));
            log.info("Recorded top-up event on parent loan: parentLoanId={}, topUpLoanId={}", event.getParentLoanId(), event.getLoanId());
        }
    }

    private String buildDetail(LoanEvent event) {
        return switch (event.getEventType()) {
            case EventType.LOAN_CREATED ->
                    "Loan application for KES " + formatAmount(event.getAmount());
            case EventType.LOAN_SCORING ->
                    "Credit scoring initiated";
            case EventType.LOAN_SCORED ->
                    "Credit score: " + event.getScore()
                    + (event.getInterestRate() != null ? " · Rate: " + event.getInterestRate() + "%" : "");
            case EventType.LOAN_APPROVED ->
                    "Approved for KES " + formatAmount(event.getApprovedAmount())
                    + (event.getInterestRate() != null ? " at " + event.getInterestRate() + "%" : "");
            case EventType.LOAN_REJECTED ->
                    "Loan rejected" + (event.getScore() != null ? " · Score: " + event.getScore() : "");
            case EventType.LOAN_COMPLETED ->
                    "Loan fully repaid";
            case EventType.LOAN_FAILED ->
                    "Processing failed";
            case EventType.LOAN_CANCELLED ->
                    "Loan cancelled";
            case EventType.LOAN_TOPUP_CREATED ->
                    "Top-up loan of KES " + formatAmount(event.getAmount())
                    + " against Loan #" + event.getParentLoanId();
            case EventType.LOAN_REPAYMENT ->
                    "Payment of KES " + formatAmount(event.getAmount())
                    + (Boolean.TRUE.equals(event.getLate()) ? " (LATE)" : "")
                    + " · Remaining: KES " + formatRemaining(event);
            default -> event.getEventType();
        };
    }

    private BigDecimal resolveAmount(LoanEvent event) {
        if (EventType.LOAN_REPAYMENT.equals(event.getEventType())) {
            return event.getAmount();
        }
        return event.getApprovedAmount() != null ? event.getApprovedAmount() : event.getAmount();
    }

    private String formatAmount(BigDecimal amount) {
        return amount != null ? String.format("%,.0f", amount) : "—";
    }

    private String formatRemaining(LoanEvent event) {
        if (event.getApprovedAmount() != null && event.getTotalRepaid() != null) {
            BigDecimal remaining = event.getApprovedAmount().subtract(event.getTotalRepaid()).max(BigDecimal.ZERO);
            return String.format("%,.0f", remaining);
        }
        return "—";
    }
}
