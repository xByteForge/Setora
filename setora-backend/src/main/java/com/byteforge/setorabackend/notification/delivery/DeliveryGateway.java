package com.byteforge.setorabackend.notification.delivery;

import com.byteforge.setorabackend.notification.NotificationMessage;

/** Talks to an external provider (mail server, SMS provider, ...). */
public interface DeliveryGateway {

    void deliver(NotificationMessage message);
}
