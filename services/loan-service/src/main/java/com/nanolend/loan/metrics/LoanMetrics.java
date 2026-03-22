package com.nanolend.loan.metrics;

import com.nanolend.loan.entity.LoanStatus;
import com.nanolend.loan.repository.LoanRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class LoanMetrics {

    private final MeterRegistry meterRegistry;
    private final LoanRepository loanRepository;

    private static final List<LoanStatus> ACTIVE_STATUSES = List.of(
            LoanStatus.APPLIED, LoanStatus.SCORING, LoanStatus.PROCESSING
    );

    @PostConstruct
    public void registerMetrics() {
        // Loan approval rate
        Gauge.builder("loan_approval_rate", this, LoanMetrics::calculateApprovalRate)
                .description("Ratio of approved loans to total loans")
                .register(meterRegistry);

        // Active loans count
        Gauge.builder("active_loans_count", this, LoanMetrics::countActiveLoans)
                .description("Number of loans in APPLIED, SCORING, or PROCESSING status")
                .register(meterRegistry);
    }

    private double calculateApprovalRate() {
        long total = loanRepository.count();
        if (total == 0) return 0.0;

        long approved = loanRepository.findAll().stream()
                .filter(l -> l.getStatus() == LoanStatus.APPROVED || l.getStatus() == LoanStatus.COMPLETED)
                .count();

        return (double) approved / total;
    }

    private double countActiveLoans() {
        return loanRepository.findAll().stream()
                .filter(l -> ACTIVE_STATUSES.contains(l.getStatus()))
                .count();
    }
}
