package com.byteforge.setorabackend.financials.dtos;

import com.byteforge.setorabackend.financials.ExpenseCategory;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateExpenseRequestDto(
        @NotNull
        @Positive
        Integer businessId,

        @NotNull
        ExpenseCategory category,

        @Size(max = 120)
        String description,

        @NotNull
        @DecimalMin("0.01")
        BigDecimal amount,

        @NotNull
        LocalDate date
) {}