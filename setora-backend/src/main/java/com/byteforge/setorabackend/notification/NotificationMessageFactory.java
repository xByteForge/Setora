package com.byteforge.setorabackend.notification;

import com.byteforge.setorabackend.appointment.events.AppointmentSnapshot;
import com.byteforge.setorabackend.business.transfer.events.BusinessTransferSnapshot;
import com.byteforge.setorabackend.common.event.ActionType;
import com.byteforge.setorabackend.common.event.DomainEvent;
import com.byteforge.setorabackend.employees.events.EmployeeSnapshot;
import com.byteforge.setorabackend.notification.delivery.DeliveryChannel;
import com.byteforge.setorabackend.payment.events.RefundSnapshot;
import com.byteforge.setorabackend.review.events.ReviewSnapshot;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Builds the text of a notification for one recipient: an intro line, then one "Label: value" per line. */
@Component
public class NotificationMessageFactory {

    public NotificationMessage create(
            NotificationKind kind, DomainEvent event, Recipient recipient, Set<DeliveryChannel> deliveries) {
        String body =
                switch (event.payload()) {
                    case AppointmentSnapshot appointment -> describeAppointment(kind, appointment, recipient.client());
                    case ReviewSnapshot review -> describeReview(review);
                    case EmployeeSnapshot employee -> describeEmployment(event.type(), employee);
                    case RefundSnapshot refund -> describeRefund(refund);
                    case BusinessTransferSnapshot transfer -> describeTransfer(event.type(), transfer);
                    default -> throw new IllegalArgumentException("Unsupported payload for " + event.type());
                };

        // lets the app open the transfer request from the notification
        Long referenceId = event.payload() instanceof BusinessTransferSnapshot transfer
                ? Long.valueOf(transfer.transferId())
                : null;

        return new NotificationMessage(
                recipient.userId(),
                recipient.email(),
                recipient.phone(),
                kind,
                kind.getTitle(),
                body,
                deliveries,
                referenceId);
    }

    private String describeAppointment(NotificationKind kind, AppointmentSnapshot appointment, boolean forClient) {
        String intro = forClient ? clientIntro(kind) : staffIntro(kind, appointment);
        String client = forClient ? "" : "Client: %s\n".formatted(appointment.clientName());

        return intro + "\n" + client
                + "Service: %s\nBusiness: %s\nEmployee: %s\nDate: %s\nTime: %s - %s"
                        .formatted(
                                appointment.serviceName(),
                                appointment.businessName(),
                                appointment.employeeName(),
                                appointment.date(),
                                appointment.startTime(),
                                appointment.endTime());
    }

    private String clientIntro(NotificationKind kind) {
        return switch (kind) {
            case BOOKING_CONFIRMED -> "Your booking is confirmed.";
            case BOOKING_CANCELLED -> "Your booking was cancelled.";
            case BOOKING_UPDATED -> "Your booking details were updated.";
            case REMINDER -> "Reminder, your appointment starts soon.";
            default -> kind.getTitle() + ".";
        };
    }

    private String staffIntro(NotificationKind kind, AppointmentSnapshot appointment) {
        return switch (kind) {
            case BOOKING_CONFIRMED -> "New booking from %s.".formatted(appointment.clientName());
            case BOOKING_CANCELLED -> "A booking was cancelled.";
            case BOOKING_UPDATED -> "A booking was updated.";
            default -> kind.getTitle() + ".";
        };
    }

    private String describeReview(ReviewSnapshot review) {
        String text = "%s received a new review.\nService: %s\nRating: %d/5"
                .formatted(review.businessName(), review.serviceName(), review.rating());
        return review.content() == null ? text : text + "\nReview: " + review.content();
    }

    private String describeRefund(RefundSnapshot refund) {
        return "You received a refund for your booking.\nAmount: %s\nService: %s\nBusiness: %s\nDate: %s"
                .formatted(refund.amount(), refund.serviceName(), refund.businessName(), refund.appointmentDate());
    }

    private String describeEmployment(ActionType type, EmployeeSnapshot employee) {
        String intro = type == ActionType.EMPLOYEE_REMOVED
                ? "You were removed from the employees of %s."
                : "You were added as an employee of %s.";
        return intro.formatted(employee.businessName()) + "\nBusiness: " + employee.businessName();
    }

    // also sent by email, so it has to make sense without the app open
    private String describeTransfer(ActionType type, BusinessTransferSnapshot transfer) {
        String intro =
                switch (type) {
                    case BUSINESS_TRANSFER_REQUESTED ->
                        "%s wants to transfer %s to you. Open Setora to accept or decline."
                                .formatted(transfer.fromUserName(), transfer.businessName());
                    case BUSINESS_TRANSFER_ACCEPTED ->
                        "%s accepted the transfer of %s and is now the owner."
                                .formatted(transfer.toUserName(), transfer.businessName());
                    case BUSINESS_TRANSFER_DECLINED ->
                        "%s declined the transfer of %s. You are still the owner."
                                .formatted(transfer.toUserName(), transfer.businessName());
                    case BUSINESS_TRANSFER_CANCELLED ->
                        "%s cancelled the transfer of %s to you."
                                .formatted(transfer.fromUserName(), transfer.businessName());
                    default -> throw new IllegalArgumentException("Unsupported action for a transfer: " + type);
                };
        return intro
                + "\nBusiness: %s\nOwner: %s\nNew owner: %s"
                        .formatted(transfer.businessName(), transfer.fromUserName(), transfer.toUserName());
    }
}
