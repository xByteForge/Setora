package com.byteforge.setorabackend.subscription;

import com.byteforge.setorabackend.subscription.dtos.SubscriptionResponseDto;
import com.byteforge.setorabackend.subscription.dtos.SubscriptionTransactionResponseDto;
import com.byteforge.setorabackend.subscription.model.Subscription;
import com.byteforge.setorabackend.subscription.repository.SubscriptionRepository;
import com.byteforge.setorabackend.subscription.repository.SubscriptionTransactionRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SubscriptionService {

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionTransactionRepository subscriptionTransactionRepository;

    @Transactional(readOnly = true)
    public SubscriptionResponseDto getMySubscription(Integer userId) {
        Subscription subscription = subscriptionRepository
                .findById(userId)
                .orElseThrow(() -> new IllegalStateException("Subscription not found"));

        return new SubscriptionResponseDto(
                subscription.getPlan(),
                subscription.getBillingCycle(),
                subscription.getStatus(),
                subscription.getCurrentPeriodStart(),
                subscription.getCurrentPeriodEnd(),
                subscription.isCancelAtPeriodEnd(),
                subscription.getCanceledAt(),
                subscription.getPaymentMethodBrand(),
                subscription.getPaymentMethodLast4(),
                subscription.getPaymentMethodExpMonth(),
                subscription.getPaymentMethodExpYear());
    }

    public List<SubscriptionTransactionResponseDto> getMyTransactions(Integer userId) {
        return subscriptionTransactionRepository.findByUser_IdOrderByCreatedAtDesc(userId).stream()
                .map(transaction -> new SubscriptionTransactionResponseDto(
                        transaction.getStripeInvoiceId(),
                        transaction.getAmount(),
                        transaction.getCurrency(),
                        transaction.getStatus(),
                        transaction.getBillingReason(),
                        transaction.getPlan(),
                        transaction.getBillingCycle(),
                        transaction.getInvoiceUrl(),
                        transaction.getInvoicePdfUrl(),
                        transaction.getPeriodStart(),
                        transaction.getPeriodEnd(),
                        transaction.getCreatedAt()))
                .toList();
    }
}
