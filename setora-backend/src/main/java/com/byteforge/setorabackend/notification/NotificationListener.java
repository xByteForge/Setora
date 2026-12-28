package com.byteforge.setorabackend.notification;

import com.byteforge.setorabackend.appointment.Appointment;
import com.byteforge.setorabackend.appointment.events.AppointmentSnapshot;
import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.business.transfer.events.BusinessTransferSnapshot;
import com.byteforge.setorabackend.common.event.ActionType;
import com.byteforge.setorabackend.common.event.DomainEvent;
import com.byteforge.setorabackend.employees.events.EmployeeSnapshot;
import com.byteforge.setorabackend.notification.delivery.DeliveryChannel;
import com.byteforge.setorabackend.notification.preference.NotificationPreferenceService;
import com.byteforge.setorabackend.payment.events.RefundSnapshot;
import com.byteforge.setorabackend.review.Review;
import com.byteforge.setorabackend.review.events.ReviewSnapshot;
import com.byteforge.setorabackend.user.User;
import com.byteforge.setorabackend.user.UserService;
import jakarta.persistence.EntityNotFoundException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Notifies everyone affected by an action, except the one who did it (a client booking for themselves
 * still gets the confirmation). Runs only after the action's transaction committed, so nothing is sent
 * for an action that was rolled back.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationListener {

    private final NotificationRepository notificationRepository;
    private final UserService userService;
    private final NotificationPreferenceService preferenceService;
    private final NotificationMessageFactory messageFactory;
    private final NotificationSender notificationSender;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDomainEvent(DomainEvent event) {
        Optional<NotificationKind> kind = NotificationKind.forAction(event.type());
        if (kind.isEmpty()) {
            return;
        }

        // the action is already committed: a failing notification must not fail the request
        List<Recipient> recipients;
        try {
            recipients = recipients(event);
        } catch (RuntimeException e) {
            log.error("Could not find who to notify about {}", event.type(), e);
            return;
        }

        for (Recipient recipient : recipients) {
            try {
                Set<DeliveryChannel> deliveries = preferenceService.enabledDeliveries(recipient.userId(), kind.get());
                notificationSender.send(messageFactory.create(kind.get(), event, recipient, deliveries));
            } catch (RuntimeException e) {
                log.error("Could not notify user {} about {}", recipient.userId(), event.type(), e);
            }
        }
    }

    private List<Recipient> recipients(DomainEvent event) {
        List<Recipient> affected =
                switch (event.payload()) {
                    case AppointmentSnapshot snapshot -> appointmentParties(snapshot.appointmentId());
                    case ReviewSnapshot snapshot -> reviewParties(snapshot.reviewId());
                    case EmployeeSnapshot snapshot ->
                        List.of(Recipient.of(userService.findActiveUserById(snapshot.userId()), false));
                    case RefundSnapshot snapshot -> List.of(client(appointment(snapshot.appointmentId())));
                    // both sides; the one who acted is filtered out below
                    case BusinessTransferSnapshot snapshot ->
                        List.of(
                                Recipient.of(userService.findActiveUserById(snapshot.fromUserId()), false),
                                Recipient.of(userService.findActiveUserById(snapshot.toUserId()), false));
                    case null, default -> {
                        log.debug("No notification for {}: unsupported payload", event.type());
                        yield List.of();
                    }
                };

        // a client booking for themselves still gets the confirmation
        boolean keepActingClient = event.type() == ActionType.APPOINTMENT_CREATED;

        Set<Integer> seen = new HashSet<>();
        return affected.stream()
                .filter(r -> (keepActingClient && r.client()) || !Objects.equals(r.userId(), event.actorId()))
                .filter(r -> r.userId() == null || seen.add(r.userId()))
                .toList();
    }

    private List<Recipient> appointmentParties(int appointmentId) {
        Appointment appointment = appointment(appointmentId);

        List<Recipient> parties = new ArrayList<>();
        parties.add(client(appointment));
        parties.addAll(staff(appointment));
        return parties;
    }

    private Appointment appointment(int appointmentId) {
        return notificationRepository
                .findAppointmentWithParties(appointmentId)
                .orElseThrow(() -> new EntityNotFoundException("Appointment not found"));
    }

    // a guest client has no account and is reached through the contact saved on the appointment
    private Recipient client(Appointment appointment) {
        User client = appointment.getClient();
        return client != null
                ? Recipient.of(client, true)
                : new Recipient(null, appointment.getClientEmail(), appointment.getClientPhone(), true);
    }

    private List<Recipient> reviewParties(int reviewId) {
        Review review = notificationRepository
                .findReviewWithParties(reviewId)
                .orElseThrow(() -> new EntityNotFoundException("Review not found"));

        return staff(review.getAppointment());
    }

    private List<Recipient> staff(Appointment appointment) {
        Business business = appointment.getServiceItem().getBusiness();
        return List.of(
                Recipient.of(appointment.getEmployee().getUser(), false), Recipient.of(business.getOwner(), false));
    }
}
