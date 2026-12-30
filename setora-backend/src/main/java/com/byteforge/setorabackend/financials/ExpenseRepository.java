package com.byteforge.setorabackend.financials;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExpenseRepository extends JpaRepository<Expense, Integer> {

    List<Expense> findByBusiness_Owner_IdOrderByDateDesc(int ownerId);

    List<Expense> findByBusiness_IdAndBusiness_Owner_IdOrderByDateDesc(
            int businessId,
            int ownerId
    );
}