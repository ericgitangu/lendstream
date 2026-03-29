package com.nanolend.readmodel.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Customer360DTO {

    private String customerNumber;
    private String customerName;
    private Integer totalLoans;
    private Integer activeLoans;
    private BigDecimal totalBorrowed;
    private BigDecimal totalRepaid;
    private Double avgScore;
    private Instant lastLoanDate;
    private Integer lastScore;
    private List<Map<String, Object>> creditEvolution;
}
