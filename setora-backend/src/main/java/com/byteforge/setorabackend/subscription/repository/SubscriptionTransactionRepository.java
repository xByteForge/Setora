
package com.byteforge.setorabackend.subscription.repository;

import com.byteforge.setorabackend.subscription.model.SubscriptionTransaction;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubscriptionTransactionRepository
        extends JpaRepository<SubscriptionTransaction, String> {

    List<SubscriptionTransaction> findByUser_IdOrderByCreatedAtDesc(Integer userId);
}
