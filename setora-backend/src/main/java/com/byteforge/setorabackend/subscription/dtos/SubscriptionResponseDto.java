package com.byteforge.setorabackend.subscription.dtos;

import java.time.Instant;

public record SubscriptionResponseDto(
        String plan,
        String billingCycle,
        String status,
        Instant currentPeriodStart,
        Instant currentPeriodEnd,
        boolean cancelAtPeriodEnd,
        Instant canceledAt,
        String paymentMethodBrand,
        String paymentMethodLast4,
        Integer paymentMethodExpMonth,
        Integer paymentMethodExpYear
) {}