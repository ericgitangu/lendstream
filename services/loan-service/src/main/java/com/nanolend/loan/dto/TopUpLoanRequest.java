package com.nanolend.loan.dto;

import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TopUpLoanRequest {

    @NotBlank(message = "Customer number is required")
    private String customerNumber;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "100", message = "Minimum top-up amount is 100")
    private BigDecimal amount;
}
