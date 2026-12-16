package com.byteforge.setorabackend.notification.preference;

import com.byteforge.setorabackend.notification.NotificationKind;
import com.byteforge.setorabackend.notification.delivery.DeliveryChannel;
import jakarta.validation.constraints.NotNull;

public record NotificationPreferenceDto(
        @NotNull NotificationKind kind, @NotNull DeliveryChannel channel, boolean enabled) {}
