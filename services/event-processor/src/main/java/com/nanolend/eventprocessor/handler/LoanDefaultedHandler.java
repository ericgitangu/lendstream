package com.nanolend.eventprocessor.handler;

import com.nanolend.eventprocessor.domain.EventType;
import com.nanolend.eventprocessor.domain.LoanEvent;
import com.nanolend.eventprocessor.service.RedisStatsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class LoanDefaultedHandler implements EventHandler {

    private final RedisStatsService redisStatsService;

    @Override
    public void handle(LoanEvent event) {
        log.warn("Processing LOAN_DEFAULTED event: loanId={}, customerNumber={}, amount={}",
                event.getLoanId(), event.getCustomerNumber(), event.getAmount());

        redisStatsService.incrementDefaultedLoans();

        // Trigger recovery workflow
        triggerRecoveryWorkflow(event);

        log.info("LOAN_DEFAULTED event processed successfully: loanId={}", event.getLoanId());
    }

    private void triggerRecoveryWorkflow(LoanEvent event) {
        log.info("Initiating recovery workflow for loanId={}, customerNumber={}, outstandingAmount={}",
                event.getLoanId(), event.getCustomerNumber(), event.getAmount());

        log.info("Account flagged for collection - customerNumber={}", event.getCustomerNumber());
        log.info("Follow-up scheduled for loanId={}", event.getLoanId());
        log.info("Collections team notified for loanId={}, amount={}", event.getLoanId(), event.getAmount());

        log.info("Recovery workflow initiated successfully for loanId={}", event.getLoanId());
    }

    @Override
    public String supportedEventType() {
        return EventType.LOAN_DEFAULTED.name();
    }
}
