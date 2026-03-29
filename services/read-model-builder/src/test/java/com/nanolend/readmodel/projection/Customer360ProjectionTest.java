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
class Customer360ProjectionTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Customer360Projection projection;

    @BeforeEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM customer_360");
    }

    @Test
    void shouldCreateCustomerOnFirstLoan() {
        LoanEvent event = LoanEvent.builder()
                .id("evt-1")
                .loanId(300L)
                .customerNumber("KE300")
                .customerName("Test Customer")
                .eventType(EventType.LOAN_CREATED)
                .amount(new BigDecimal("7000.00"))
                .score(700)
                .timestamp(Instant.now())
                .build();

        projection.handle(event);

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT * FROM customer_360 WHERE customer_number = ?", "KE300");

        assertThat(row.get("CUSTOMER_NAME")).isEqualTo("Test Customer");
        assertThat(((Number) row.get("TOTAL_LOANS")).intValue()).isEqualTo(1);
        assertThat(((Number) row.get("ACTIVE_LOANS")).intValue()).isEqualTo(1);
        assertThat(((BigDecimal) row.get("TOTAL_BORROWED")).compareTo(new BigDecimal("7000.00"))).isZero();
    }

    @Test
    void shouldIncrementLoansOnSubsequentCreation() {
        LoanEvent event1 = LoanEvent.builder()
                .id("evt-1")
                .loanId(301L)
                .customerNumber("KE301")
                .customerName("Repeat Customer")
                .eventType(EventType.LOAN_CREATED)
                .amount(new BigDecimal("5000.00"))
                .timestamp(Instant.now())
                .build();
        projection.handle(event1);

        LoanEvent event2 = LoanEvent.builder()
                .id("evt-2")
                .loanId(302L)
                .customerNumber("KE301")
                .customerName("Repeat Customer")
                .eventType(EventType.LOAN_CREATED)
                .amount(new BigDecimal("3000.00"))
                .timestamp(Instant.now())
                .build();
        projection.handle(event2);

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT * FROM customer_360 WHERE customer_number = ?", "KE301");

        assertThat(((Number) row.get("TOTAL_LOANS")).intValue()).isEqualTo(2);
        assertThat(((Number) row.get("ACTIVE_LOANS")).intValue()).isEqualTo(2);
        assertThat(((BigDecimal) row.get("TOTAL_BORROWED")).compareTo(new BigDecimal("8000.00"))).isZero();
    }

    @Test
    void shouldDecrementActiveLoansOnRejection() {
        LoanEvent createEvent = LoanEvent.builder()
                .id("evt-1")
                .loanId(303L)
                .customerNumber("KE303")
                .customerName("Rejected Customer")
                .eventType(EventType.LOAN_CREATED)
                .amount(new BigDecimal("2000.00"))
                .timestamp(Instant.now())
                .build();
        projection.handle(createEvent);

        LoanEvent rejectEvent = LoanEvent.builder()
                .id("evt-2")
                .loanId(303L)
                .customerNumber("KE303")
                .eventType(EventType.LOAN_REJECTED)
                .timestamp(Instant.now())
                .build();
        projection.handle(rejectEvent);

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT * FROM customer_360 WHERE customer_number = ?", "KE303");

        assertThat(((Number) row.get("ACTIVE_LOANS")).intValue()).isZero();
    }

    @Test
    void shouldUpdateRepaidOnCompletion() {
        LoanEvent createEvent = LoanEvent.builder()
                .id("evt-1")
                .loanId(304L)
                .customerNumber("KE304")
                .customerName("Completed Customer")
                .eventType(EventType.LOAN_CREATED)
                .amount(new BigDecimal("10000.00"))
                .timestamp(Instant.now())
                .build();
        projection.handle(createEvent);

        LoanEvent completedEvent = LoanEvent.builder()
                .id("evt-2")
                .loanId(304L)
                .customerNumber("KE304")
                .eventType(EventType.LOAN_COMPLETED)
                .amount(new BigDecimal("10000.00"))
                .timestamp(Instant.now())
                .build();
        projection.handle(completedEvent);

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT * FROM customer_360 WHERE customer_number = ?", "KE304");

        assertThat(((Number) row.get("ACTIVE_LOANS")).intValue()).isZero();
        assertThat(((BigDecimal) row.get("TOTAL_REPAID")).compareTo(new BigDecimal("10000.00"))).isZero();
    }

    @Test
    void shouldUpdateScoreOnScoredEvent() {
        LoanEvent createEvent = LoanEvent.builder()
                .id("evt-1")
                .loanId(305L)
                .customerNumber("KE305")
                .customerName("Scored Customer")
                .eventType(EventType.LOAN_CREATED)
                .amount(new BigDecimal("6000.00"))
                .score(650)
                .timestamp(Instant.now())
                .build();
        projection.handle(createEvent);

        LoanEvent scoredEvent = LoanEvent.builder()
                .id("evt-2")
                .loanId(305L)
                .customerNumber("KE305")
                .eventType(EventType.LOAN_SCORED)
                .score(720)
                .timestamp(Instant.now())
                .build();
        projection.handle(scoredEvent);

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT * FROM customer_360 WHERE customer_number = ?", "KE305");

        assertThat(((Number) row.get("LAST_SCORE")).intValue()).isEqualTo(720);
    }

    @Test
    void shouldSkipEventWithNullCustomerNumber() {
        LoanEvent event = LoanEvent.builder()
                .id("evt-1")
                .loanId(306L)
                .customerNumber(null)
                .eventType(EventType.LOAN_CREATED)
                .amount(new BigDecimal("1000.00"))
                .timestamp(Instant.now())
                .build();

        // Should not throw
        projection.handle(event);

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM customer_360", Integer.class);
        assertThat(count).isZero();
    }

    @Test
    void shouldHandleRepaymentEvent() {
        LoanEvent createEvent = LoanEvent.builder()
                .id("evt-1")
                .loanId(307L)
                .customerNumber("KE307")
                .customerName("Repayer")
                .eventType(EventType.LOAN_CREATED)
                .amount(new BigDecimal("10000.00"))
                .timestamp(Instant.now())
                .build();
        projection.handle(createEvent);

        LoanEvent repayEvent = LoanEvent.builder()
                .id("evt-2")
                .loanId(307L)
                .customerNumber("KE307")
                .eventType(EventType.LOAN_REPAYMENT)
                .amount(new BigDecimal("2500.00"))
                .timestamp(Instant.now())
                .build();
        projection.handle(repayEvent);

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT * FROM customer_360 WHERE customer_number = ?", "KE307");

        assertThat(((BigDecimal) row.get("TOTAL_REPAID")).compareTo(new BigDecimal("2500.00"))).isZero();
    }
}
