package com.nanolend.loan.dto;

import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateLoanRequest {

    @NotBlank(message = "Customer number is required")
    private String customerNumber;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "100", message = "Minimum loan amount is 100")
    @DecimalMax(value = "50000", message = "Maximum loan amount is 50000")
    private BigDecimal amount;
}
