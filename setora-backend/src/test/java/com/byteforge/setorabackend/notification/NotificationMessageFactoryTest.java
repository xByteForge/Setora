package com.byteforge.setorabackend.notification;

import static org.junit.jupiter.api.Assertions.*;

import com.byteforge.setorabackend.appointment.AppointmentStatus;
import com.byteforge.setorabackend.appointment.events.AppointmentSnapshot;
import com.byteforge.setorabackend.business.transfer.events.BusinessTransferSnapshot;
import com.byteforge.setorabackend.common.event.ActionType;
import com.byteforge.setorabackend.common.event.DomainEvent;
import com.byteforge.setorabackend.employees.events.EmployeeSnapshot;
import com.byteforge.setorabackend.notification.delivery.DeliveryChannel;
import com.byteforge.setorabackend.payment.events.RefundSnapshot;
import com.byteforge.setorabackend.review.events.ReviewSnapshot;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
import org.junit.jupiter.api.Test;

class NotificationMessageFactoryTest {

    private static final Recipient CLIENT = new Recipient(100, "maria@example.com", "+40722334455", true);
    private static final Recipient STAFF = new Recipient(50, "george@example.com", null, false);

    private final NotificationMessageFactory factory = new NotificationMessageFactory();

    // region create

    @Test
    void create_bookingConfirmed_usesKindTitle() {
        NotificationMessage message = create(NotificationKind.BOOKING_CONFIRMED);

        assertEquals("Booking confirmed", message.title());
    }

    @Test
    void create_bookingCancelled_usesKindTitle() {
        NotificationMessage message = create(NotificationKind.BOOKING_CANCELLED);

        assertEquals("Booking cancelled", message.title());
    }

    @Test
    void create_anyKind_bodyDescribesAppointment() {
        String body = create(NotificationKind.BOOKING_CONFIRMED).body();

        assertTrue(body.contains("Haircut"));
        assertTrue(body.contains("Studio Test"));
        assertTrue(body.contains("George Ionescu"));
        assertTrue(body.contains("2026-12-01"));
        assertTrue(body.contains("10:00"));
    }

    @Test
    void create_anyKind_copiesClientContact() {
        NotificationMessage message = create(NotificationKind.BOOKING_CONFIRMED);

        assertEquals(100, message.recipientUserId());
        assertEquals("maria@example.com", message.email());
        assertEquals("+40722334455", message.phone());
    }

    @Test
    void create_bookingConfirmedForClient_startsWithConfirmation() {
        String body = create(NotificationKind.BOOKING_CONFIRMED).body();

        assertTrue(body.startsWith("Your booking is confirmed."));
    }

    @Test
    void create_bookingConfirmedForStaff_startsWithNewBookingFromClient() {
        String body = createFor(NotificationKind.BOOKING_CONFIRMED, ActionType.APPOINTMENT_CREATED, STAFF)
                .body();

        assertTrue(body.startsWith("New booking from Maria Popescu."));
    }

    @Test
    void create_appointmentForStaff_addsClientLine() {
        String body = createFor(NotificationKind.BOOKING_CANCELLED, ActionType.APPOINTMENT_CANCELLED, STAFF)
                .body();

        assertTrue(body.contains("Client: Maria Popescu"));
    }

    @Test
    void create_appointmentForClient_hasNoClientLine() {
        String body = create(NotificationKind.BOOKING_CANCELLED).body();

        assertFalse(body.contains("Client:"));
    }

    @Test
    void create_bookingUpdatedForClient_startsWithDetailsUpdated() {
        String body = createFor(NotificationKind.BOOKING_UPDATED, ActionType.APPOINTMENT_UPDATED, CLIENT)
                .body();

        assertTrue(body.startsWith("Your booking details were updated."));
    }

    @Test
    void create_reviewReceived_bodyDescribesReview() {
        DomainEvent event = DomainEvent.of(
                ActionType.REVIEW_CREATED, 100, new ReviewSnapshot(5, "Studio Test", "Haircut", (short) 4, "Great"));

        String body = factory.create(
                        NotificationKind.REVIEW_RECEIVED, event, STAFF, EnumSet.noneOf(DeliveryChannel.class))
                .body();

        assertEquals("Studio Test received a new review.\nService: Haircut\nRating: 4/5\nReview: Great", body);
    }

    @Test
    void create_reviewWithoutContent_hasNoReviewLine() {
        DomainEvent event = DomainEvent.of(
                ActionType.REVIEW_CREATED, 100, new ReviewSnapshot(5, "Studio Test", "Haircut", (short) 4, null));

        String body = factory.create(
                        NotificationKind.REVIEW_RECEIVED, event, STAFF, EnumSet.noneOf(DeliveryChannel.class))
                .body();

        assertFalse(body.contains("Review:"));
    }

    @Test
    void create_employeeAdded_startsWithAddedToBusiness() {
        String body = createEmployment(ActionType.EMPLOYEE_ADDED).body();

        assertTrue(body.startsWith("You were added as an employee of Studio Test."));
    }

    @Test
    void create_employeeRemoved_startsWithRemovedFromBusiness() {
        String body = createEmployment(ActionType.EMPLOYEE_REMOVED).body();

        assertTrue(body.startsWith("You were removed from the employees of Studio Test."));
    }

