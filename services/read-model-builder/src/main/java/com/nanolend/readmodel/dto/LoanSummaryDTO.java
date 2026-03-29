package com.nanolend.readmodel.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoanSummaryDTO {

    private Long loanId;
    private String customerNumber;
    private String customerName;
    private BigDecimal amount;
    private BigDecimal approvedAmount;
    private Integer score;
    private Double interestRate;
    private BigDecimal totalRepaid;
    private Instant dueDate;
    private String status;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant completedAt;
    private Long parentLoanId;
    private String loanType;
}
