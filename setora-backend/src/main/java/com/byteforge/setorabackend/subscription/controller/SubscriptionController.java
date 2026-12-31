package com.byteforge.setorabackend.subscription.controller;

import com.byteforge.setorabackend.subscription.*;
import com.byteforge.setorabackend.subscription.dtos.*;
import com.stripe.exception.StripeException;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/subscriptions")
@RequiredArgsConstructor
public class SubscriptionController {

    private final SubscriptionService subscriptionService;
    private final SubscriptionUsageService subscriptionUsageService;
    private final StripeCheckoutService stripeCheckoutService;
    private final StripeBillingPortalService stripeBillingPortalService;
    private final StripeSubscriptionManagementService stripeSubscriptionManagementService;
    private final SubscriptionPlansService subscriptionPlansService;

    @GetMapping("/me")
    public ResponseEntity<SubscriptionResponseDto> getMySubscription(@AuthenticationPrincipal Jwt jwt) {

        Integer userId = Integer.parseInt(Objects.requireNonNull(jwt.getSubject()));

        return ResponseEntity.ok(subscriptionService.getMySubscription(userId));
    }

    @GetMapping("/usage")
    public ResponseEntity<SubscriptionUsageResponseDto> getMyUsage(@AuthenticationPrincipal Jwt jwt) {

        Integer userId = Integer.parseInt(Objects.requireNonNull(jwt.getSubject()));

        return ResponseEntity.ok(subscriptionUsageService.getMyUsage(userId));
    }

    @PostMapping("/checkout")
    public ResponseEntity<CheckoutSessionResponseDto> createCheckoutSession(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateCheckoutSessionRequestDto request) {

        Integer userId = Integer.parseInt(jwt.getSubject());

        return ResponseEntity.ok(stripeCheckoutService.createCheckoutSession(userId, request));
    }

    @GetMapping("/transactions")
    public ResponseEntity<List<SubscriptionTransactionResponseDto>> getMyTransactions(
            @AuthenticationPrincipal Jwt jwt) {

        Integer userId = Integer.parseInt(jwt.getSubject());

        return ResponseEntity.ok(subscriptionService.getMyTransactions(userId));
    }

    @PostMapping("/portal")
    public ResponseEntity<Map<String, String>> createPortalSession(@AuthenticationPrincipal Jwt jwt)
            throws StripeException {

        Integer userId = Integer.parseInt(jwt.getSubject());

        String portalUrl = stripeBillingPortalService.createPortalSession(userId);

        return ResponseEntity.ok(Map.of("portalUrl", portalUrl));
    }

    @PostMapping("/cancel")
    public ResponseEntity<Void> cancelSubscription(@AuthenticationPrincipal Jwt jwt) throws StripeException {

        Integer userId = Integer.parseInt(jwt.getSubject());

        stripeSubscriptionManagementService.cancelSubscription(userId);

        return ResponseEntity.ok().build();
    }

    @PostMapping("/reactivate")
    public ResponseEntity<Void> reactivateSubscription(@AuthenticationPrincipal Jwt jwt) throws StripeException {

        Integer userId = Integer.parseInt(jwt.getSubject());

        stripeSubscriptionManagementService.reactivateSubscription(userId);

        return ResponseEntity.ok().build();
    }

    @PostMapping("/change-plan")
    public ResponseEntity<Void> changePlan(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateCheckoutSessionRequestDto request)
            throws StripeException {

        Integer userId = Integer.parseInt(jwt.getSubject());

        stripeSubscriptionManagementService.changePlan(userId, request.plan(), request.billingCycle());

        return ResponseEntity.ok().build();
    }

    @GetMapping("/plans")
    public ResponseEntity<List<SubscriptionPlanPricesResponseDto>> getPlans() throws StripeException {
        return ResponseEntity.ok(subscriptionPlansService.getPlans());
    }
}
