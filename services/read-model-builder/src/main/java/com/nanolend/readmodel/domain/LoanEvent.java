package com.nanolend.readmodel.domain;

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
public class LoanEvent {

    private String id;
    private Long loanId;
    private String customerNumber;
    private String customerName;
    private String eventType;
    private BigDecimal amount;
    private BigDecimal approvedAmount;
    private Integer score;
    private Double interestRate;
    private BigDecimal totalRepaid;
    private Instant dueDate;
    private Boolean late;
    private String status;
    private Instant timestamp;
    private Long parentLoanId;
    private String correlationId;
}
