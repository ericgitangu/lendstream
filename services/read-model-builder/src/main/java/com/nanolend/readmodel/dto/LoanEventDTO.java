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
public class LoanEventDTO {

    private Long id;
    private Long loanId;
    private String eventType;
    private String detail;
    private BigDecimal amount;
    private Instant createdAt;
}
