package com.byteforge.setorabackend.notification;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

import com.byteforge.setorabackend.notification.dtos.NotificationResponseDto;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.SimpMessagingTemplate;

@ExtendWith(MockitoExtension.class)
class LiveNotificationPusherTest {

    private static final NotificationResponseDto NOTIFICATION = new NotificationResponseDto(
            1L,
            NotificationKind.BOOKING_CONFIRMED,
            "Booking confirmed",
            "Your booking is confirmed.",
            Instant.now(),
            false,
            null);

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @InjectMocks
    private LiveNotificationPusher pusher;

    // region onNotificationSaved

    @Test
    void onNotificationSaved_savedNotification_sendsToRecipientQueue() {
        pusher.onNotificationSaved(new NotificationSaved(100, NOTIFICATION));

        verify(messagingTemplate).convertAndSendToUser("100", "/queue/notifications", NOTIFICATION);
    }

    @Test
    void onNotificationSaved_brokerFails_doesNotThrow() {
        doThrow(new MessageDeliveryException("broker down"))
                .when(messagingTemplate)
                .convertAndSendToUser(anyString(), anyString(), any(Object.class));

        assertDoesNotThrow(() -> pusher.onNotificationSaved(new NotificationSaved(100, NOTIFICATION)));
    }

    // endregion
}
