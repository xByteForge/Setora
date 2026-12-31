package com.byteforge.setorabackend.subscription.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;
import java.util.Locale;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum SubscriptionPlan {
    FREE("free", 0, 2, 5, 50, 1),
    BASIC("basic", 1, 10, 20, 500, 2),
    PRO("pro", 2, 25, 60, 2000, 5),
    ENTERPRISE("enterprise", 3, 100, 200, 10000, 20);

    private final String id;
    private final int rank;
    private final int employeesLimit;
    private final int activeServicesLimit;
    private final int monthlyBookingsLimit;
    private final int businessesLimit;

    @JsonValue
    public String getId() {
        return id;
    }

    public boolean isDowngradeTo(SubscriptionPlan target) {
        return target.rank < this.rank;
    }

    public boolean isUpgradeTo(SubscriptionPlan target) {
        return target.rank > this.rank;
    }

    @JsonCreator
    public static SubscriptionPlan fromString(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Subscription plan must not be blank");
        }

        String normalized = value.trim().toLowerCase(Locale.ROOT);

        return Arrays.stream(values())
                .filter(plan -> plan.id.equals(normalized))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown subscription plan: " + value));
    }
}
