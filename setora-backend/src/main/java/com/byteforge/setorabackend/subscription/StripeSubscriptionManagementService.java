package com.byteforge.setorabackend.subscription;

import com.byteforge.setorabackend.subscription.model.Subscription;
import com.byteforge.setorabackend.subscription.repository.SubscriptionRepository;
import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.param.SubscriptionUpdateParams;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class StripeSubscriptionManagementService {

    private final StripeClient stripeClient;
    private final SubscriptionRepository subscriptionRepository;

    public void cancelSubscription(Integer userId) throws StripeException {
        Subscription subscription = getSubscription(userId);

        if ("canceled".equals(subscription.getStatus())) {
            throw new IllegalStateException("Subscription is already canceled");
        }

        if (subscription.isCancelAtPeriodEnd()) {
            throw new IllegalStateException("Subscription is already scheduled for cancellation");
        }

        updateCancellation(subscription.getStripeSubscriptionId(), true);
    }

    public void reactivateSubscription(Integer userId) throws StripeException {
        Subscription subscription = getSubscription(userId);

        if (!subscription.isCancelAtPeriodEnd()) {
            throw new IllegalStateException("Subscription is not scheduled for cancellation");
        }

        updateCancellation(subscription.getStripeSubscriptionId(), false);
    }

    private Subscription getSubscription(Integer userId) {
        Subscription subscription = subscriptionRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException("Subscription not found"));

        if (subscription.getStripeSubscriptionId() == null) {
            throw new IllegalStateException("No Stripe subscription exists");
        }

        return subscription;
    }

    private void updateCancellation(String subscriptionId, boolean cancel)
            throws StripeException {

        SubscriptionUpdateParams params = SubscriptionUpdateParams.builder()
                .setCancelAtPeriodEnd(cancel)
                .build();

        stripeClient.v1()
                .subscriptions()
                .update(subscriptionId, params);
    }
}