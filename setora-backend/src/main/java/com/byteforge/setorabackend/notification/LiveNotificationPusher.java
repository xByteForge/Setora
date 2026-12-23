package com.byteforge.setorabackend.notification;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Pushes each saved in-app notification to its recipient over WebSocket. Runs after the notification's own
 * transaction committed, so the frontend never receives a notification it cannot fetch or mark as read.
 * A recipient without an open connection simply misses the push and sees the notification on the next fetch.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LiveNotificationPusher {

    /** Clients subscribe to {@code /user/queue/notifications}. */
    public static final String QUEUE = "/queue/notifications";

    private final SimpMessagingTemplate messagingTemplate;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onNotificationSaved(NotificationSaved event) {
        // the notification is already saved: a failed push must not fail anything else
        try {
            messagingTemplate.convertAndSendToUser(String.valueOf(event.recipientId()), QUEUE, event.notification());
        } catch (MessagingException e) {
            log.warn(
                    "Could not push notification {} to user {}",
                    event.notification().id(),
                    event.recipientId(),
                    e);
        }
    }
}
