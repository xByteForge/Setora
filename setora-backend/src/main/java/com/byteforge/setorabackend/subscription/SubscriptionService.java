package com.byteforge.setorabackend.subscription;

import com.byteforge.setorabackend.subscription.dtos.SubscriptionResponseDto;
import com.byteforge.setorabackend.subscription.model.Subscription;
import com.byteforge.setorabackend.subscription.repository.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SubscriptionService {

    private final SubscriptionRepository subscriptionRepository;

    @Transactional(readOnly = true)
    public SubscriptionResponseDto getMySubscription(Integer userId) {
        Subscription subscription = subscriptionRepository.findById(userId)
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
                subscription.getPaymentMethodExpYear()
        );
    }
}