package com.byteforge.setorabackend.subscription.controller;

import com.byteforge.setorabackend.subscription.StripeCheckoutService;
import com.byteforge.setorabackend.subscription.SubscriptionService;
import com.byteforge.setorabackend.subscription.dtos.SubscriptionResponseDto;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.byteforge.setorabackend.subscription.dtos.CheckoutSessionResponseDto;
import com.byteforge.setorabackend.subscription.dtos.CreateCheckoutSessionRequestDto;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import com.byteforge.setorabackend.subscription.dtos.SubscriptionTransactionResponseDto;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import java.util.List;

@RestController
@RequestMapping("/api/subscriptions")
@RequiredArgsConstructor
public class SubscriptionController {

    private final SubscriptionService subscriptionService;
    private final StripeCheckoutService stripeCheckoutService;

    @GetMapping("/me")
    public ResponseEntity<SubscriptionResponseDto> getMySubscription(
            @AuthenticationPrincipal Jwt jwt) {

        Integer userId = Integer.parseInt(Objects.requireNonNull(jwt.getSubject()));

        return ResponseEntity.ok(subscriptionService.getMySubscription(userId));
    }

    @PostMapping("/checkout")
    public ResponseEntity<CheckoutSessionResponseDto> createCheckoutSession(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateCheckoutSessionRequestDto request) {

        Integer userId = Integer.parseInt(jwt.getSubject());

        return ResponseEntity.ok(
                stripeCheckoutService.createCheckoutSession(userId, request)
        );
    }

    @GetMapping("/transactions")
    public ResponseEntity<List<SubscriptionTransactionResponseDto>> getMyTransactions(
            @AuthenticationPrincipal Jwt jwt) {

        Integer userId = Integer.parseInt(jwt.getSubject());

        return ResponseEntity.ok(subscriptionService.getMyTransactions(userId));
    }
}