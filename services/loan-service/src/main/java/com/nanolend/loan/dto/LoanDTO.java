package com.nanolend.loan.dto;

import com.nanolend.loan.entity.LoanStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LoanDTO {

    private Long id;
    private String customerNumber;
    private BigDecimal requestedAmount;
    private BigDecimal approvedAmount;
    private Integer score;
    private String scoringToken;
    private Boolean exclusion;
    private String exclusionReason;
    private Integer retryCount;
    private Instant nextRetryTime;
    private Double interestRate;
    private BigDecimal totalRepaid;
    private Instant dueDate;
    private LoanStatus status;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant completedAt;
    private Long parentLoanId;
    private String loanType;

    public static LoanDTO fromEntity(com.nanolend.loan.entity.Loan loan) {
        return LoanDTO.builder()
                .id(loan.getId())
                .customerNumber(loan.getCustomerNumber())
                .requestedAmount(loan.getRequestedAmount())
                .approvedAmount(loan.getApprovedAmount())
                .score(loan.getScore())
                .scoringToken(loan.getScoringToken())
                .exclusion(loan.getExclusion())
                .exclusionReason(loan.getExclusionReason())
                .retryCount(loan.getRetryCount())
                .nextRetryTime(loan.getNextRetryTime())
                .interestRate(loan.getInterestRate())
                .totalRepaid(loan.getTotalRepaid())
                .dueDate(loan.getDueDate())
                .status(loan.getStatus())
                .createdAt(loan.getCreatedAt())
                .updatedAt(loan.getUpdatedAt())
                .completedAt(loan.getCompletedAt())
                .parentLoanId(loan.getParentLoanId())
                .loanType(loan.getLoanType())
                .build();
    }
}
