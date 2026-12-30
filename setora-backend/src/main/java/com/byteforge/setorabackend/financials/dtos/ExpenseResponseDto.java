package com.byteforge.setorabackend.financials.dtos;

import com.byteforge.setorabackend.financials.Expense;
import com.byteforge.setorabackend.financials.ExpenseCategory;
import java.math.BigDecimal;
import java.time.LocalDate;

public record ExpenseResponseDto(
        int id,
        int businessId,
        ExpenseCategory category,
        String description,
        BigDecimal amount,
        LocalDate date
) {
    public static ExpenseResponseDto from(Expense expense) {
        return new ExpenseResponseDto(
                expense.getId(),
                expense.getBusiness().getId(),
                expense.getCategory(),
                expense.getDescription(),
                expense.getAmount(),
                expense.getDate()
        );
    }
}