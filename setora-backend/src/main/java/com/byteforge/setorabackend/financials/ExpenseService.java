package com.byteforge.setorabackend.financials;

import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.business.service.BusinessService;
import com.byteforge.setorabackend.financials.dtos.CreateExpenseRequestDto;
import com.byteforge.setorabackend.financials.dtos.ExpenseResponseDto;
import jakarta.persistence.EntityNotFoundException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final BusinessService businessService;

    @Transactional(readOnly = true)
    public List<ExpenseResponseDto> getExpenses(int ownerId, Integer businessId) {
        List<Expense> expenses;

        if (businessId == null) {
            expenses = expenseRepository
                    .findByBusiness_Owner_IdOrderByDateDesc(ownerId);
        } else {
            findOwnedBusiness(businessId, ownerId);

            expenses = expenseRepository
                    .findByBusiness_IdAndBusiness_Owner_IdOrderByDateDesc(
                            businessId,
                            ownerId
                    );
        }

        return expenses.stream()
                .map(ExpenseResponseDto::from)
                .toList();
    }

    @Transactional
    public ExpenseResponseDto createExpense(
            CreateExpenseRequestDto request,
            int ownerId
    ) {
        Business business = findOwnedBusiness(request.businessId(), ownerId);

        Expense expense = new Expense();
        expense.setBusiness(business);
        expense.setCategory(request.category());
        expense.setDescription(
                request.description() == null
                        ? ""
                        : request.description().trim()
        );
        expense.setAmount(request.amount());
        expense.setDate(request.date());

        return ExpenseResponseDto.from(expenseRepository.save(expense));
    }

    @Transactional
    public void deleteExpense(int expenseId, int ownerId) {
        Expense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Expense not found")
                );

        if (expense.getBusiness().getOwner().getId() != ownerId) {
            throw new AccessDeniedException(
                    "You cannot manage expenses for this business"
            );
        }

        expenseRepository.delete(expense);
    }

    private Business findOwnedBusiness(int businessId, int ownerId) {
        Business business = businessService.findById(businessId);

        if (business.getOwner().getId() != ownerId) {
            throw new AccessDeniedException(
                    "You cannot manage expenses for this business"
            );
        }

        return business;
    }
}