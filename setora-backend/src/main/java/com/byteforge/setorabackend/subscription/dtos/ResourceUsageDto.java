package com.byteforge.setorabackend.subscription.dtos;

import com.byteforge.setorabackend.subscription.model.SubscriptionPlan;

public record ResourceUsageDto(long employees, long activeServices, long monthlyBookings, long businesses) {

    public boolean exceeds(SubscriptionPlan plan) {
        return employees > plan.getEmployeesLimit()
                || activeServices > plan.getActiveServicesLimit()
                || monthlyBookings > plan.getMonthlyBookingsLimit()
                || businesses > plan.getBusinessesLimit();
    }
}
