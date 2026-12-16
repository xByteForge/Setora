package com.byteforge.setorabackend.notification.delivery;

import com.byteforge.setorabackend.notification.NotificationMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class SmsDeliveryGateway implements DeliveryGateway {

    // runs on its own thread, outside any database transaction
    @Async
    @Override
    public void deliver(NotificationMessage message) {
        if (message.phone() == null || message.phone().isBlank()) {
            log.debug("No phone number, skipping SMS for {}", message.kind());
            return;
        }

        // TODO send a real SMS through a provider instead of logging
        log.info("SMS to {}: {}", message.phone(), message.body());
    }
}
