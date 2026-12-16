package com.byteforge.setorabackend.notification;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.byteforge.setorabackend.appointment.AppointmentService;
import com.byteforge.setorabackend.appointment.AppointmentStatus;
import com.byteforge.setorabackend.appointment.PaymentMethod;
import com.byteforge.setorabackend.appointment.dtos.AppointmentResponseDto;
import com.byteforge.setorabackend.appointment.events.AppointmentSnapshot;
import com.byteforge.setorabackend.common.event.ActionType;
import com.byteforge.setorabackend.common.event.DomainEvent;
import com.byteforge.setorabackend.notification.delivery.DeliveryChannel;
import com.byteforge.setorabackend.notification.preference.NotificationPreferenceService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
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
    private static final int CLIENT_ID = 100;
    private static final String CLIENT_EMAIL = "maria@example.com";
    private static final String CLIENT_PHONE = "+40722334455";

    @Mock
    private AppointmentService appointmentService;

    @Mock
    private NotificationPreferenceService preferenceService;

    @Mock
    private NotificationSender notificationSender;

    private NotificationListener listener;

    @BeforeEach
    void setUp() {
        listener = new NotificationListener(
                appointmentService, preferenceService, new NotificationMessageFactory(), notificationSender);
    }

    // region onDomainEvent

    @Test
    void onDomainEvent_typeWithoutKind_sendsNothing() {
        listener.onDomainEvent(DomainEvent.of(ActionType.APPOINTMENT_UPDATED, CLIENT_ID, snapshot()));

        verifyNoInteractions(appointmentService, preferenceService, notificationSender);
    }

    @Test
    void onDomainEvent_payloadNotAppointment_sendsNothing() {
        listener.onDomainEvent(DomainEvent.of(ActionType.APPOINTMENT_CREATED, CLIENT_ID, "not an appointment"));

        verifyNoInteractions(appointmentService, preferenceService, notificationSender);
    }

    @Test
    void onDomainEvent_appointmentCreated_sendsBookingConfirmedMessage() {
        stubContact(contact(CLIENT_ID), EnumSet.of(DeliveryChannel.EMAIL));

        listener.onDomainEvent(DomainEvent.of(ActionType.APPOINTMENT_CREATED, CLIENT_ID, snapshot()));

        NotificationMessage message = captureSentMessage();
        assertEquals(NotificationKind.BOOKING_CONFIRMED, message.kind());
        assertEquals(CLIENT_ID, message.recipientUserId());
    }

    @Test
    void onDomainEvent_appointmentCancelled_sendsBookingCancelledMessage() {
        stubContact(contact(CLIENT_ID), EnumSet.of(DeliveryChannel.EMAIL));

        listener.onDomainEvent(DomainEvent.of(ActionType.APPOINTMENT_CANCELLED, CLIENT_ID, snapshot()));

        assertEquals(NotificationKind.BOOKING_CANCELLED, captureSentMessage().kind());
    }

    @Test
    void onDomainEvent_enabledDeliveries_passedInMessage() {
        stubContact(contact(CLIENT_ID), EnumSet.of(DeliveryChannel.EMAIL, DeliveryChannel.SMS));

        listener.onDomainEvent(DomainEvent.of(ActionType.APPOINTMENT_CREATED, CLIENT_ID, snapshot()));

        assertEquals(
                EnumSet.of(DeliveryChannel.EMAIL, DeliveryChannel.SMS),
                captureSentMessage().deliveries());
    }

    @Test
    void onDomainEvent_guestAppointment_usesGuestContact() {
        AppointmentResponseDto guest = contact(null);
        when(appointmentService.getAppointmentById(APPOINTMENT_ID)).thenReturn(guest);
        when(preferenceService.enabledDeliveries(null, NotificationKind.BOOKING_CONFIRMED))
                .thenReturn(EnumSet.of(DeliveryChannel.EMAIL));

        listener.onDomainEvent(DomainEvent.of(ActionType.APPOINTMENT_CREATED, 50, snapshot()));

        NotificationMessage message = captureSentMessage();
        assertNull(message.recipientUserId());
        assertEquals(CLIENT_EMAIL, message.email());
        assertEquals(CLIENT_PHONE, message.phone());
    }

    @Test
    void onDomainEvent_senderFails_doesNotThrow() {
        stubContact(contact(CLIENT_ID), EnumSet.of(DeliveryChannel.EMAIL));
        doThrow(new IllegalStateException("db down")).when(notificationSender).send(any());

        assertDoesNotThrow(
                () -> listener.onDomainEvent(DomainEvent.of(ActionType.APPOINTMENT_CREATED, CLIENT_ID, snapshot())));
    }

    // endregion

    // region helpers

    private void stubContact(AppointmentResponseDto contact, Set<DeliveryChannel> deliveries) {
        when(appointmentService.getAppointmentById(APPOINTMENT_ID)).thenReturn(contact);
        when(preferenceService.enabledDeliveries(eq(contact.clientId()), any(NotificationKind.class)))
                .thenReturn(deliveries);
    }

    private NotificationMessage captureSentMessage() {
        ArgumentCaptor<NotificationMessage> captor = ArgumentCaptor.forClass(NotificationMessage.class);
        verify(notificationSender).send(captor.capture());
        return captor.getValue();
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

    private AppointmentResponseDto contact(Integer clientId) {
        return new AppointmentResponseDto(
                APPOINTMENT_ID,
                1,
                10,
                "Haircut",
                45,
                clientId,
                "Maria Popescu",
                CLIENT_PHONE,
                CLIENT_EMAIL,
                20,
                "George Ionescu",
                LocalDate.of(2026, 12, 1),
                LocalTime.of(10, 0),
                LocalTime.of(10, 45),
                AppointmentStatus.CONFIRMED,
                BigDecimal.valueOf(60),
                PaymentMethod.PHYSICAL,
                null);
    }

    // endregion
}
