package com.nanolend.readmodel.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SummaryStatsDTO {

    private Integer totalLoans;
    private Integer approvedLoans;
    private Integer rejectedLoans;
    private BigDecimal totalAmount;
    private Double avgScore;
    private Double approvalRate;
}