    @Test
    void create_transferRequested_bodyNamesSenderAndBusiness() {
        String body = createTransfer(ActionType.BUSINESS_TRANSFER_REQUESTED).body();

        assertTrue(body.startsWith("Ana Pop wants to transfer Studio Test to you."));
    }

    @Test
    void create_transfer_bodyListsOwnerAndNewOwner() {
        String body = createTransfer(ActionType.BUSINESS_TRANSFER_REQUESTED).body();

        assertTrue(body.contains("\nOwner: Ana Pop\nNew owner: George Ionescu"));
    }

    @Test
    void create_transferAccepted_bodyNamesReceiver() {
        String body = createTransfer(ActionType.BUSINESS_TRANSFER_ACCEPTED).body();

        assertTrue(body.startsWith("George Ionescu accepted the transfer of Studio Test"));
    }

    @Test
    void create_transferDeclined_bodySaysOwnerUnchanged() {
        String body = createTransfer(ActionType.BUSINESS_TRANSFER_DECLINED).body();

        assertTrue(body.contains("You are still the owner."));
    }

    @Test
    void create_transferCancelled_bodySaysCancelled() {
        String body = createTransfer(ActionType.BUSINESS_TRANSFER_CANCELLED).body();

        assertTrue(body.startsWith("Ana Pop cancelled the transfer of Studio Test to you."));
    }

    @Test
    void create_transfer_referenceIdIsTransferId() {
        NotificationMessage message = createTransfer(ActionType.BUSINESS_TRANSFER_REQUESTED);

        assertEquals(15L, message.referenceId());
    }

    @Test
    void create_employeeAdded_hasNoReferenceId() {
        assertNull(createEmployment(ActionType.EMPLOYEE_ADDED).referenceId());
    }

    @Test
    void create_refundReceived_bodyDescribesRefund() {
        DomainEvent event = DomainEvent.of(
                ActionType.REFUND_ISSUED,
                30,
                new RefundSnapshot(77, "Studio Test", "Haircut", LocalDate.of(2026, 12, 1), new BigDecimal("60.00")));

        String body = factory.create(NotificationKind.REFUND_RECEIVED, event, CLIENT, EnumSet.of(DeliveryChannel.EMAIL))
                .body();

        assertEquals(
                "You received a refund for your booking.\nAmount: 60.00\nService: Haircut\nBusiness: Studio Test\n"
                        + "Date: 2026-12-01",
                body);
    }

    @Test
    void create_refundReceived_usesKindTitle() {
        DomainEvent event = DomainEvent.of(
                ActionType.REFUND_ISSUED,
                30,
                new RefundSnapshot(77, "Studio Test", "Haircut", LocalDate.of(2026, 12, 1), new BigDecimal("60.00")));

        NotificationMessage message =
                factory.create(NotificationKind.REFUND_RECEIVED, event, CLIENT, EnumSet.of(DeliveryChannel.EMAIL));

        assertEquals("Refund received", message.title());
    }

    @Test
    void create_unsupportedPayload_throwsIllegalArgumentException() {
        DomainEvent event = DomainEvent.of(ActionType.APPOINTMENT_CREATED, 100, "not a snapshot");

        assertThrows(
                IllegalArgumentException.class,
                () -> factory.create(
                        NotificationKind.BOOKING_CONFIRMED, event, CLIENT, EnumSet.noneOf(DeliveryChannel.class)));
    }

    // endregion

    // region helpers

    private NotificationMessage create(NotificationKind kind) {
        ActionType type = kind == NotificationKind.BOOKING_CANCELLED
                ? ActionType.APPOINTMENT_CANCELLED
                : ActionType.APPOINTMENT_CREATED;
        return createFor(kind, type, CLIENT);
    }

    private NotificationMessage createFor(NotificationKind kind, ActionType type, Recipient recipient) {
        AppointmentSnapshot snapshot = new AppointmentSnapshot(
                77,
                "Studio Test",
                "Haircut",
                "George Ionescu",
                "Maria Popescu",
                LocalDate.of(2026, 12, 1),
                LocalTime.of(10, 0),
                LocalTime.of(10, 45),
                AppointmentStatus.CONFIRMED,
                BigDecimal.valueOf(60));
        return factory.create(kind, DomainEvent.of(type, 100, snapshot), recipient, EnumSet.of(DeliveryChannel.EMAIL));
    }

    private NotificationMessage createTransfer(ActionType type) {
        DomainEvent event = DomainEvent.of(
                type, 30, new BusinessTransferSnapshot(15, 10, "Studio Test", 30, "Ana Pop", 50, "George Ionescu"));
        return factory.create(
                NotificationKind.BUSINESS_TRANSFER,
                event,
                new Recipient(50, "george@example.com", null, false),
                EnumSet.of(DeliveryChannel.EMAIL));
    }

    private NotificationMessage createEmployment(ActionType type) {
        DomainEvent event = DomainEvent.of(type, 30, new EmployeeSnapshot(10, "Studio Test", "Ana Pop", 100));
        return factory.create(
                NotificationKind.EMPLOYMENT_CHANGED,
                event,
                new Recipient(100, "ana@example.com", null, false),
                EnumSet.noneOf(DeliveryChannel.class));
    }

    // endregion
}
