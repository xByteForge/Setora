package com.byteforge.setorabackend.subscription;

import com.byteforge.setorabackend.subscription.config.StripeProperties;
import com.byteforge.setorabackend.subscription.dtos.CheckoutSessionResponseDto;
import com.byteforge.setorabackend.subscription.dtos.CreateCheckoutSessionRequestDto;
import com.byteforge.setorabackend.subscription.model.Subscription;
import com.byteforge.setorabackend.subscription.repository.SubscriptionRepository;
import com.byteforge.setorabackend.user.User;
import com.byteforge.setorabackend.user.UserService;
import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.Customer;
import com.stripe.model.checkout.Session;
import com.stripe.param.CustomerCreateParams;
import com.stripe.param.checkout.SessionCreateParams;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Slf4j
public class StripeCheckoutService {

    private final StripeClient stripeClient;
    private final StripeProperties stripeProperties;
    private final SubscriptionRepository subscriptionRepository;
    private final UserService userService;

    @Transactional
    public CheckoutSessionResponseDto createCheckoutSession(
            Integer userId,
            CreateCheckoutSessionRequestDto request) {

        String plan = request.plan().toLowerCase();
        String billingCycle = request.billingCycle().toLowerCase();

        String priceId = getPriceId(plan, billingCycle);

        Subscription subscription = subscriptionRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException("Subscription not found"));

        if (subscription.getStripeSubscriptionId() != null
                && !subscription.getStatus().equals("canceled")
                && !subscription.getStatus().equals("incomplete_expired")) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "You already have an active or pending Stripe subscription"
            );
        }

        User user = userService.findActiveUserById(userId);

        try {
            String customerId = subscription.getStripeCustomerId();

            if (customerId == null) {
                CustomerCreateParams customerParams = CustomerCreateParams.builder()
                        .setEmail(user.getEmail())
                        .putMetadata("setora_user_id", userId.toString())
                        .build();

                Customer customer = stripeClient.v1().customers().create(customerParams);
                customerId = customer.getId();

                subscription.setStripeCustomerId(customerId);
                subscriptionRepository.save(subscription);

                log.info("Created Stripe customer {} for Setora user {}", customerId, userId);
            }

            SessionCreateParams sessionParams = SessionCreateParams.builder()
                    .setMode(SessionCreateParams.Mode.SUBSCRIPTION)
                    .setCustomer(customerId)
                    .setClientReferenceId(userId.toString())
                    .setSuccessUrl(stripeProperties.getCheckout().getSuccessUrl())
                    .setCancelUrl(stripeProperties.getCheckout().getCancelUrl())
                    .addLineItem(
                            SessionCreateParams.LineItem.builder()
                                    .setPrice(priceId)
                                    .setQuantity(1L)
                                    .build()
                    )
                    .putMetadata("setora_user_id", userId.toString())
                    .putMetadata("plan", plan)
                    .putMetadata("billing_cycle", billingCycle)
                    .setSubscriptionData(
                            SessionCreateParams.SubscriptionData.builder()
                                    .putMetadata("setora_user_id", userId.toString())
                                    .putMetadata("plan", plan)
                                    .putMetadata("billing_cycle", billingCycle)
                                    .build()
                    )
                    .build();

            Session session = stripeClient.v1().checkout().sessions().create(sessionParams);

            log.info("Created Stripe Checkout Session {} for Setora user {}", session.getId(), userId);

            return new CheckoutSessionResponseDto(session.getUrl());

        } catch (StripeException exception) {
            log.error("Stripe Checkout creation failed for user {}", userId, exception);

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Unable to create Stripe Checkout Session"
            );
        }
    }

    private String getPriceId(String plan, String billingCycle) {
        StripeProperties.Prices prices = stripeProperties.getPrices();

        return switch (plan + "-" + billingCycle) {
            case "basic-monthly" -> prices.getBasicMonthly();
            case "basic-yearly" -> prices.getBasicYearly();
            case "pro-monthly" -> prices.getProMonthly();
            case "pro-yearly" -> prices.getProYearly();
            case "enterprise-monthly" -> prices.getEnterpriseMonthly();
            case "enterprise-yearly" -> prices.getEnterpriseYearly();
            default -> throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid subscription plan or billing cycle"
            );
        };
    }
}