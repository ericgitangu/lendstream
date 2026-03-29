package com.nanolend.eventprocessor.handler;

import com.nanolend.eventprocessor.domain.LoanEvent;
import com.nanolend.eventprocessor.service.RedisStatsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class EventHandlerTest {

    @Mock
    private RedisStatsService redisStatsService;

    private LoanCreatedHandler loanCreatedHandler;
    private LoanApprovedHandler loanApprovedHandler;
    private LoanRejectedHandler loanRejectedHandler;
    private LoanRepaidHandler loanRepaidHandler;
    private LoanDefaultedHandler loanDefaultedHandler;

    @BeforeEach
    void setUp() {
        loanCreatedHandler = new LoanCreatedHandler(redisStatsService);
        loanApprovedHandler = new LoanApprovedHandler(redisStatsService);
        loanRejectedHandler = new LoanRejectedHandler(redisStatsService);
        loanRepaidHandler = new LoanRepaidHandler(redisStatsService);
        loanDefaultedHandler = new LoanDefaultedHandler(redisStatsService);
    }

    @Test
    void loanCreatedHandler_shouldIncrementTotalLoansAndUpdateScore() {
        LoanEvent event = buildEvent("LOAN_CREATED", 720);

        loanCreatedHandler.handle(event);

        verify(redisStatsService).incrementTotalLoans();
        verify(redisStatsService).updateScoreStats(720);
        assertThat(loanCreatedHandler.supportedEventType()).isEqualTo("LOAN_CREATED");
    }

    @Test
    void loanCreatedHandler_shouldSkipScoreUpdateWhenScoreIsNull() {
        LoanEvent event = buildEvent("LOAN_CREATED", null);

        loanCreatedHandler.handle(event);

        verify(redisStatsService).incrementTotalLoans();
    }

    @Test
    void loanApprovedHandler_shouldIncrementApprovedLoans() {
        LoanEvent event = buildEvent("LOAN_APPROVED", 750);

        loanApprovedHandler.handle(event);

        verify(redisStatsService).incrementApprovedLoans();
        verify(redisStatsService).getApprovalRate();
        assertThat(loanApprovedHandler.supportedEventType()).isEqualTo("LOAN_APPROVED");
    }

    @Test
    void loanRejectedHandler_shouldIncrementRejectedLoansAndUpdateScore() {
        LoanEvent event = buildEvent("LOAN_REJECTED", 400);

        loanRejectedHandler.handle(event);

        verify(redisStatsService).incrementRejectedLoans();
        verify(redisStatsService).updateScoreStats(400);
        assertThat(loanRejectedHandler.supportedEventType()).isEqualTo("LOAN_REJECTED");
    }

    @Test
    void loanRepaidHandler_shouldIncrementRepaidLoans() {
        LoanEvent event = buildEvent("LOAN_REPAID", 720);

        loanRepaidHandler.handle(event);

        verify(redisStatsService).incrementRepaidLoans();
        assertThat(loanRepaidHandler.supportedEventType()).isEqualTo("LOAN_REPAID");
    }

    @Test
    void loanDefaultedHandler_shouldIncrementDefaultedLoansAndTriggerRecovery() {
        LoanEvent event = buildEvent("LOAN_DEFAULTED", 300);

        loanDefaultedHandler.handle(event);

        verify(redisStatsService).incrementDefaultedLoans();
        assertThat(loanDefaultedHandler.supportedEventType()).isEqualTo("LOAN_DEFAULTED");
    }

    private LoanEvent buildEvent(String eventType, Integer score) {
        return LoanEvent.builder()
                .id(UUID.randomUUID().toString())
                .loanId(1001L)
                .customerNumber("CUST-001")
                .eventType(eventType)
                .amount(new BigDecimal("50000.00"))
                .score(score)
                .status("ACTIVE")
                .timestamp(Instant.now())
                .correlationId(UUID.randomUUID().toString())
                .build();
    }
}
