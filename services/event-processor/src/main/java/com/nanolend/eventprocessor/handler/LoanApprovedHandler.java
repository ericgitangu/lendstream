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
public class LoanApprovedHandler implements EventHandler {

    private final RedisStatsService redisStatsService;

    @Override
    public void handle(LoanEvent event) {
        log.info("Processing LOAN_APPROVED event: loanId={}, customerNumber={}, amount={}",
                event.getLoanId(), event.getCustomerNumber(), event.getAmount());

        redisStatsService.incrementApprovedLoans();

        double approvalRate = redisStatsService.getApprovalRate();
        log.info("Updated approval rate: {}", String.format("%.2f%%", approvalRate * 100));

        // Simulate sending approval notification to customer
        sendApprovalNotification(event);

        log.info("LOAN_APPROVED event processed successfully: loanId={}", event.getLoanId());
    }

    private void sendApprovalNotification(LoanEvent event) {
        log.info("Sending approval notification to customer={} for loanId={}, amount={}",
                event.getCustomerNumber(), event.getLoanId(), event.getAmount());

        log.info("Approval notification sent successfully for loanId={}", event.getLoanId());
    }

    @Override
    public String supportedEventType() {
        return EventType.LOAN_APPROVED.name();
    }
}
