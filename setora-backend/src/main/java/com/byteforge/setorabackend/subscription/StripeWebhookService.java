package com.byteforge.setorabackend.subscription;

import com.byteforge.setorabackend.subscription.config.StripeProperties;
import com.byteforge.setorabackend.subscription.model.Subscription;
import com.byteforge.setorabackend.subscription.model.SubscriptionTransaction;
import com.byteforge.setorabackend.subscription.repository.SubscriptionRepository;
import com.byteforge.setorabackend.subscription.repository.SubscriptionTransactionRepository;
import com.byteforge.setorabackend.user.UserService;
import com.stripe.StripeClient;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import com.stripe.model.Invoice;
import com.stripe.net.Webhook;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

@Service
@RequiredArgsConstructor
@Slf4j
public class StripeWebhookService {

    private final StripeProperties stripeProperties;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionTransactionRepository transactionRepository;
    private final ObjectMapper objectMapper;
    private final StripeClient stripeClient;
    private final JdbcTemplate jdbcTemplate;
    private final EntityManager entityManager;
    private final UserService userService;

    @Transactional
    public void handleWebhook(String payload, String signature) throws SignatureVerificationException {

        Event event = Webhook.constructEvent(payload, signature, stripeProperties.getWebhookSecret());

        try {
            int inserted = jdbcTemplate.update("""
                    INSERT INTO stripe_webhook_events (event_id, event_type)
                    VALUES (?, ?)
                    ON CONFLICT (event_id) DO NOTHING
                    """, event.getId(), event.getType());

            if (inserted == 0) {
                log.info("Ignoring duplicate Stripe event: {}", event.getId());
                return;
            }

            JsonNode root = objectMapper.readTree(payload);
            JsonNode object = root.path("data").path("object");

            Instant eventCreatedAt = Instant.ofEpochSecond(event.getCreated());

            log.info("Received Stripe event: {}", event.getType());

            switch (event.getType()) {
                case "checkout.session.completed" -> handleCheckoutCompleted(object, eventCreatedAt);

                case "customer.subscription.created",
                        "customer.subscription.updated",
                        "customer.subscription.deleted" ->
                    handleSubscriptionEvent(object, event.getType(), eventCreatedAt);

                case "invoice.created",
                        "invoice.finalized",
                        "invoice.paid",
                        "invoice.payment_succeeded",
                        "invoice.payment_failed",
                        "invoice.marked_uncollectible",
                        "invoice.voided" -> handleInvoiceEvent(object, event.getType());

                case "invoice_payment.paid" -> handleInvoicePaymentPaid(object);

                default -> log.debug("Ignoring Stripe event: {}", event.getType());
            }

        } catch (Exception exception) {
            log.error("Failed to process Stripe event {}", event.getId(), exception);
            throw new IllegalStateException("Stripe webhook processing failed", exception);
        }
    }

