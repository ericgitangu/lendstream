package com.nanolend.readmodel.projection;

import com.nanolend.readmodel.domain.EventType;
import com.nanolend.readmodel.domain.LoanEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class DailyStatsProjectionTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DailyStatsProjection projection;

    @BeforeEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM daily_stats");
    }

    @Test
    void shouldInsertNewDailyStatsOnLoanCreated() {
        LoanEvent event = LoanEvent.builder()
                .id("evt-1")
                .loanId(200L)
                .customerNumber("KE200")
                .eventType(EventType.LOAN_CREATED)
                .amount(new BigDecimal("10000.00"))
                .score(700)
                .timestamp(Instant.now())
                .build();

        projection.handle(event);

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT * FROM daily_stats WHERE stat_date = ? AND market = ?",
                LocalDate.now(), "KE");

        assertThat(((Number) row.get("TOTAL_LOANS")).intValue()).isEqualTo(1);
        assertThat(((BigDecimal) row.get("TOTAL_AMOUNT")).compareTo(new BigDecimal("10000.00"))).isZero();
    }

    @Test
    void shouldIncrementApprovedCount() {
        // First create
        LoanEvent createEvent = LoanEvent.builder()
                .id("evt-1")
                .loanId(201L)
                .customerNumber("KE201")
                .eventType(EventType.LOAN_CREATED)
                .amount(new BigDecimal("5000.00"))
                .score(680)
                .timestamp(Instant.now())
                .build();
        projection.handle(createEvent);

        // Then approve
        LoanEvent approveEvent = LoanEvent.builder()
                .id("evt-2")
                .loanId(201L)
                .customerNumber("KE201")
                .eventType(EventType.LOAN_APPROVED)
                .score(680)
                .timestamp(Instant.now())
                .build();
        projection.handle(approveEvent);

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT * FROM daily_stats WHERE stat_date = ? AND market = ?",
                LocalDate.now(), "KE");

        assertThat(((Number) row.get("TOTAL_LOANS")).intValue()).isEqualTo(1);
        assertThat(((Number) row.get("APPROVED_LOANS")).intValue()).isEqualTo(1);
    }

    @Test
    void shouldIncrementRejectedCount() {
        LoanEvent createEvent = LoanEvent.builder()
                .id("evt-1")
                .loanId(202L)
                .customerNumber("KE202")
                .eventType(EventType.LOAN_CREATED)
                .amount(new BigDecimal("2000.00"))
                .score(400)
                .timestamp(Instant.now())
                .build();
        projection.handle(createEvent);

        LoanEvent rejectEvent = LoanEvent.builder()
                .id("evt-2")
                .loanId(202L)
                .customerNumber("KE202")
                .eventType(EventType.LOAN_REJECTED)
                .score(400)
                .timestamp(Instant.now())
                .build();
        projection.handle(rejectEvent);

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT * FROM daily_stats WHERE stat_date = ? AND market = ?",
                LocalDate.now(), "KE");

        assertThat(((Number) row.get("REJECTED_LOANS")).intValue()).isEqualTo(1);
    }

    @Test
    void shouldIgnoreUnrelatedEventTypes() {
        LoanEvent event = LoanEvent.builder()
                .id("evt-1")
                .loanId(203L)
                .customerNumber("KE203")
                .eventType(EventType.LOAN_SCORING)
                .timestamp(Instant.now())
                .build();

        projection.handle(event);

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM daily_stats", Integer.class);

        assertThat(count).isZero();
    }
}
