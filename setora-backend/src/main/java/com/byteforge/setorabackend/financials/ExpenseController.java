package com.byteforge.setorabackend.financials;

import com.byteforge.setorabackend.financials.dtos.CreateExpenseRequestDto;
import com.byteforge.setorabackend.financials.dtos.ExpenseResponseDto;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/financials/expenses")
@RequiredArgsConstructor
public class ExpenseController {

    private final ExpenseService expenseService;

    @GetMapping
    public ResponseEntity<List<ExpenseResponseDto>> getExpenses(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) Integer businessId
    ) {
        return ResponseEntity.ok(
                expenseService.getExpenses(actorId(jwt), businessId)
        );
    }

    @PostMapping
    public ResponseEntity<ExpenseResponseDto> createExpense(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateExpenseRequestDto request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(expenseService.createExpense(request, actorId(jwt)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteExpense(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable int id
    ) {
        expenseService.deleteExpense(id, actorId(jwt));
        return ResponseEntity.noContent().build();
    }

    private int actorId(Jwt jwt) {
        return Integer.parseInt(Objects.requireNonNull(jwt.getSubject()));
    }
}