    private void handleCheckoutCompleted(JsonNode session, Instant eventCreatedAt) throws Exception {

        JsonNode metadata = session.path("metadata");

        Integer userId = getUserId(metadata);

        if (userId == null) {
            log.warn(
                    "Checkout Session has no Setora user ID: {}",
                    session.path("id").asText());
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

        String plan = metadata.path("plan").asText(null);
        String billingCycle = metadata.path("billing_cycle").asText(null);

        if (plan != null) {
            subscription.setPlan(plan);
        }

        if (billingCycle != null) {
            subscription.setBillingCycle(billingCycle);
        }

        subscriptionRepository.saveAndFlush(subscription);

        log.info(
                "Linked Checkout Session to Setora user {}. Customer: {}, Subscription: {}",
                userId,
                customerId,
                subscriptionId);

        /*
         * Checkout completion can arrive before or without the subscription
         * event. Retrieve the actual subscription so the local record is
         * populated immediately with its current Stripe state.
         */
        if (subscriptionId != null) {
            com.stripe.model.Subscription stripeSubscription =
                    stripeClient.v1().subscriptions().retrieve(subscriptionId);

            JsonNode subscriptionJson = objectMapper.readTree(stripeSubscription.toJson());

            handleSubscriptionEvent(subscriptionJson, "customer.subscription.updated", eventCreatedAt);
        }
    }

    private void handleSubscriptionEvent(JsonNode stripeSubscription, String eventType, Instant eventCreatedAt)
            throws Exception {

        JsonNode metadata = stripeSubscription.path("metadata");

        Integer userId = getUserId(metadata);
        String customerId = getStripeId(stripeSubscription.path("customer"));

        Subscription subscription;

        if (userId != null) {
            subscription = findSubscription(userId);
        } else if (customerId != null) {
            subscription =
                    subscriptionRepository.findByStripeCustomerId(customerId).orElse(null);
        } else {
            subscription = null;
        }

        if (subscription == null) {
            log.warn(
                    "Could not identify Setora user for Stripe subscription {}",
                    stripeSubscription.path("id").asText());
            return;
        }

        entityManager.refresh(subscription, LockModeType.PESSIMISTIC_WRITE);

        Instant latestEvent = subscription.getLatestStripeEventCreatedAt();

        if (latestEvent != null && eventCreatedAt.isBefore(latestEvent)) {
            log.info(
                    "Ignoring outdated Stripe subscription event {} for subscription {}",
                    eventType,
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

            syncPeriod(subscription, stripeSubscription);

            subscription.setPaymentMethodBrand(null);
            subscription.setPaymentMethodLast4(null);
            subscription.setPaymentMethodExpMonth(null);
            subscription.setPaymentMethodExpYear(null);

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
                    stripeSubscription.path("cancel_at_period_end").asBoolean(false));

            subscription.setCanceledAt(getInstant(stripeSubscription, "canceled_at"));

            syncPrice(subscription, stripeSubscription);
            syncPeriod(subscription, stripeSubscription);
            syncPaymentMethod(subscription, stripeSubscription);
        }

        subscription.setLatestStripeEventCreatedAt(eventCreatedAt);

        subscriptionRepository.save(subscription);

        log.info(
                "Synchronized Stripe subscription {} for Setora user {} with status {}",
                stripeSubscriptionId,
                subscription.getUserId(),
                status);
    }

    private void syncPrice(Subscription subscription, JsonNode stripeSubscription) {
        JsonNode items = stripeSubscription.path("items").path("data");

        if (items.isArray() && !items.isEmpty()) {
            String priceId = items.get(0).path("price").path("id").asText(null);

            if (priceId != null) {
                subscription.setStripePriceId(priceId);
            }
        }
    }

    private void syncPeriod(Subscription subscription, JsonNode stripeSubscription) {
        JsonNode items = stripeSubscription.path("items").path("data");

        Instant periodStart = null;
        Instant periodEnd = null;

        if (items.isArray() && !items.isEmpty()) {
            JsonNode firstItem = items.get(0);

            periodStart = getInstant(firstItem, "current_period_start");
            periodEnd = getInstant(firstItem, "current_period_end");
        }

        if (periodStart == null) {
            periodStart = getInstant(stripeSubscription, "current_period_start");
        }

        if (periodEnd == null) {
            periodEnd = getInstant(stripeSubscription, "current_period_end");
        }

        subscription.setCurrentPeriodStart(periodStart);
        subscription.setCurrentPeriodEnd(periodEnd);
    }

    private void handleInvoicePaymentPaid(JsonNode payment) throws Exception {
        String invoiceId = payment.path("invoice").asText(null);

        if (invoiceId == null || invoiceId.isBlank()) {
            throw new IllegalStateException("Invoice payment has no invoice ID");
        }

        log.info("Retrieving Stripe invoice {} for paid invoice payment", invoiceId);

        Invoice stripeInvoice = stripeClient.v1().invoices().retrieve(invoiceId);

        JsonNode invoiceJson = objectMapper.readTree(stripeInvoice.toJson());

        if (!(invoiceJson instanceof ObjectNode invoice)) {
            throw new IllegalStateException("Could not parse Stripe invoice " + invoiceId);
        }

        String paymentIntentId = payment.path("payment").path("payment_intent").asText(null);

        if (paymentIntentId != null) {
            invoice.put("payment_intent", paymentIntentId);
        }

        invoice.put("status", "paid");

        handleInvoiceEvent(invoice, "invoice.paid");
    }

    private void handleInvoiceEvent(JsonNode invoice, String eventType) {
        String invoiceId = invoice.path("id").asText(null);
        String customerId = getStripeId(invoice.path("customer"));

        if (invoiceId == null || customerId == null) {
            throw new IllegalStateException("Stripe invoice is missing its ID or customer ID");
        }

        Subscription subscription = subscriptionRepository
                .findByStripeCustomerId(customerId)
                .orElseThrow(() ->
                        new IllegalStateException("No Setora subscription found for Stripe customer " + customerId));

        SubscriptionTransaction transaction =
                transactionRepository.findById(invoiceId).orElseGet(SubscriptionTransaction::new);

        String status =
                switch (eventType) {
                    case "invoice.paid", "invoice.payment_succeeded" -> "paid";
                    case "invoice.payment_failed" -> "open";
                    case "invoice.marked_uncollectible" -> "uncollectible";
                    case "invoice.voided" -> "void";
                    default -> invoice.path("status").asText("draft");
                };

        if ("paid".equals(transaction.getStatus()) && !"paid".equals(status)) {
            log.info("Ignoring outdated invoice event {} for paid invoice {}", eventType, invoiceId);
            return;
        }

        long amount = "paid".equals(status)
                ? getLong(invoice, "amount_paid", getLong(invoice, "total", 0))
                : getLong(invoice, "amount_due", getLong(invoice, "total", 0));

        String currency = invoice.path("currency").asText(null);

        if (currency == null) {
            throw new IllegalStateException("Stripe invoice has no currency: " + invoiceId);
        }

        // Prefer the metadata captured on the invoice's subscription details.
        String plan = getInvoiceMetadata(invoice, "plan");
        String billingCycle = getInvoiceMetadata(invoice, "billing_cycle");

        transaction.setStripeInvoiceId(invoiceId);
        transaction.setUser(subscription.getUser());
        transaction.setAmount(amount);
        transaction.setCurrency(currency);
        transaction.setStatus(status);
        transaction.setBillingReason(invoice.path("billing_reason").asText(null));
        transaction.setStripePaymentIntentId(getStripeId(invoice.path("payment_intent")));
        transaction.setInvoiceUrl(invoice.path("hosted_invoice_url").asText(null));
        transaction.setInvoicePdfUrl(invoice.path("invoice_pdf").asText(null));
        transaction.setPeriodStart(getInvoicePeriod(invoice, "start"));
        transaction.setPeriodEnd(getInvoicePeriod(invoice, "end"));

        // Preserve the original snapshot when subsequent events update this invoice.
        if (transaction.getPlan() == null) {
            transaction.setPlan(plan != null ? plan : subscription.getPlan());
        }

        if (transaction.getBillingCycle() == null) {
            transaction.setBillingCycle(billingCycle != null ? billingCycle : subscription.getBillingCycle());
        }

        transactionRepository.save(transaction);

        log.info(
                "Synchronized Stripe invoice {} for Setora user {} with status {}",
                invoiceId,
                subscription.getUserId(),
                status);
    }

    private String getInvoiceMetadata(JsonNode invoice, String key) {
        // Current Stripe invoice structure.
        String value = invoice.path("parent")
                .path("subscription_details")
                .path("metadata")
                .path(key)
                .asText(null);

        if (value != null && !value.isBlank()) {
            return value;
        }

        // Compatibility with older Stripe invoice structures.
        value = invoice.path("subscription_details").path("metadata").path(key).asText(null);

        return value == null || value.isBlank() ? null : value;
    }

    private void syncPaymentMethod(Subscription subscription, JsonNode stripeSubscription) throws Exception {

        String paymentMethodId = getStripeId(stripeSubscription.path("default_payment_method"));

        /*
         * Stripe subscriptions can inherit their payment method from the
         * customer's invoice settings instead of defining one directly.
         */
        if (paymentMethodId == null) {
            String customerId = getStripeId(stripeSubscription.path("customer"));

            if (customerId != null) {
                com.stripe.model.Customer customer =
                        stripeClient.v1().customers().retrieve(customerId);

                JsonNode customerJson = objectMapper.readTree(customer.toJson());

                paymentMethodId =
                        getStripeId(customerJson.path("invoice_settings").path("default_payment_method"));
            }
        }

        if (paymentMethodId == null) {
            subscription.setPaymentMethodBrand(null);
            subscription.setPaymentMethodLast4(null);
            subscription.setPaymentMethodExpMonth(null);
            subscription.setPaymentMethodExpYear(null);

            log.info("No default payment method configured for Setora user {}", subscription.getUserId());

            return;
        }

        com.stripe.model.PaymentMethod paymentMethod =
                stripeClient.v1().paymentMethods().retrieve(paymentMethodId);

        JsonNode paymentMethodJson = objectMapper.readTree(paymentMethod.toJson());

        JsonNode card = paymentMethodJson.path("card");

        if (card.isMissingNode() || card.isNull()) {
            log.info(
                    "Default payment method {} is not a card for Setora user {}",
                    paymentMethodId,
                    subscription.getUserId());
            return;
        }

        subscription.setPaymentMethodBrand(card.path("brand").asText(null));

        subscription.setPaymentMethodLast4(card.path("last4").asText(null));

        subscription.setPaymentMethodExpMonth(card.path("exp_month").asInt());

        subscription.setPaymentMethodExpYear(card.path("exp_year").asInt());

        log.info("Synchronized payment method for Setora user {}", subscription.getUserId());
    }

    private Subscription findSubscription(Integer userId) {
        return subscriptionRepository.findById(userId).orElseGet(() -> {
            var user = userService.findById(userId);
            userService.ensureDefaultSubscription(user);

            return subscriptionRepository
                    .findById(userId)
                    .orElseThrow(() ->
                            new IllegalStateException("Could not create default subscription for user " + userId));
        });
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
        if (node == null || node.isNull() || node.isMissingNode()) {
            return null;
        }

        if (node.isTextual()) {
            return node.asText();
        }

        return node.path("id").asText(null);
    }

    private long getLong(JsonNode object, String field, long defaultValue) {
        JsonNode value = object.path(field);

        return value.isMissingNode() || value.isNull() || !value.canConvertToLong() ? defaultValue : value.asLong();
    }

    private Instant getInvoicePeriod(JsonNode invoice, String field) {
        Instant period = getInstant(invoice, "period_" + field);

        if (period != null) {
            return period;
        }

        JsonNode lines = invoice.path("lines").path("data");

        if (lines.isArray() && !lines.isEmpty()) {
            return getInstant(lines.get(0).path("period"), field);
        }

        return null;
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
