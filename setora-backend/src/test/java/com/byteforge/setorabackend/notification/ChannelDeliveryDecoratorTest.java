package com.byteforge.setorabackend.notification;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.byteforge.setorabackend.notification.delivery.ChannelDeliveryDecorator;
import com.byteforge.setorabackend.notification.delivery.DeliveryChannel;
import com.byteforge.setorabackend.notification.delivery.DeliveryGateway;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ChannelDeliveryDecoratorTest {

    @Mock
    private NotificationSender inner;

    @Mock
    private DeliveryGateway gateway;

    private ChannelDeliveryDecorator decorator;

    @BeforeEach
    void setUp() {
        decorator = new ChannelDeliveryDecorator(inner, DeliveryChannel.EMAIL, gateway);
    }

    // region send

    @Test
    void send_channelRequested_callsInnerThenGateway() {
        NotificationMessage message = message(EnumSet.of(DeliveryChannel.EMAIL));

        decorator.send(message);

        InOrder order = inOrder(inner, gateway);
        order.verify(inner).send(message);
        order.verify(gateway).deliver(message);
    }

    @Test
    void send_channelNotRequested_callsOnlyInner() {
        NotificationMessage message = message(EnumSet.of(DeliveryChannel.SMS));

        decorator.send(message);

        verify(inner).send(message);
        verifyNoInteractions(gateway);
    }

    @Test
    void send_innerFails_doesNotDeliver() {
        NotificationMessage message = message(EnumSet.of(DeliveryChannel.EMAIL));
        doThrow(new IllegalStateException("db down")).when(inner).send(any());

        assertThrows(IllegalStateException.class, () -> decorator.send(message));

        verifyNoInteractions(gateway);
    }

    // endregion

    // region helpers

    private NotificationMessage message(Set<DeliveryChannel> deliveries) {
        return new NotificationMessage(
                100,
                "maria@example.com",
                "+40722334455",
                NotificationKind.BOOKING_CONFIRMED,
                "Booking confirmed",
                "Your booking is confirmed",
                deliveries);
    }

    // endregion
}
