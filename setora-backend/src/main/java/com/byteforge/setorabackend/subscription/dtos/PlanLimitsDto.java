package com.byteforge.setorabackend.subscription.dtos;

import com.byteforge.setorabackend.subscription.model.SubscriptionPlan;

public record PlanLimitsDto(int employees, int activeServices, int monthlyBookings, int businesses) {

    public static PlanLimitsDto from(SubscriptionPlan plan) {
        return new PlanLimitsDto(
                plan.getEmployeesLimit(),
                plan.getActiveServicesLimit(),
                plan.getMonthlyBookingsLimit(),
                plan.getBusinessesLimit());
    }
}
