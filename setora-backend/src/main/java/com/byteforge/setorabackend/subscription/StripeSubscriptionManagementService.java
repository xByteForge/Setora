package com.byteforge.setorabackend.subscription;

import com.byteforge.setorabackend.subscription.config.StripeProperties;
import com.byteforge.setorabackend.subscription.model.Subscription;
import com.byteforge.setorabackend.subscription.model.SubscriptionPlan;
import com.byteforge.setorabackend.subscription.repository.SubscriptionRepository;
import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.SubscriptionItem;
import com.stripe.param.SubscriptionUpdateParams;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class StripeSubscriptionManagementService {

    private final StripeClient stripeClient;
    private final StripeProperties stripeProperties;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionUsageService subscriptionUsageService;

    @Transactional
    public void cancelSubscription(Integer userId) throws StripeException {
        Subscription subscription = getSubscription(userId);

        if ("canceled".equals(subscription.getStatus())) {
            throw new IllegalStateException("Subscription is already canceled");
        }

        if (subscription.isCancelAtPeriodEnd()) {
            throw new IllegalStateException("Subscription is already scheduled for cancellation");
        }

        updateCancellation(subscription, true);
    }

    @Transactional
    public void reactivateSubscription(Integer userId) throws StripeException {
        Subscription subscription = getSubscription(userId);

        if (!subscription.isCancelAtPeriodEnd()) {
            throw new IllegalStateException("Subscription is not scheduled for cancellation");
        }

        updateCancellation(subscription, false);
    }

    @Transactional
    public void changePlan(Integer userId, String requestedPlan, String requestedBillingCycle) throws StripeException {

        Subscription subscription = getSubscription(userId);

        if ("canceled".equals(subscription.getStatus())) {
            throw new IllegalStateException("Cannot change a canceled subscription");
        }

        String plan = requestedPlan.toLowerCase(Locale.ROOT);
        String billingCycle = requestedBillingCycle.toLowerCase(Locale.ROOT);
        String priceId = getPriceId(plan, billingCycle);

        SubscriptionPlan currentPlan = SubscriptionPlan.fromString(subscription.getPlan());
        SubscriptionPlan targetPlan = SubscriptionPlan.fromString(plan);
        subscriptionUsageService.validatePlanDowngrade(userId, currentPlan, targetPlan);

        com.stripe.model.Subscription stripeSubscription =
                stripeClient.v1().subscriptions().retrieve(subscription.getStripeSubscriptionId());

        List<SubscriptionItem> items = stripeSubscription.getItems().getData();

        if (items == null || items.isEmpty()) {
            throw new IllegalStateException("Stripe subscription has no subscription items");
        }

        SubscriptionUpdateParams params = SubscriptionUpdateParams.builder()
                .addItem(SubscriptionUpdateParams.Item.builder()
                        .setId(items.get(0).getId())
                        .setPrice(priceId)
                        .build())
                .setProrationBehavior(SubscriptionUpdateParams.ProrationBehavior.ALWAYS_INVOICE)
                .putMetadata("plan", plan)
                .putMetadata("billing_cycle", billingCycle)
                .build();

        stripeClient.v1().subscriptions().update(subscription.getStripeSubscriptionId(), params);

        subscription.setPlan(plan);
        subscription.setBillingCycle(billingCycle);
        subscription.setStripePriceId(priceId);
        subscriptionRepository.save(subscription);
    }

    private void updateCancellation(Subscription subscription, boolean cancel) throws StripeException {
        SubscriptionUpdateParams params =
                SubscriptionUpdateParams.builder().setCancelAtPeriodEnd(cancel).build();

        stripeClient.v1().subscriptions().update(subscription.getStripeSubscriptionId(), params);

        subscription.setCancelAtPeriodEnd(cancel);
        subscriptionRepository.save(subscription);
    }

    private Subscription getSubscription(Integer userId) {
        Subscription subscription = subscriptionRepository
                .findById(userId)
                .orElseThrow(() -> new IllegalStateException("Subscription not found"));

        if (subscription.getStripeSubscriptionId() == null) {
            throw new IllegalStateException("No Stripe subscription exists");
        }

        return subscription;
    }

    private String getPriceId(String plan, String billingCycle) {
        StripeProperties.Prices prices = stripeProperties.getPrices();

        String priceId =
                switch (plan + "-" + billingCycle) {
                    case "basic-monthly" -> prices.getBasicMonthly();
                    case "basic-yearly" -> prices.getBasicYearly();
                    case "pro-monthly" -> prices.getProMonthly();
                    case "pro-yearly" -> prices.getProYearly();
                    case "enterprise-monthly" -> prices.getEnterpriseMonthly();
                    case "enterprise-yearly" -> prices.getEnterpriseYearly();
                    default ->
                        throw new ResponseStatusException(
                                HttpStatus.BAD_REQUEST, "Invalid subscription plan or billing cycle");
                };

        if (priceId == null || priceId.isBlank()) {
            throw new IllegalStateException("Stripe price ID is not configured for " + plan + "-" + billingCycle);
        }

        return priceId;
    }
}
