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
public class LoanCreatedHandler implements EventHandler {

    private final RedisStatsService redisStatsService;

    @Override
    public void handle(LoanEvent event) {
        log.info("Processing LOAN_CREATED event: loanId={}, customerNumber={}, amount={}",
                event.getLoanId(), event.getCustomerNumber(), event.getAmount());

        redisStatsService.incrementTotalLoans();

        if (event.getScore() != null) {
            redisStatsService.updateScoreStats(event.getScore());
        }

        log.info("LOAN_CREATED event processed successfully: loanId={}", event.getLoanId());
    }

    @Override
    public String supportedEventType() {
        return EventType.LOAN_CREATED.name();
    }
}
