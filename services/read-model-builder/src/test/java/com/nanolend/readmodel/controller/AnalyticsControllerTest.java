package com.nanolend.readmodel.controller;

import com.nanolend.readmodel.dto.Customer360DTO;
import com.nanolend.readmodel.dto.DailyStatsDTO;
import com.nanolend.readmodel.dto.LoanSummaryDTO;
import com.nanolend.readmodel.dto.SummaryStatsDTO;
import com.nanolend.readmodel.repository.AnalyticsRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.bean.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AnalyticsController.class)
class AnalyticsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AnalyticsRepository analyticsRepository;

    // ── Loan Endpoints ──────────────────────────────────────────────

    @Test
    void shouldReturnAllLoans() throws Exception {
        List<LoanSummaryDTO> loans = List.of(
                LoanSummaryDTO.builder()
                        .loanId(1L)
                        .customerNumber("KE001")
                        .customerName("Wanjiku Kamau")
                        .amount(new BigDecimal("5000.00"))
                        .score(720)
                        .interestRate(12.0)
                        .status("APPROVED")
                        .createdAt(Instant.now())
                        .build()
        );

        when(analyticsRepository.findAllLoans()).thenReturn(loans);

        mockMvc.perform(get("/api/v1/analytics/loans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].loanId").value(1))
                .andExpect(jsonPath("$[0].customerNumber").value("KE001"))
                .andExpect(jsonPath("$[0].status").value("APPROVED"));
    }

    @Test
    void shouldFilterLoansByStatus() throws Exception {
        List<LoanSummaryDTO> loans = List.of(
                LoanSummaryDTO.builder()
                        .loanId(4L)
                        .customerNumber("KE003")
                        .status("REJECTED")
                        .build()
        );

        when(analyticsRepository.findLoansByStatus("REJECTED")).thenReturn(loans);

        mockMvc.perform(get("/api/v1/analytics/loans").param("status", "REJECTED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].status").value("REJECTED"));
    }

    @Test
    void shouldFilterLoansByCustomerNumber() throws Exception {
        List<LoanSummaryDTO> loans = List.of(
                LoanSummaryDTO.builder()
                        .loanId(1L)
                        .customerNumber("KE001")
                        .status("APPROVED")
                        .build(),
                LoanSummaryDTO.builder()
                        .loanId(2L)
                        .customerNumber("KE001")
                        .status("COMPLETED")
                        .build()
        );

        when(analyticsRepository.findLoansByCustomer("KE001")).thenReturn(loans);

        mockMvc.perform(get("/api/v1/analytics/loans").param("customerNumber", "KE001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void shouldReturnLoanById() throws Exception {
        LoanSummaryDTO loan = LoanSummaryDTO.builder()
                .loanId(1L)
                .customerNumber("KE001")
                .customerName("Wanjiku Kamau")
                .amount(new BigDecimal("5000.00"))
                .status("APPROVED")
                .build();

        when(analyticsRepository.findLoanById(1L)).thenReturn(Optional.of(loan));

        mockMvc.perform(get("/api/v1/analytics/loans/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loanId").value(1))
                .andExpect(jsonPath("$.customerName").value("Wanjiku Kamau"));
    }

    @Test
    void shouldReturn404ForNonExistentLoan() throws Exception {
        when(analyticsRepository.findLoanById(999L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/analytics/loans/999"))
                .andExpect(status().isNotFound());
    }

    // ── Stats Endpoints ─────────────────────────────────────────────

    @Test
    void shouldReturnDailyStats() throws Exception {
        List<DailyStatsDTO> stats = List.of(
                DailyStatsDTO.builder()
                        .statDate(LocalDate.now())
                        .market("KE")
                        .totalLoans(10)
                        .approvedLoans(6)
                        .rejectedLoans(2)
                        .totalAmount(new BigDecimal("91000.00"))
                        .avgScore(680.0)
                        .approvalRate(0.60)
                        .build()
        );

        when(analyticsRepository.findDailyStats(30)).thenReturn(stats);

        mockMvc.perform(get("/api/v1/analytics/stats/daily"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].totalLoans").value(10))
                .andExpect(jsonPath("$[0].approvalRate").value(0.60));
    }

    @Test
    void shouldReturnSummaryStats() throws Exception {
        SummaryStatsDTO summary = SummaryStatsDTO.builder()
                .totalLoans(63)
                .approvedLoans(41)
                .rejectedLoans(14)
                .totalAmount(new BigDecimal("548000.00"))
                .avgScore(693.57)
                .approvalRate(0.651)
                .build();

        when(analyticsRepository.getSummaryStats()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/analytics/stats/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalLoans").value(63))
                .andExpect(jsonPath("$.approvalRate").value(0.651));
    }

    // ── Customer Endpoints ──────────────────────────────────────────

    @Test
    void shouldReturnCustomer360() throws Exception {
        Customer360DTO customer = Customer360DTO.builder()
                .customerNumber("KE001")
                .customerName("Wanjiku Kamau")
                .totalLoans(2)
                .activeLoans(1)
                .totalBorrowed(new BigDecimal("8000.00"))
                .totalRepaid(new BigDecimal("3000.00"))
                .avgScore(720.0)
                .lastScore(720)
                .creditEvolution(Collections.emptyList())
                .build();

        when(analyticsRepository.findCustomer360("KE001")).thenReturn(Optional.of(customer));

        mockMvc.perform(get("/api/v1/analytics/customers/KE001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerNumber").value("KE001"))
                .andExpect(jsonPath("$.totalLoans").value(2))
                .andExpect(jsonPath("$.activeLoans").value(1));
    }

    @Test
    void shouldReturn404ForNonExistentCustomer() throws Exception {
        when(analyticsRepository.findCustomer360("KE999")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/analytics/customers/KE999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturnAllCustomers() throws Exception {
        List<Customer360DTO> customers = List.of(
                Customer360DTO.builder()
                        .customerNumber("KE001")
                        .customerName("Wanjiku Kamau")
                        .totalLoans(2)
                        .build(),
                Customer360DTO.builder()
                        .customerNumber("KE002")
                        .customerName("Odhiambo Otieno")
                        .totalLoans(2)
                        .build()
        );

        when(analyticsRepository.findAllCustomers()).thenReturn(customers);

        mockMvc.perform(get("/api/v1/analytics/customers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }
}
