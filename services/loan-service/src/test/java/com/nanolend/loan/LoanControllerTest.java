package com.nanolend.loan;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nanolend.loan.controller.LoanController;
import com.nanolend.loan.dto.CreateLoanRequest;
import com.nanolend.loan.dto.LoanDTO;
import com.nanolend.loan.entity.LoanStatus;
import com.nanolend.loan.exception.ActiveLoanExistsException;
import com.nanolend.loan.exception.GlobalExceptionHandler;
import com.nanolend.loan.filter.JwtAuthenticationFilter;
import com.nanolend.loan.service.LoanService;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.bean.MockBean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
    controllers = LoanController.class,
    excludeFilters = @ComponentScan.Filter(
        type = FilterType.ASSIGNABLE_TYPE,
        classes = JwtAuthenticationFilter.class
    )
)
class LoanControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private LoanService loanService;

    private LoanDTO sampleLoan() {
        return LoanDTO.builder()
                .id(1L)
                .customerNumber("KE001")
                .requestedAmount(BigDecimal.valueOf(5000))
                .approvedAmount(BigDecimal.valueOf(5000))
                .score(720)
                .interestRate(12.0)
                .status(LoanStatus.APPROVED)
                .createdAt(Instant.now())
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/loans - create loan successfully")
    @WithMockUser
    void createLoan_success() throws Exception {
        CreateLoanRequest request = CreateLoanRequest.builder()
                .customerNumber("KE001")
                .amount(BigDecimal.valueOf(5000))
                .build();

        when(loanService.createLoan(any(CreateLoanRequest.class))).thenReturn(sampleLoan());

        mockMvc.perform(post("/api/v1/loans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.customerNumber").value("KE001"))
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.interestRate").value(12.0));
    }

    @Test
    @DisplayName("POST /api/v1/loans - validation error on missing fields")
    @WithMockUser
    void createLoan_validationError() throws Exception {
        CreateLoanRequest request = new CreateLoanRequest();

        mockMvc.perform(post("/api/v1/loans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/v1/loans - amount below minimum")
    @WithMockUser
    void createLoan_amountBelowMinimum() throws Exception {
        CreateLoanRequest request = CreateLoanRequest.builder()
                .customerNumber("KE001")
                .amount(BigDecimal.valueOf(50))
                .build();

        mockMvc.perform(post("/api/v1/loans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/v1/loans/{id} - get loan by ID")
    @WithMockUser
    void getLoan_success() throws Exception {
        when(loanService.getLoan(1L)).thenReturn(sampleLoan());

        mockMvc.perform(get("/api/v1/loans/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.customerNumber").value("KE001"));
    }

    @Test
    @DisplayName("GET /api/v1/loans/{id} - not found")
    @WithMockUser
    void getLoan_notFound() throws Exception {
        when(loanService.getLoan(999L)).thenThrow(new EntityNotFoundException("Loan not found: 999"));

        mockMvc.perform(get("/api/v1/loans/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/v1/loans?customerNumber=KE001 - get loans by customer")
    @WithMockUser
    void getLoansByCustomer_success() throws Exception {
        when(loanService.getLoansByCustomer("KE001")).thenReturn(List.of(sampleLoan()));

        mockMvc.perform(get("/api/v1/loans")
                        .param("customerNumber", "KE001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].customerNumber").value("KE001"));
    }

    @Test
    @DisplayName("PUT /api/v1/loans/{id}/status - update status")
    @WithMockUser
    void updateLoanStatus_success() throws Exception {
        LoanDTO completedLoan = sampleLoan();
        completedLoan.setStatus(LoanStatus.COMPLETED);
        completedLoan.setCompletedAt(Instant.now());

        when(loanService.updateLoanStatus(eq(1L), eq(LoanStatus.COMPLETED))).thenReturn(completedLoan);

        mockMvc.perform(put("/api/v1/loans/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    @DisplayName("POST /api/v1/loans - active loan conflict")
    @WithMockUser
    void createLoan_activeLoanConflict() throws Exception {
        CreateLoanRequest request = CreateLoanRequest.builder()
                .customerNumber("KE001")
                .amount(BigDecimal.valueOf(5000))
                .build();

        when(loanService.createLoan(any())).thenThrow(new ActiveLoanExistsException("Customer KE001 already has an active loan"));

        mockMvc.perform(post("/api/v1/loans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ACTIVE_LOAN_EXISTS"));
    }
}
