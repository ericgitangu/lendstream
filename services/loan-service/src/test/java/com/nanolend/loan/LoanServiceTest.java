package com.nanolend.loan;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nanolend.loan.client.ScoringClient;
import com.nanolend.loan.dto.CreateLoanRequest;
import com.nanolend.loan.dto.LoanDTO;
import com.nanolend.loan.dto.ScoreInitiateResponse;
import com.nanolend.loan.dto.ScoreResponse;
import com.nanolend.loan.entity.Customer;
import com.nanolend.loan.entity.Loan;
import com.nanolend.loan.entity.LoanStatus;
import com.nanolend.loan.exception.ActiveLoanExistsException;
import com.nanolend.loan.exception.CustomerNotSubscribedException;
import com.nanolend.loan.repository.CustomerRepository;
import com.nanolend.loan.repository.EventOutboxRepository;
import com.nanolend.loan.repository.LoanRepository;
import com.nanolend.loan.service.LoanService;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LoanServiceTest {

    @Mock
    private LoanRepository loanRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private EventOutboxRepository eventOutboxRepository;

    @Mock
    private ScoringClient scoringClient;

    @InjectMocks
    private LoanService loanService;

    private Customer subscribedCustomer;
    private Customer unsubscribedCustomer;

    @BeforeEach
    void setUp() {
        // Inject ObjectMapper manually since @InjectMocks won't handle it
        try {
            var field = LoanService.class.getDeclaredField("objectMapper");
            field.setAccessible(true);
            field.set(loanService, new ObjectMapper());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        subscribedCustomer = Customer.builder()
                .customerNumber("KE001")
                .fullName("Wanjiku Kamau")
                .email("wanjiku@email.com")
                .isActive(true)
                .isSubscribed(true)
                .createdAt(Instant.now())
                .build();

        unsubscribedCustomer = Customer.builder()
                .customerNumber("KE004")
                .fullName("Kipchoge Korir")
                .email("kipchoge@email.com")
                .isActive(true)
                .isSubscribed(false)
                .createdAt(Instant.now())
                .build();
    }

    @Test
    @DisplayName("createLoan - happy path with approved score")
    void createLoan_happyPath_approved() {
        CreateLoanRequest request = CreateLoanRequest.builder()
                .customerNumber("KE001")
                .amount(BigDecimal.valueOf(5000))
                .build();

        when(loanRepository.existsByCustomerNumberAndStatusIn(eq("KE001"), anyList())).thenReturn(false);
        when(customerRepository.findById("KE001")).thenReturn(Optional.of(subscribedCustomer));

        // Mock the loan save to return a loan with an ID
        when(loanRepository.save(any(Loan.class))).thenAnswer(invocation -> {
            Loan loan = invocation.getArgument(0);
            if (loan.getId() == null) {
                loan.setId(1L);
            }
            return loan;
        });

        when(scoringClient.initiateScore("KE001"))
                .thenReturn(ScoreInitiateResponse.builder()
                        .token("tok-test-001")
                        .status("COMPLETED")
                        .build());

        when(scoringClient.queryScore("tok-test-001"))
                .thenReturn(ScoreResponse.builder()
                        .score(720)
                        .limitAmount(BigDecimal.valueOf(10000))
                        .exclusion(false)
                        .build());

        when(eventOutboxRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        LoanDTO result = loanService.createLoan(request);

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(LoanStatus.APPROVED);
        assertThat(result.getScore()).isEqualTo(720);
        assertThat(result.getInterestRate()).isEqualTo(12.0);
        assertThat(result.getApprovedAmount()).isEqualByComparingTo(BigDecimal.valueOf(5000));
        assertThat(result.getCustomerNumber()).isEqualTo("KE001");

        verify(loanRepository, atLeast(2)).save(any(Loan.class));
        verify(eventOutboxRepository).save(any());
    }

    @Test
    @DisplayName("createLoan - rejected below score threshold")
    void createLoan_rejectedBelowThreshold() {
        CreateLoanRequest request = CreateLoanRequest.builder()
                .customerNumber("KE001")
                .amount(BigDecimal.valueOf(3000))
                .build();

        when(loanRepository.existsByCustomerNumberAndStatusIn(eq("KE001"), anyList())).thenReturn(false);
        when(customerRepository.findById("KE001")).thenReturn(Optional.of(subscribedCustomer));
        when(loanRepository.save(any(Loan.class))).thenAnswer(invocation -> {
            Loan loan = invocation.getArgument(0);
            if (loan.getId() == null) loan.setId(2L);
            return loan;
        });

        when(scoringClient.initiateScore("KE001"))
                .thenReturn(ScoreInitiateResponse.builder()
                        .token("tok-test-002")
                        .status("COMPLETED")
                        .build());

        when(scoringClient.queryScore("tok-test-002"))
                .thenReturn(ScoreResponse.builder()
                        .score(200)
                        .exclusion(false)
                        .build());

        when(eventOutboxRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        LoanDTO result = loanService.createLoan(request);

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(LoanStatus.REJECTED);
        assertThat(result.getScore()).isEqualTo(200);
        assertThat(result.getApprovedAmount()).isNull();
    }

    @Test
    @DisplayName("createLoan - blocked when active loan exists")
    void createLoan_blockedByActiveLoan() {
        CreateLoanRequest request = CreateLoanRequest.builder()
                .customerNumber("KE001")
                .amount(BigDecimal.valueOf(5000))
                .build();

        when(loanRepository.existsByCustomerNumberAndStatusIn(eq("KE001"), anyList())).thenReturn(true);

        assertThatThrownBy(() -> loanService.createLoan(request))
                .isInstanceOf(ActiveLoanExistsException.class)
                .hasMessageContaining("already has an active loan");
    }

    @Test
    @DisplayName("createLoan - blocked when customer not subscribed")
    void createLoan_blockedByNotSubscribed() {
        CreateLoanRequest request = CreateLoanRequest.builder()
                .customerNumber("KE004")
                .amount(BigDecimal.valueOf(5000))
                .build();

        when(loanRepository.existsByCustomerNumberAndStatusIn(eq("KE004"), anyList())).thenReturn(false);
        when(customerRepository.findById("KE004")).thenReturn(Optional.of(unsubscribedCustomer));

        assertThatThrownBy(() -> loanService.createLoan(request))
                .isInstanceOf(CustomerNotSubscribedException.class)
                .hasMessageContaining("not subscribed");
    }

    @Test
    @DisplayName("createLoan - customer not found")
    void createLoan_customerNotFound() {
        CreateLoanRequest request = CreateLoanRequest.builder()
                .customerNumber("KE999")
                .amount(BigDecimal.valueOf(5000))
                .build();

        when(loanRepository.existsByCustomerNumberAndStatusIn(eq("KE999"), anyList())).thenReturn(false);
        when(customerRepository.findById("KE999")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> loanService.createLoan(request))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining("Customer not found");
    }

    @Test
    @DisplayName("getLoan - returns loan DTO")
    void getLoan_returnsLoanDTO() {
        Loan loan = Loan.builder()
                .id(1L)
                .customerNumber("KE001")
                .requestedAmount(BigDecimal.valueOf(5000))
                .status(LoanStatus.APPROVED)
                .createdAt(Instant.now())
                .build();

        when(loanRepository.findById(1L)).thenReturn(Optional.of(loan));

        LoanDTO result = loanService.getLoan(1L);
        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getCustomerNumber()).isEqualTo("KE001");
    }

    @Test
    @DisplayName("getLoan - not found throws exception")
    void getLoan_notFound() {
        when(loanRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> loanService.getLoan(999L))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    @DisplayName("Interest rate tiers are correctly calculated")
    void interestRateTiers() {
        // Test via reflection or by creating loans with different scores
        CreateLoanRequest request = CreateLoanRequest.builder()
                .customerNumber("KE001")
                .amount(BigDecimal.valueOf(1000))
                .build();

        when(loanRepository.existsByCustomerNumberAndStatusIn(eq("KE001"), anyList())).thenReturn(false);
        when(customerRepository.findById("KE001")).thenReturn(Optional.of(subscribedCustomer));
        when(loanRepository.save(any(Loan.class))).thenAnswer(invocation -> {
            Loan loan = invocation.getArgument(0);
            if (loan.getId() == null) loan.setId(10L);
            return loan;
        });
        when(eventOutboxRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        // Score 800 -> 8%
        when(scoringClient.initiateScore("KE001"))
                .thenReturn(ScoreInitiateResponse.builder().token("tok-800").status("COMPLETED").build());
        when(scoringClient.queryScore("tok-800"))
                .thenReturn(ScoreResponse.builder().score(800).limitAmount(BigDecimal.valueOf(50000)).exclusion(false).build());

        LoanDTO result = loanService.createLoan(request);
        assertThat(result.getInterestRate()).isEqualTo(8.0);
    }
}
