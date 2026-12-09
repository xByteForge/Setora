package com.byteforge.setorabackend.notification.delivery;

import com.byteforge.setorabackend.notification.NotificationMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class EmailDeliveryGateway implements DeliveryGateway {

    // runs on its own thread, outside any database transaction
    @Async
    @Override
    public void deliver(NotificationMessage message) {
        if (message.email() == null || message.email().isBlank()) {
            log.debug("No email address, skipping email for {}", message.kind());
            return;
        }

        // TODO send a real email (spring-boot-starter-mail + SMTP settings in .env) instead of logging
        log.info("EMAIL to {}: {} - {}", message.email(), message.title(), message.body());
    }
}
