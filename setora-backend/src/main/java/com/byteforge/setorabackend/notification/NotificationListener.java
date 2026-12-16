package com.byteforge.setorabackend.notification;

import com.byteforge.setorabackend.appointment.AppointmentService;
import com.byteforge.setorabackend.appointment.dtos.AppointmentResponseDto;
import com.byteforge.setorabackend.appointment.events.AppointmentSnapshot;
import com.byteforge.setorabackend.common.event.DomainEvent;
import com.byteforge.setorabackend.notification.delivery.DeliveryChannel;
import com.byteforge.setorabackend.notification.preference.NotificationPreferenceService;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Notifies the client about relevant actions. Runs only after the action's transaction
 * committed, so nothing is sent for an action that was rolled back.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationListener {

    private final AppointmentService appointmentService;
    private final NotificationPreferenceService preferenceService;
    private final NotificationMessageFactory messageFactory;
    private final NotificationSender notificationSender;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDomainEvent(DomainEvent event) {
        Optional<NotificationKind> kind = NotificationKind.forAction(event.type());
        if (kind.isEmpty()) {
            return;
        }

        // TODO other payloads (e.g. transactions) need their own contact lookup and template
        if (!(event.payload() instanceof AppointmentSnapshot appointment)) {
            log.debug("No notification for {}: unsupported payload", event.type());
            return;
        }

        // the action is already committed: a failing notification must not fail the request
        try {
            AppointmentResponseDto contact = appointmentService.getAppointmentById(appointment.appointmentId());
            Set<DeliveryChannel> deliveries = preferenceService.enabledDeliveries(contact.clientId(), kind.get());

            notificationSender.send(messageFactory.create(kind.get(), appointment, contact, deliveries));
        } catch (RuntimeException e) {
            log.error("Could not notify about {} of appointment {}", event.type(), appointment.appointmentId(), e);
        }
    }
}
