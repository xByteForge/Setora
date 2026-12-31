package com.byteforge.setorabackend.subscription.dtos;

import java.math.BigDecimal;

public record SubscriptionPlanPricesResponseDto(
        String id, BigDecimal monthlyPrice, BigDecimal yearlyPrice, String currency, PlanLimitsDto limits) {}
