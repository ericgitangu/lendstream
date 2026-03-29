package com.nanolend.readmodel.projection;

import com.nanolend.readmodel.domain.EventType;
import com.nanolend.readmodel.domain.LoanEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;

@Slf4j
@Component
@RequiredArgsConstructor
public class DailyStatsProjection {

    private final JdbcTemplate jdbcTemplate;

    public void handle(LoanEvent event) {
        LocalDate today = LocalDate.now();
        String market = "KE";

        switch (event.getEventType()) {
            case EventType.LOAN_CREATED, EventType.LOAN_TOPUP_CREATED -> {
                log.info("Updating daily stats for new loan on {}", today);
                upsertDailyStats(today, market, 1, 0, 0,
                        event.getAmount() != null ? event.getAmount() : BigDecimal.ZERO,
                        event.getScore());
            }
            case EventType.LOAN_APPROVED -> {
                log.info("Updating daily stats for approved loan on {}", today);
                upsertDailyStats(today, market, 0, 1, 0, BigDecimal.ZERO, event.getScore());
            }
            case EventType.LOAN_REJECTED -> {
                log.info("Updating daily stats for rejected loan on {}", today);
                upsertDailyStats(today, market, 0, 0, 1, BigDecimal.ZERO, event.getScore());
            }
            default -> log.debug("DailyStatsProjection ignoring event type: {}", event.getEventType());
        }
    }

    private void upsertDailyStats(LocalDate date, String market,
                                   int newLoans, int approved, int rejected,
                                   BigDecimal amount, Integer score) {
        jdbcTemplate.update("""
                INSERT INTO daily_stats (stat_date, market, total_loans, approved_loans, rejected_loans, total_amount, avg_score, approval_rate)
                VALUES (?, ?, ?, ?, ?, ?, COALESCE(?, 0), 0.0)
                ON CONFLICT (stat_date, market) DO UPDATE SET
                    total_loans = daily_stats.total_loans + ?,
                    approved_loans = daily_stats.approved_loans + ?,
                    rejected_loans = daily_stats.rejected_loans + ?,
                    total_amount = daily_stats.total_amount + ?,
                    avg_score = CASE
                        WHEN ? IS NOT NULL AND ? > 0
                            THEN (daily_stats.avg_score * daily_stats.total_loans + ?) / (daily_stats.total_loans + ?)
                            ELSE daily_stats.avg_score
                        END,
                    approval_rate = CASE
                        WHEN (daily_stats.total_loans + ?) > 0
                            THEN CAST((daily_stats.approved_loans + ?) AS DOUBLE PRECISION) / (daily_stats.total_loans + ?)
                            ELSE 0.0
                        END
                """,
                // INSERT values
                date, market, newLoans, approved, rejected, amount,
                score != null ? score.doubleValue() : null,
                // ON CONFLICT SET values
                newLoans,           // total_loans increment
                approved,           // approved_loans increment
                rejected,           // rejected_loans increment
                amount,             // total_amount increment
                score, score, score, newLoans,  // avg_score calculation
                newLoans, approved, newLoans    // approval_rate calculation
        );
    }
}
