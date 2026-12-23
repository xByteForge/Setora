package com.byteforge.setorabackend.notification;

import com.byteforge.setorabackend.notification.delivery.DeliveryChannel;
import java.util.Set;

/**
 * A notification ready to be saved and delivered.
 *
 * @param recipientUserId the user to notify, null for guests (no account)
 * @param deliveries      the extra channels the recipient wants for this kind
 * @param referenceId     id of the object the notification is about, null if the app has nothing to open
 */
public record NotificationMessage(
        Integer recipientUserId,
        String email,
        String phone,
        NotificationKind kind,
        String title,
        String body,
        Set<DeliveryChannel> deliveries,
        Long referenceId) {

    public NotificationMessage(
            Integer recipientUserId,
            String email,
            String phone,
            NotificationKind kind,
            String title,
            String body,
            Set<DeliveryChannel> deliveries) {
        this(recipientUserId, email, phone, kind, title, body, deliveries, null);
    }
}
