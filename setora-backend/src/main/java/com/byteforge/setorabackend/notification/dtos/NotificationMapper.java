package com.byteforge.setorabackend.notification.dtos;

import com.byteforge.setorabackend.notification.Notification;

public final class NotificationMapper {

    private NotificationMapper() {}

    public static NotificationResponseDto toResponseDto(Notification notification) {
        return new NotificationResponseDto(
                notification.getId(),
                notification.getKind(),
                notification.getTitle(),
                notification.getBody(),
                notification.getCreatedAt(),
                notification.isRead(),
                notification.getReferenceId());
    }
}
