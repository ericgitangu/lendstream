package com.nanolend.loan.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RepaymentResponse {

    private Long id;
    private Long loanId;
    private BigDecimal amount;
    private boolean late;
    private Instant paidAt;
    private BigDecimal totalRepaid;
    private BigDecimal remainingBalance;
    private boolean fullyRepaid;
}
