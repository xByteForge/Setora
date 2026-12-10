package com.byteforge.setorabackend.notification;

import com.byteforge.setorabackend.notification.delivery.DeliveryChannel;
import java.util.Set;

/**
 * A notification ready to be saved and delivered.
 *
 * @param recipientUserId the user to notify, null for guests (no account)
 * @param deliveries      the extra channels the recipient wants for this kind
 */
public record NotificationMessage(
        Integer recipientUserId,
        String email,
        String phone,
        NotificationKind kind,
        String title,
        String body,
        Set<DeliveryChannel> deliveries) {}
