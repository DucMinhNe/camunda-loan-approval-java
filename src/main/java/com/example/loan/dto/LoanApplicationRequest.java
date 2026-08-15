package com.example.loan.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record LoanApplicationRequest(
        @NotBlank(message = "loanId is required")
        String loanId,

        @NotBlank(message = "customerId is required")
        String customerId,

        @NotNull(message = "amount is required")
        @Positive(message = "amount must be positive")
        Long amount
) {
}
