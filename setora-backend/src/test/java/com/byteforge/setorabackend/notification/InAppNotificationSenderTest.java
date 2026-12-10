package com.byteforge.setorabackend.notification;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.byteforge.setorabackend.notification.delivery.DeliveryChannel;
import java.util.EnumSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class InAppNotificationSenderTest {

    @Mock
    private NotificationRepository notificationRepository;

    @InjectMocks
    private InAppNotificationSender sender;

    // region send

    @Test
    void send_registeredUser_savesUnreadNotification() {
        sender.send(message(100));

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        Notification saved = captor.getValue();
        assertEquals(100, saved.getRecipientId());
        assertEquals(NotificationKind.BOOKING_CONFIRMED, saved.getKind());
        assertEquals("Booking confirmed", saved.getTitle());
        assertEquals("Your booking is confirmed", saved.getBody());
        assertNotNull(saved.getCreatedAt());
        assertFalse(saved.isRead());
    }

    @Test
    void send_guest_savesNothing() {
        sender.send(message(null));

        verifyNoInteractions(notificationRepository);
    }

    // endregion

    // region helpers

    private NotificationMessage message(Integer recipientUserId) {
        return new NotificationMessage(
                recipientUserId,
                "maria@example.com",
                null,
                NotificationKind.BOOKING_CONFIRMED,
                "Booking confirmed",
                "Your booking is confirmed",
                EnumSet.of(DeliveryChannel.EMAIL));
    }

    // endregion
}
