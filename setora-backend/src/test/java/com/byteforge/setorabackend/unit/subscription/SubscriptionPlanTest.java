package com.byteforge.setorabackend.unit.subscription;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.byteforge.setorabackend.subscription.dtos.PlanLimitsDto;
import com.byteforge.setorabackend.subscription.dtos.ResourceUsageDto;
import com.byteforge.setorabackend.subscription.model.SubscriptionPlan;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class SubscriptionPlanTest {

    @ParameterizedTest
    @CsvSource({"free, FREE", "FREE, FREE", " basic , BASIC", "Pro, PRO", "ENTERPRISE, ENTERPRISE"})
    void fromString_whenValidPlan_returnsMatchingEnum(String input, SubscriptionPlan expected) {
        assertThat(SubscriptionPlan.fromString(input)).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "gold", "starter"})
    void fromString_whenInvalidOrBlank_throwsIllegalArgumentException(String input) {
        assertThatThrownBy(() -> SubscriptionPlan.fromString(input)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void planDirectionHelpers_compareRanksCorrectly() {
        assertThat(SubscriptionPlan.PRO.isDowngradeTo(SubscriptionPlan.BASIC)).isTrue();
        assertThat(SubscriptionPlan.PRO.isDowngradeTo(SubscriptionPlan.FREE)).isTrue();
        assertThat(SubscriptionPlan.PRO.isDowngradeTo(SubscriptionPlan.PRO)).isFalse();
        assertThat(SubscriptionPlan.PRO.isDowngradeTo(SubscriptionPlan.ENTERPRISE))
                .isFalse();

        assertThat(SubscriptionPlan.BASIC.isUpgradeTo(SubscriptionPlan.PRO)).isTrue();
        assertThat(SubscriptionPlan.BASIC.isUpgradeTo(SubscriptionPlan.BASIC)).isFalse();
        assertThat(SubscriptionPlan.BASIC.isUpgradeTo(SubscriptionPlan.FREE)).isFalse();
    }

    @Test
    void planLimitsDto_fromPlan_mapsAllLimits() {
        PlanLimitsDto limits = PlanLimitsDto.from(SubscriptionPlan.PRO);

        assertThat(limits).isEqualTo(new PlanLimitsDto(25, 60, 2000, 5));
    }

    @Test
    void resourceUsageDto_exceeds_returnsFalseAtExactLimitsAndTrueWhenAnyLimitExceeded() {
        ResourceUsageDto atLimit = new ResourceUsageDto(2, 5, 50, 1);
        assertThat(atLimit.exceeds(SubscriptionPlan.FREE)).isFalse();

        assertThat(new ResourceUsageDto(3, 5, 50, 1).exceeds(SubscriptionPlan.FREE))
                .isTrue();
        assertThat(new ResourceUsageDto(2, 6, 50, 1).exceeds(SubscriptionPlan.FREE))
                .isTrue();
        assertThat(new ResourceUsageDto(2, 5, 51, 1).exceeds(SubscriptionPlan.FREE))
                .isTrue();
        assertThat(new ResourceUsageDto(2, 5, 50, 2).exceeds(SubscriptionPlan.FREE))
                .isTrue();
    }
}
