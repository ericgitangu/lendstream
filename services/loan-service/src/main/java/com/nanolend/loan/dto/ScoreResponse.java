package com.nanolend.loan.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class ScoreResponse {

    private Integer score;
    private BigDecimal limitAmount;
    private Boolean exclusion;
    private String exclusionReason;
}
