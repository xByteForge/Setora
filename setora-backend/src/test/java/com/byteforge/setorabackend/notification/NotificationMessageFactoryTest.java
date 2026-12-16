package com.byteforge.setorabackend.notification;

import static org.junit.jupiter.api.Assertions.*;

import com.byteforge.setorabackend.appointment.AppointmentStatus;
import com.byteforge.setorabackend.appointment.PaymentMethod;
import com.byteforge.setorabackend.appointment.dtos.AppointmentResponseDto;
import com.byteforge.setorabackend.appointment.events.AppointmentSnapshot;
import com.byteforge.setorabackend.notification.delivery.DeliveryChannel;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
import org.junit.jupiter.api.Test;

class NotificationMessageFactoryTest {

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

    // endregion

    // region helpers

    private NotificationMessage create(NotificationKind kind) {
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
        AppointmentResponseDto contact = new AppointmentResponseDto(
                77,
                1,
                10,
                "Haircut",
                45,
                100,
                "Maria Popescu",
                "+40722334455",
                "maria@example.com",
                20,
                "George Ionescu",
                LocalDate.of(2026, 12, 1),
                LocalTime.of(10, 0),
                LocalTime.of(10, 45),
                AppointmentStatus.CONFIRMED,
                BigDecimal.valueOf(60),
                PaymentMethod.PHYSICAL,
                null);
        return factory.create(kind, snapshot, contact, EnumSet.of(DeliveryChannel.EMAIL));
    }

    // endregion
}
