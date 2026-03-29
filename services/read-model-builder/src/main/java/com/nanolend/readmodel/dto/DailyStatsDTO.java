package com.nanolend.readmodel.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DailyStatsDTO {

    private LocalDate statDate;
    private String market;
    private Integer totalLoans;
    private Integer approvedLoans;
    private Integer rejectedLoans;
    private BigDecimal totalAmount;
    private Double avgScore;
    private Double approvalRate;
}
