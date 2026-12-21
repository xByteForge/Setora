package com.byteforge.setorabackend.notification;

import com.byteforge.setorabackend.notification.dtos.NotificationResponseDto;

/**
 * Published when an in-app notification was saved. A listener on AFTER_COMMIT can push it to the
 * recipient in real time (e.g. over a WebSocket) once the row is visible to the API.
 */
public record NotificationSaved(int recipientId, NotificationResponseDto notification) {}
