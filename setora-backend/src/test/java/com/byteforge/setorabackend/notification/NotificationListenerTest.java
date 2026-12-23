package com.byteforge.setorabackend.notification;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.byteforge.setorabackend.appointment.Appointment;
import com.byteforge.setorabackend.appointment.AppointmentStatus;
import com.byteforge.setorabackend.appointment.events.AppointmentSnapshot;
import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.business.transfer.events.BusinessTransferSnapshot;
import com.byteforge.setorabackend.common.event.ActionType;
import com.byteforge.setorabackend.common.event.DomainEvent;
import com.byteforge.setorabackend.employees.events.EmployeeSnapshot;
import com.byteforge.setorabackend.employees.model.Employee;
import com.byteforge.setorabackend.notification.delivery.DeliveryChannel;
import com.byteforge.setorabackend.notification.preference.NotificationPreferenceService;
import com.byteforge.setorabackend.payment.events.RefundSnapshot;
import com.byteforge.setorabackend.review.Review;
import com.byteforge.setorabackend.review.events.ReviewSnapshot;
import com.byteforge.setorabackend.serviceItem.model.ServiceItem;
import com.byteforge.setorabackend.user.User;
import com.byteforge.setorabackend.user.UserService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationListenerTest {

    private static final int APPOINTMENT_ID = 77;
    private static final int REVIEW_ID = 5;
    private static final int CLIENT_ID = 100;
    private static final int EMPLOYEE_USER_ID = 50;
    private static final int OWNER_ID = 30;
    private static final String CLIENT_EMAIL = "maria@example.com";
    private static final String CLIENT_PHONE = "+40722334455";

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private UserService userService;

    @Mock
    private NotificationPreferenceService preferenceService;

    @Mock
    private NotificationSender notificationSender;

    private NotificationListener listener;

    @BeforeEach
    void setUp() {
        listener = new NotificationListener(
                notificationRepository,
                userService,
                preferenceService,
                new NotificationMessageFactory(),
                notificationSender);
    }

    // region onDomainEvent

    @Test
    void onDomainEvent_typeWithoutKind_sendsNothing() {
        listener.onDomainEvent(DomainEvent.of(ActionType.BUSINESS_CREATED, CLIENT_ID, snapshot()));

        verifyNoInteractions(notificationRepository, preferenceService, notificationSender);
    }

    @Test
    void onDomainEvent_payloadNotAppointment_sendsNothing() {
        listener.onDomainEvent(DomainEvent.of(ActionType.APPOINTMENT_CREATED, CLIENT_ID, "not an appointment"));

        verifyNoInteractions(notificationRepository, preferenceService, notificationSender);
    }

    @Test
    void onDomainEvent_appointmentCreated_sendsBookingConfirmedMessage() {
        stubAppointment(appointment(user(CLIENT_ID), user(EMPLOYEE_USER_ID), user(OWNER_ID)));

        listener.onDomainEvent(DomainEvent.of(ActionType.APPOINTMENT_CREATED, CLIENT_ID, snapshot()));

        assertTrue(captureSentMessages().stream().allMatch(m -> m.kind() == NotificationKind.BOOKING_CONFIRMED));
    }

    @Test
    void onDomainEvent_appointmentCancelled_sendsBookingCancelledMessage() {
        stubAppointment(appointment(user(CLIENT_ID), user(EMPLOYEE_USER_ID), user(OWNER_ID)));

        listener.onDomainEvent(DomainEvent.of(ActionType.APPOINTMENT_CANCELLED, CLIENT_ID, snapshot()));

        assertTrue(captureSentMessages().stream().allMatch(m -> m.kind() == NotificationKind.BOOKING_CANCELLED));
    }

    @Test
    void onDomainEvent_enabledDeliveries_passedInMessage() {
        stubAppointment(appointment(user(CLIENT_ID), user(EMPLOYEE_USER_ID), user(OWNER_ID)));
        when(preferenceService.enabledDeliveries(any(), any(NotificationKind.class)))
                .thenReturn(EnumSet.of(DeliveryChannel.EMAIL, DeliveryChannel.SMS));

        listener.onDomainEvent(DomainEvent.of(ActionType.APPOINTMENT_CREATED, CLIENT_ID, snapshot()));

        assertEquals(
                EnumSet.of(DeliveryChannel.EMAIL, DeliveryChannel.SMS),
                captureSentMessages().getFirst().deliveries());
    }

    @Test
    void onDomainEvent_guestAppointment_usesGuestContact() {
        Appointment guestAppointment = appointment(null, user(EMPLOYEE_USER_ID), user(OWNER_ID));
        guestAppointment.setClientEmail(CLIENT_EMAIL);
        guestAppointment.setClientPhone(CLIENT_PHONE);
        stubAppointment(guestAppointment);

        listener.onDomainEvent(DomainEvent.of(ActionType.APPOINTMENT_CREATED, EMPLOYEE_USER_ID, snapshot()));

        NotificationMessage message = captureSentMessages().getFirst();
        assertNull(message.recipientUserId());
        assertEquals(CLIENT_EMAIL, message.email());
        assertEquals(CLIENT_PHONE, message.phone());
    }

    @Test
    void onDomainEvent_senderFails_doesNotThrow() {
        stubAppointment(appointment(user(CLIENT_ID), user(EMPLOYEE_USER_ID), user(OWNER_ID)));
        doThrow(new IllegalStateException("db down")).when(notificationSender).send(any());

        assertDoesNotThrow(
                () -> listener.onDomainEvent(DomainEvent.of(ActionType.APPOINTMENT_CREATED, CLIENT_ID, snapshot())));
    }

    @Test
    void onDomainEvent_appointmentCreatedByClient_notifiesClientEmployeeAndOwner() {
        stubAppointment(appointment(user(CLIENT_ID), user(EMPLOYEE_USER_ID), user(OWNER_ID)));

        listener.onDomainEvent(DomainEvent.of(ActionType.APPOINTMENT_CREATED, CLIENT_ID, snapshot()));

        assertEquals(List.of(CLIENT_ID, EMPLOYEE_USER_ID, OWNER_ID), sentRecipientIds());
    }

    @Test
    void onDomainEvent_appointmentCancelledByClient_doesNotNotifyClient() {
        stubAppointment(appointment(user(CLIENT_ID), user(EMPLOYEE_USER_ID), user(OWNER_ID)));

        listener.onDomainEvent(DomainEvent.of(ActionType.APPOINTMENT_CANCELLED, CLIENT_ID, snapshot()));

        assertEquals(List.of(EMPLOYEE_USER_ID, OWNER_ID), sentRecipientIds());
    }

    @Test
    void onDomainEvent_appointmentCancelledByOwner_notifiesClientAndEmployee() {
        stubAppointment(appointment(user(CLIENT_ID), user(EMPLOYEE_USER_ID), user(OWNER_ID)));

        listener.onDomainEvent(DomainEvent.of(ActionType.APPOINTMENT_CANCELLED, OWNER_ID, snapshot()));

        assertEquals(List.of(CLIENT_ID, EMPLOYEE_USER_ID), sentRecipientIds());
    }

    @Test
    void onDomainEvent_ownerIsAssignedEmployee_notifiesOwnerOnce() {
        User owner = user(OWNER_ID);
        stubAppointment(appointment(user(CLIENT_ID), owner, owner));

        listener.onDomainEvent(DomainEvent.of(ActionType.APPOINTMENT_CREATED, CLIENT_ID, snapshot()));

        assertEquals(List.of(CLIENT_ID, OWNER_ID), sentRecipientIds());
    }

    @Test
    void onDomainEvent_appointmentNotFound_sendsNothing() {
        when(notificationRepository.findAppointmentWithParties(APPOINTMENT_ID)).thenReturn(Optional.empty());

        assertDoesNotThrow(
                () -> listener.onDomainEvent(DomainEvent.of(ActionType.APPOINTMENT_CREATED, CLIENT_ID, snapshot())));
        verifyNoInteractions(notificationSender);
    }

    @Test
    void onDomainEvent_reviewCreated_notifiesEmployeeAndOwner() {
        Review review = new Review();
        review.setAppointment(appointment(user(CLIENT_ID), user(EMPLOYEE_USER_ID), user(OWNER_ID)));
        when(notificationRepository.findReviewWithParties(REVIEW_ID)).thenReturn(Optional.of(review));

        listener.onDomainEvent(DomainEvent.of(
                ActionType.REVIEW_CREATED,
                CLIENT_ID,
                new ReviewSnapshot(REVIEW_ID, "Studio Test", "Haircut", (short) 5, "Great")));

        assertEquals(List.of(EMPLOYEE_USER_ID, OWNER_ID), sentRecipientIds());
    }

    @Test
    void onDomainEvent_employeeRemoved_notifiesRemovedUser() {
        when(userService.findActiveUserById(EMPLOYEE_USER_ID)).thenReturn(user(EMPLOYEE_USER_ID));

        listener.onDomainEvent(DomainEvent.of(
                ActionType.EMPLOYEE_REMOVED,
                OWNER_ID,
                new EmployeeSnapshot(20, "Studio Test", "George Ionescu", EMPLOYEE_USER_ID)));

        assertEquals(List.of(EMPLOYEE_USER_ID), sentRecipientIds());
    }

    @Test
    void onDomainEvent_transferRequestedByOwner_notifiesReceiverOnly() {
        stubTransferParties();

        listener.onDomainEvent(DomainEvent.of(ActionType.BUSINESS_TRANSFER_REQUESTED, OWNER_ID, transfer()));

        assertEquals(List.of(CLIENT_ID), sentRecipientIds());
    }

    @Test
    void onDomainEvent_transferAcceptedByReceiver_notifiesOwnerOnly() {
        stubTransferParties();

        listener.onDomainEvent(DomainEvent.of(ActionType.BUSINESS_TRANSFER_ACCEPTED, CLIENT_ID, transfer()));

        assertEquals(List.of(OWNER_ID), sentRecipientIds());
    }

    @Test
    void onDomainEvent_transferRequested_sendsBusinessTransferMessage() {
        stubTransferParties();

        listener.onDomainEvent(DomainEvent.of(ActionType.BUSINESS_TRANSFER_REQUESTED, OWNER_ID, transfer()));

        assertEquals(
                NotificationKind.BUSINESS_TRANSFER,
                captureSentMessages().getFirst().kind());
    }

    @Test
    void onDomainEvent_refundIssued_notifiesClientOnly() {
        stubAppointment(appointment(user(CLIENT_ID), user(EMPLOYEE_USER_ID), user(OWNER_ID)));

        listener.onDomainEvent(DomainEvent.of(ActionType.REFUND_ISSUED, OWNER_ID, refund()));

        assertEquals(List.of(CLIENT_ID), sentRecipientIds());
    }

    @Test
    void onDomainEvent_refundIssued_sendsRefundReceivedMessage() {
        stubAppointment(appointment(user(CLIENT_ID), user(EMPLOYEE_USER_ID), user(OWNER_ID)));

        listener.onDomainEvent(DomainEvent.of(ActionType.REFUND_ISSUED, OWNER_ID, refund()));

        assertEquals(
                NotificationKind.REFUND_RECEIVED,
                captureSentMessages().getFirst().kind());
    }

    @Test
    void onDomainEvent_refundForGuest_usesGuestContact() {
        Appointment guestAppointment = appointment(null, user(EMPLOYEE_USER_ID), user(OWNER_ID));
        guestAppointment.setClientEmail(CLIENT_EMAIL);
        stubAppointment(guestAppointment);

        listener.onDomainEvent(DomainEvent.of(ActionType.REFUND_ISSUED, OWNER_ID, refund()));

        assertEquals(CLIENT_EMAIL, captureSentMessages().getFirst().email());
    }

    @Test
    void onDomainEvent_firstSendFails_stillNotifiesOthers() {
        stubAppointment(appointment(user(CLIENT_ID), user(EMPLOYEE_USER_ID), user(OWNER_ID)));
        doThrow(new IllegalStateException("db down"))
                .doNothing()
                .when(notificationSender)
                .send(any());

        listener.onDomainEvent(DomainEvent.of(ActionType.APPOINTMENT_CREATED, CLIENT_ID, snapshot()));

        verify(notificationSender, times(3)).send(any());
    }

    // endregion

    // region helpers

    private void stubAppointment(Appointment appointment) {
        when(notificationRepository.findAppointmentWithParties(APPOINTMENT_ID)).thenReturn(Optional.of(appointment));
        lenient()
                .when(preferenceService.enabledDeliveries(any(), any(NotificationKind.class)))
                .thenReturn(Set.of(DeliveryChannel.EMAIL));
    }

    private List<NotificationMessage> captureSentMessages() {
        ArgumentCaptor<NotificationMessage> captor = ArgumentCaptor.forClass(NotificationMessage.class);
        verify(notificationSender, atLeastOnce()).send(captor.capture());
        return captor.getAllValues();
    }

    private List<Integer> sentRecipientIds() {
        return captureSentMessages().stream()
                .map(NotificationMessage::recipientUserId)
                .toList();
    }

    // the owner transfers the business to the user with CLIENT_ID
    private BusinessTransferSnapshot transfer() {
        return new BusinessTransferSnapshot(15, 10, "Studio Test", OWNER_ID, "Owner Name", CLIENT_ID, "Client Name");
    }

    private void stubTransferParties() {
        when(userService.findActiveUserById(OWNER_ID)).thenReturn(user(OWNER_ID));
        when(userService.findActiveUserById(CLIENT_ID)).thenReturn(user(CLIENT_ID));
    }

    private User user(int id) {
        User user = new User();
        user.setId(id);
        user.setEmail("user" + id + "@example.com");
        return user;
    }

    private Appointment appointment(User client, User employeeUser, User owner) {
        Business business = new Business();
        business.setOwner(owner);

        ServiceItem service = new ServiceItem();
        service.setBusiness(business);

        Employee employee = new Employee();
        employee.setUser(employeeUser);
        employee.setBusiness(business);

        Appointment appointment = new Appointment();
        appointment.setId(APPOINTMENT_ID);
        appointment.setClient(client);
        appointment.setEmployee(employee);
        appointment.setServiceItem(service);
        return appointment;
    }

    private RefundSnapshot refund() {
        return new RefundSnapshot(
                APPOINTMENT_ID, "Studio Test", "Haircut", LocalDate.of(2026, 12, 1), BigDecimal.valueOf(60));
    }

    private AppointmentSnapshot snapshot() {
        return new AppointmentSnapshot(
                APPOINTMENT_ID,
                "Studio Test",
                "Haircut",
                "George Ionescu",
                "Maria Popescu",
                LocalDate.of(2026, 12, 1),
                LocalTime.of(10, 0),
                LocalTime.of(10, 45),
                AppointmentStatus.CONFIRMED,
                BigDecimal.valueOf(60));
    }

    // endregion
}
