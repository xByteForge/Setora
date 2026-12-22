package com.byteforge.setorabackend.subscription;

import com.byteforge.setorabackend.subscription.config.StripeProperties;
import com.byteforge.setorabackend.subscription.model.Subscription;
import com.byteforge.setorabackend.subscription.repository.SubscriptionRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import com.stripe.net.Webhook;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


import java.time.Instant;

@Service
@RequiredArgsConstructor
@Slf4j
public class StripeWebhookService {

    private final StripeProperties stripeProperties;
    private final SubscriptionRepository subscriptionRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public void handleWebhook(String payload, String signature)
            throws SignatureVerificationException {

        Event event = Webhook.constructEvent(
                payload,
                signature,
                stripeProperties.getWebhookSecret()
        );

        try {
            JsonNode root = objectMapper.readTree(payload);
            JsonNode object = root.path("data").path("object");

            log.info("Received Stripe event: {}", event.getType());

            switch (event.getType()) {
                case "checkout.session.completed" ->
                        handleCheckoutCompleted(object);

                case "customer.subscription.created",
                     "customer.subscription.updated",
                     "customer.subscription.deleted" ->
                        handleSubscriptionEvent(object, event.getType());

                default -> log.debug("Ignoring Stripe event: {}", event.getType());
            }

        } catch (Exception exception) {
            log.error("Failed to process Stripe event {}", event.getId(), exception);
            throw new IllegalStateException("Stripe webhook processing failed", exception);
        }
    }

    private void handleCheckoutCompleted(JsonNode session) {
        JsonNode metadata = session.path("metadata");

        Integer userId = getUserId(metadata);
        if (userId == null) {
            log.warn("Checkout Session has no Setora user ID: {}", session.path("id").asText());
            return;
        }

        Subscription subscription = findSubscription(userId);

        String customerId = getStripeId(session.path("customer"));
        String subscriptionId = getStripeId(session.path("subscription"));

        if (customerId != null) {
            subscription.setStripeCustomerId(customerId);
        }

        if (subscriptionId != null) {
            subscription.setStripeSubscriptionId(subscriptionId);
        }

        subscription.setPlan(metadata.path("plan").asText(subscription.getPlan()));
        subscription.setBillingCycle(
                metadata.path("billing_cycle").asText(subscription.getBillingCycle())
        );

        subscriptionRepository.save(subscription);

        log.info("Linked Checkout Session to Setora user {}", userId);
    }

    private void handleSubscriptionEvent(JsonNode stripeSubscription, String eventType) {
        JsonNode metadata = stripeSubscription.path("metadata");

        Integer userId = getUserId(metadata);

        String customerId = getStripeId(stripeSubscription.path("customer"));

        Subscription subscription;

        if (userId != null) {
            subscription = findSubscription(userId);
        } else if (customerId != null) {
            subscription = subscriptionRepository.findByStripeCustomerId(customerId)
                    .orElse(null);
        } else {
            subscription = null;
        }

        if (subscription == null) {
            log.warn("Could not identify Setora user for Stripe subscription {}",
                    stripeSubscription.path("id").asText());
            return;
        }

        String stripeSubscriptionId = stripeSubscription.path("id").asText();
        String status = stripeSubscription.path("status").asText();

        subscription.setStripeSubscriptionId(stripeSubscriptionId);

        if (customerId != null) {
            subscription.setStripeCustomerId(customerId);
        }

        if ("customer.subscription.deleted".equals(eventType)) {
            subscription.setPlan("free");
            subscription.setBillingCycle(null);
            subscription.setStripePriceId(null);
            subscription.setStatus("canceled");
            subscription.setCancelAtPeriodEnd(false);
            subscription.setCanceledAt(getInstant(stripeSubscription, "canceled_at"));

        } else {
            String plan = metadata.path("plan").asText(null);
            String billingCycle = metadata.path("billing_cycle").asText(null);

            if (plan != null) {
                subscription.setPlan(plan);
            }

            if (billingCycle != null) {
                subscription.setBillingCycle(billingCycle);
            }

            subscription.setStatus(status);
            subscription.setCancelAtPeriodEnd(
                    stripeSubscription.path("cancel_at_period_end").asBoolean(false)
            );
            subscription.setCanceledAt(getInstant(stripeSubscription, "canceled_at"));

            JsonNode items = stripeSubscription.path("items").path("data");

            if (items.isArray() && !items.isEmpty()) {
                JsonNode firstItem = items.get(0);

                String priceId = firstItem.path("price").path("id").asText(null);
                if (priceId != null) {
                    subscription.setStripePriceId(priceId);
                }

                subscription.setCurrentPeriodStart(
                        getInstant(firstItem, "current_period_start")
                );
                subscription.setCurrentPeriodEnd(
                        getInstant(firstItem, "current_period_end")
                );
            } else {
                subscription.setCurrentPeriodStart(
                        getInstant(stripeSubscription, "current_period_start")
                );
                subscription.setCurrentPeriodEnd(
                        getInstant(stripeSubscription, "current_period_end")
                );
            }
        }

        subscriptionRepository.save(subscription);

        log.info("Synchronized Stripe subscription {} for Setora user {} with status {}",
                stripeSubscriptionId, subscription.getUserId(), status);
    }

    private Subscription findSubscription(Integer userId) {
        return subscriptionRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException(
                        "Subscription not found for user " + userId
                ));
    }

    private Integer getUserId(JsonNode metadata) {
        String value = metadata.path("setora_user_id").asText(null);

        if (value == null || value.isBlank()) {
            return null;
        }

        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private String getStripeId(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }

        if (node.isTextual()) {
            return node.asText();
        }

        return node.path("id").asText(null);
    }

    private Instant getInstant(JsonNode object, String field) {
        JsonNode value = object.path(field);

        if (value.isMissingNode() || value.isNull() || !value.canConvertToLong()) {
            return null;
        }

        long timestamp = value.asLong();

        return timestamp > 0 ? Instant.ofEpochSecond(timestamp) : null;
    }
}