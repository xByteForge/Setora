package com.byteforge.setorabackend.notification.dtos;

import com.byteforge.setorabackend.notification.NotificationKind;
import java.time.Instant;

public record NotificationResponseDto(
        long id, NotificationKind kind, String title, String body, Instant createdAt, boolean read, Long referenceId) {}
