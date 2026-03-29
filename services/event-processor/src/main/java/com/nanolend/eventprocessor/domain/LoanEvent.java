package com.nanolend.eventprocessor.domain;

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
    private String eventType;
    private BigDecimal amount;
    private Integer score;
    private String status;
    private Instant timestamp;
    private String correlationId;
}
