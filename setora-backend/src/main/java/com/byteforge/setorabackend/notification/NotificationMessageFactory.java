package com.byteforge.setorabackend.notification;

import com.byteforge.setorabackend.appointment.dtos.AppointmentResponseDto;
import com.byteforge.setorabackend.appointment.events.AppointmentSnapshot;
import com.byteforge.setorabackend.notification.delivery.DeliveryChannel;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Builds the text of a notification; one template per kind. */
@Component
public class NotificationMessageFactory {

    public NotificationMessage create(
            NotificationKind kind,
            AppointmentSnapshot appointment,
            AppointmentResponseDto contact,
            Set<DeliveryChannel> deliveries) {
        return new NotificationMessage(
                contact.clientId(),
                contact.clientEmail(),
                contact.clientPhone(),
                kind,
                kind.getTitle(),
                intro(kind) + "\n" + describe(appointment),
                deliveries);
    }

    private String intro(NotificationKind kind) {
        return switch (kind) {
            case BOOKING_CONFIRMED -> "Your booking is confirmed.";
            case BOOKING_CANCELLED -> "Your booking was cancelled.";
            case REMINDER -> "Reminder, your appointment starts soon.";
        };
    }

    // one "Label: value" per line, so every channel can lay the details out
    private String describe(AppointmentSnapshot appointment) {
        return "Service: %s\nBusiness: %s\nEmployee: %s\nDate: %s\nTime: %s - %s"
                .formatted(
                        appointment.serviceName(),
                        appointment.businessName(),
                        appointment.employeeName(),
                        appointment.date(),
                        appointment.startTime(),
                        appointment.endTime());
    }
}
