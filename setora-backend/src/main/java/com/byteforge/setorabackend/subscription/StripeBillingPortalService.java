package com.byteforge.setorabackend.subscription;

import com.byteforge.setorabackend.subscription.config.StripeProperties;
import com.byteforge.setorabackend.subscription.repository.SubscriptionRepository;
import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.param.billingportal.SessionCreateParams;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class StripeBillingPortalService {

    private final StripeClient stripeClient;
    private final StripeProperties stripeProperties;
    private final SubscriptionRepository subscriptionRepository;

    @Transactional(readOnly = true)
    public String createPortalSession(Integer userId) throws StripeException {
        var subscription = subscriptionRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException("Subscription not found"));

        String customerId = subscription.getStripeCustomerId();

        if (customerId == null || customerId.isBlank()) {
            throw new IllegalStateException("No Stripe customer exists for this user");
        }

        SessionCreateParams params = SessionCreateParams.builder()
                .setCustomer(customerId)
                .setReturnUrl(stripeProperties.getPortal().getReturnUrl())
                .build();

        return stripeClient.v1()
                .billingPortal()
                .sessions()
                .create(params)
                .getUrl();
    }
}