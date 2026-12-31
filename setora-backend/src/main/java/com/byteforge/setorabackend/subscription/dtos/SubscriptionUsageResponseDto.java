package com.byteforge.setorabackend.subscription.dtos;

import com.byteforge.setorabackend.subscription.model.SubscriptionPlan;

public record SubscriptionUsageResponseDto(SubscriptionPlan plan, ResourceUsageDto usage, PlanLimitsDto limits) {}
