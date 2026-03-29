package com.nanolend.readmodel.repository;

import com.nanolend.readmodel.dto.Customer360DTO;
import com.nanolend.readmodel.dto.DailyStatsDTO;
import com.nanolend.readmodel.dto.LoanEventDTO;
import com.nanolend.readmodel.dto.LoanSummaryDTO;
import com.nanolend.readmodel.dto.SummaryStatsDTO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Repository
@RequiredArgsConstructor
public class AnalyticsRepository {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    private RowMapper<LoanSummaryDTO> loanSummaryRowMapper = (rs, rowNum) ->
            LoanSummaryDTO.builder()
                    .loanId(rs.getLong("loan_id"))
                    .customerNumber(rs.getString("customer_number"))
                    .customerName(rs.getString("customer_name"))
                    .amount(rs.getBigDecimal("amount"))
                    .approvedAmount(rs.getBigDecimal("approved_amount"))
                    .score(rs.getObject("score", Integer.class))
                    .interestRate(rs.getObject("interest_rate", Double.class))
                    .totalRepaid(rs.getBigDecimal("total_repaid"))
                    .dueDate(toInstant(rs.getTimestamp("due_date")))
                    .status(rs.getString("status"))
                    .createdAt(toInstant(rs.getTimestamp("created_at")))
                    .updatedAt(toInstant(rs.getTimestamp("updated_at")))
                    .completedAt(toInstant(rs.getTimestamp("completed_at")))
                    .parentLoanId(rs.getObject("parent_loan_id", Long.class))
                    .loanType(rs.getString("loan_type"))
                    .build();

    private RowMapper<DailyStatsDTO> dailyStatsRowMapper = (rs, rowNum) ->
            DailyStatsDTO.builder()
                    .statDate(rs.getDate("stat_date").toLocalDate())
                    .market(rs.getString("market"))
                    .totalLoans(rs.getInt("total_loans"))
                    .approvedLoans(rs.getInt("approved_loans"))
                    .rejectedLoans(rs.getInt("rejected_loans"))
                    .totalAmount(rs.getBigDecimal("total_amount"))
                    .avgScore(rs.getDouble("avg_score"))
                    .approvalRate(rs.getDouble("approval_rate"))
                    .build();

    private Customer360DTO mapCustomer360Row(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        String evolutionJson = rs.getString("credit_evolution");
        List<Map<String, Object>> evolution = Collections.emptyList();
        if (evolutionJson != null && !evolutionJson.isEmpty()) {
            try {
                evolution = objectMapper.readValue(evolutionJson, new TypeReference<>() {});
            } catch (Exception e) {
                log.warn("Failed to parse credit_evolution JSON for customer {}: {}",
                        rs.getString("customer_number"), e.getMessage());
            }
        }

        return Customer360DTO.builder()
                .customerNumber(rs.getString("customer_number"))
                .customerName(rs.getString("customer_name"))
                .totalLoans(rs.getInt("total_loans"))
                .activeLoans(rs.getInt("active_loans"))
                .totalBorrowed(rs.getBigDecimal("total_borrowed"))
                .totalRepaid(rs.getBigDecimal("total_repaid"))
                .avgScore(rs.getObject("avg_score", Double.class))
                .lastLoanDate(toInstant(rs.getTimestamp("last_loan_date")))
                .lastScore(rs.getObject("last_score", Integer.class))
                .creditEvolution(evolution)
                .build();
    }

    public List<LoanSummaryDTO> findAllLoans() {
        return jdbcTemplate.query(
                "SELECT * FROM loan_summary_view ORDER BY created_at DESC",
                loanSummaryRowMapper);
    }

    public List<LoanSummaryDTO> findLoansByStatus(String status) {
        return jdbcTemplate.query(
                "SELECT * FROM loan_summary_view WHERE status = ? ORDER BY created_at DESC",
                loanSummaryRowMapper, status);
    }

    public List<LoanSummaryDTO> findLoansByCustomer(String customerNumber) {
        return jdbcTemplate.query(
                "SELECT * FROM loan_summary_view WHERE customer_number = ? ORDER BY created_at DESC",
                loanSummaryRowMapper, customerNumber);
    }

    public List<LoanSummaryDTO> findLoansByStatusAndCustomer(String status, String customerNumber) {
        return jdbcTemplate.query(
                "SELECT * FROM loan_summary_view WHERE status = ? AND customer_number = ? ORDER BY created_at DESC",
                loanSummaryRowMapper, status, customerNumber);
    }

    public Optional<LoanSummaryDTO> findLoanById(Long loanId) {
        List<LoanSummaryDTO> results = jdbcTemplate.query(
                "SELECT * FROM loan_summary_view WHERE loan_id = ?",
                loanSummaryRowMapper, loanId);
        return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));
    }

    public List<DailyStatsDTO> findDailyStats(int days) {
        return jdbcTemplate.query(
                "SELECT * FROM daily_stats WHERE stat_date >= CURRENT_DATE - ? ORDER BY stat_date DESC",
                dailyStatsRowMapper, days);
    }

    public SummaryStatsDTO getSummaryStats() {
        return jdbcTemplate.queryForObject(
                """
                SELECT
                    COALESCE(SUM(total_loans), 0) AS total_loans,
                    COALESCE(SUM(approved_loans), 0) AS approved_loans,
                    COALESCE(SUM(rejected_loans), 0) AS rejected_loans,
                    COALESCE(SUM(total_amount), 0) AS total_amount,
                    COALESCE(AVG(avg_score), 0) AS avg_score,
                    CASE WHEN SUM(total_loans) > 0
                        THEN CAST(SUM(approved_loans) AS DOUBLE PRECISION) / SUM(total_loans)
                        ELSE 0.0
                    END AS approval_rate
                FROM daily_stats
                WHERE stat_date >= CURRENT_DATE - 30
                """,
                (rs, rowNum) -> SummaryStatsDTO.builder()
                        .totalLoans(rs.getInt("total_loans"))
                        .approvedLoans(rs.getInt("approved_loans"))
                        .rejectedLoans(rs.getInt("rejected_loans"))
                        .totalAmount(rs.getBigDecimal("total_amount"))
                        .avgScore(rs.getDouble("avg_score"))
                        .approvalRate(rs.getDouble("approval_rate"))
                        .build());
    }

    public Optional<Customer360DTO> findCustomer360(String customerNumber) {
        List<Customer360DTO> results = jdbcTemplate.query(
                "SELECT * FROM customer_360 WHERE customer_number = ?",
                this::mapCustomer360Row, customerNumber);
        return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));
    }

    public List<Customer360DTO> findAllCustomers() {
        return jdbcTemplate.query(
                "SELECT * FROM customer_360 ORDER BY last_loan_date DESC NULLS LAST",
                this::mapCustomer360Row);
    }

    public List<LoanEventDTO> findEventsByLoanId(Long loanId) {
        return jdbcTemplate.query(
                "SELECT * FROM loan_events WHERE loan_id = ? ORDER BY created_at ASC",
                (rs, rowNum) -> LoanEventDTO.builder()
                        .id(rs.getLong("id"))
                        .loanId(rs.getLong("loan_id"))
                        .eventType(rs.getString("event_type"))
                        .detail(rs.getString("detail"))
                        .amount(rs.getBigDecimal("amount"))
                        .createdAt(toInstant(rs.getTimestamp("created_at")))
                        .build(),
                loanId);
    }

    private static Instant toInstant(Timestamp ts) {
        return ts != null ? ts.toInstant() : null;
    }
}
