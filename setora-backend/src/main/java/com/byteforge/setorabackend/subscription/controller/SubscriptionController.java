package com.byteforge.setorabackend.subscription.controller;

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

@RestController
@RequestMapping("/api/subscriptions")
@RequiredArgsConstructor
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    @GetMapping("/me")
    public ResponseEntity<SubscriptionResponseDto> getMySubscription(
            @AuthenticationPrincipal Jwt jwt) {

        Integer userId = Integer.parseInt(Objects.requireNonNull(jwt.getSubject()));

        return ResponseEntity.ok(subscriptionService.getMySubscription(userId));
    }
}