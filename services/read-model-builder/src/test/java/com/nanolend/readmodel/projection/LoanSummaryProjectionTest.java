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
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class LoanSummaryProjectionTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private LoanSummaryProjection projection;

    @BeforeEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM loan_summary_view");
    }

    @Test
    void shouldInsertLoanOnCreatedEvent() {
        LoanEvent event = LoanEvent.builder()
                .id("evt-1")
                .loanId(100L)
                .customerNumber("KE100")
                .customerName("Test User")
                .eventType(EventType.LOAN_CREATED)
                .amount(new BigDecimal("5000.00"))
                .status("APPLIED")
                .timestamp(Instant.now())
                .correlationId("corr-1")
                .build();

        projection.handle(event);

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT * FROM loan_summary_view WHERE loan_id = ?", 100L);

        assertThat(row.get("CUSTOMER_NUMBER")).isEqualTo("KE100");
        assertThat(row.get("CUSTOMER_NAME")).isEqualTo("Test User");
        assertThat(((BigDecimal) row.get("AMOUNT")).compareTo(new BigDecimal("5000.00"))).isZero();
        assertThat(row.get("STATUS")).isEqualTo("APPLIED");
    }

    @Test
    void shouldUpdateStatusOnApprovedEvent() {
        // First create the loan
        LoanEvent createEvent = LoanEvent.builder()
                .id("evt-1")
                .loanId(101L)
                .customerNumber("KE101")
                .customerName("Approval Test")
                .eventType(EventType.LOAN_CREATED)
                .amount(new BigDecimal("8000.00"))
                .status("APPLIED")
                .timestamp(Instant.now())
                .build();
        projection.handle(createEvent);

        // Then approve it
        LoanEvent approveEvent = LoanEvent.builder()
                .id("evt-2")
                .loanId(101L)
                .customerNumber("KE101")
                .eventType(EventType.LOAN_APPROVED)
                .status("APPROVED")
                .timestamp(Instant.now())
                .build();
        projection.handle(approveEvent);

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT * FROM loan_summary_view WHERE loan_id = ?", 101L);

        assertThat(row.get("STATUS")).isEqualTo("APPROVED");
    }

    @Test
    void shouldUpdateScoreOnScoredEvent() {
        LoanEvent createEvent = LoanEvent.builder()
                .id("evt-1")
                .loanId(102L)
                .customerNumber("KE102")
                .customerName("Score Test")
                .eventType(EventType.LOAN_CREATED)
                .amount(new BigDecimal("6000.00"))
                .status("APPLIED")
                .timestamp(Instant.now())
                .build();
        projection.handle(createEvent);

        LoanEvent scoredEvent = LoanEvent.builder()
                .id("evt-2")
                .loanId(102L)
                .customerNumber("KE102")
                .eventType(EventType.LOAN_SCORED)
                .score(720)
                .interestRate(12.0)
                .status("PROCESSING")
                .timestamp(Instant.now())
                .build();
        projection.handle(scoredEvent);

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT * FROM loan_summary_view WHERE loan_id = ?", 102L);

        assertThat(row.get("SCORE")).isEqualTo(720);
        assertThat(row.get("STATUS")).isEqualTo("PROCESSING");
    }

    @Test
    void shouldMarkCompletedWithTimestamp() {
        LoanEvent createEvent = LoanEvent.builder()
                .id("evt-1")
                .loanId(103L)
                .customerNumber("KE103")
                .customerName("Complete Test")
                .eventType(EventType.LOAN_CREATED)
                .amount(new BigDecimal("4000.00"))
                .status("APPLIED")
                .timestamp(Instant.now())
                .build();
        projection.handle(createEvent);

        LoanEvent completedEvent = LoanEvent.builder()
                .id("evt-2")
                .loanId(103L)
                .customerNumber("KE103")
                .eventType(EventType.LOAN_COMPLETED)
                .timestamp(Instant.now())
                .build();
        projection.handle(completedEvent);

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT * FROM loan_summary_view WHERE loan_id = ?", 103L);

        assertThat(row.get("STATUS")).isEqualTo("COMPLETED");
        assertThat(row.get("COMPLETED_AT")).isNotNull();
    }

    @Test
    void shouldHandleUpsertOnDuplicateLoanId() {
        LoanEvent event1 = LoanEvent.builder()
                .id("evt-1")
                .loanId(104L)
                .customerNumber("KE104")
                .customerName("Original Name")
                .eventType(EventType.LOAN_CREATED)
                .amount(new BigDecimal("3000.00"))
                .status("APPLIED")
                .timestamp(Instant.now())
                .build();
        projection.handle(event1);

        // Re-process same event (idempotency check)
        LoanEvent event2 = LoanEvent.builder()
                .id("evt-1-retry")
                .loanId(104L)
                .customerNumber("KE104")
                .customerName("Updated Name")
                .eventType(EventType.LOAN_CREATED)
                .amount(new BigDecimal("3500.00"))
                .status("APPLIED")
                .timestamp(Instant.now())
                .build();
        projection.handle(event2);

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM loan_summary_view WHERE loan_id = ?", Integer.class, 104L);
        assertThat(count).isEqualTo(1);
    }
}
