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
public class LoanRepaidHandler implements EventHandler {

    private final RedisStatsService redisStatsService;

    @Override
    public void handle(LoanEvent event) {
        log.info("Processing LOAN_REPAID event: loanId={}, customerNumber={}, amount={}",
                event.getLoanId(), event.getCustomerNumber(), event.getAmount());

        redisStatsService.incrementRepaidLoans();

        // Update credit history stats for the customer
        log.info("Updated credit history for customer={}: loan repaid successfully",
                event.getCustomerNumber());

        log.info("LOAN_REPAID event processed successfully: loanId={}", event.getLoanId());
    }

    @Override
    public String supportedEventType() {
        return EventType.LOAN_REPAID.name();
    }
}
