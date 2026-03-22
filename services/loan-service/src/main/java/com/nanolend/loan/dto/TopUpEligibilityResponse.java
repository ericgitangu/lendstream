package com.nanolend.loan.dto;

import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TopUpEligibilityResponse {

    private boolean eligible;
    private Long parentLoanId;
    private BigDecimal maxTopUpAmount;
    private BigDecimal repaidAmount;
    private double repaymentPercentage;
    private String reason;
}
