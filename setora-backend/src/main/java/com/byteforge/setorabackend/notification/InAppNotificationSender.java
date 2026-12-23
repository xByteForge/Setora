package com.byteforge.setorabackend.notification;

import com.byteforge.setorabackend.notification.dtos.NotificationMapper;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** The base sender: saves the notification, so the user sees it in the app. */
@Component
@RequiredArgsConstructor
public class InAppNotificationSender implements NotificationSender {

    private final NotificationRepository notificationRepository;
    private final ApplicationEventPublisher eventPublisher;

    // called after the action's transaction committed, so it needs a transaction of its own
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void send(NotificationMessage message) {
        // guests have no account, so there is nobody to show it to in the app
        if (message.recipientUserId() == null) {
            return;
        }

        Notification notification = new Notification();
        notification.setRecipientId(message.recipientUserId());
        notification.setKind(message.kind());
        notification.setTitle(message.title());
        notification.setBody(message.body());
        notification.setCreatedAt(Instant.now());
        notification.setReferenceId(message.referenceId());

        Notification saved = notificationRepository.save(notification);

        // pushed live by LiveNotificationPusher once this transaction commits
        eventPublisher.publishEvent(
                new NotificationSaved(message.recipientUserId(), NotificationMapper.toResponseDto(saved)));
    }
}
