package com.byteforge.setorabackend.notification;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.byteforge.setorabackend.notification.delivery.DeliveryChannel;
import java.util.EnumSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class InAppNotificationSenderTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private InAppNotificationSender sender;

    // region send

    @Test
    void send_registeredUser_savesUnreadNotification() {
        stubSave();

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

    @Test
    void send_registeredUser_publishesNotificationSaved() {
        stubSave();

        sender.send(message(100));

        ArgumentCaptor<NotificationSaved> captor = ArgumentCaptor.forClass(NotificationSaved.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertEquals(100, captor.getValue().recipientId());
        assertEquals("Booking confirmed", captor.getValue().notification().title());
    }

    @Test
    void send_messageWithReferenceId_savesReferenceId() {
        stubSave();

        sender.send(new NotificationMessage(
                100,
                "maria@example.com",
                null,
                NotificationKind.BUSINESS_TRANSFER,
                "Business transfer",
                "Ana Pop wants to transfer the ownership of Studio Test to you.",
                EnumSet.of(DeliveryChannel.EMAIL),
                15L));

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        assertEquals(15L, captor.getValue().getReferenceId());
    }

    @Test
    void send_guest_publishesNothing() {
        sender.send(message(null));

        verifyNoInteractions(eventPublisher);
    }

    // endregion

    // region helpers

    private void stubSave() {
        when(notificationRepository.save(any(Notification.class))).thenAnswer(call -> {
            Notification notification = call.getArgument(0);
            notification.setId(1L);
            return notification;
        });
    }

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
