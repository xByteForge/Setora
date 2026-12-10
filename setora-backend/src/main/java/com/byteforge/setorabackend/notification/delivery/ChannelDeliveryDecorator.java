package com.byteforge.setorabackend.notification.delivery;

import com.byteforge.setorabackend.notification.NotificationMessage;
import com.byteforge.setorabackend.notification.NotificationSender;

/**
 * Adds one delivery channel on top of another sender: the inner sender runs first,
 * then the message is handed to the gateway if the recipient wants this channel.
 */
public class ChannelDeliveryDecorator implements NotificationSender {

    private final NotificationSender inner;
    private final DeliveryChannel channel;
    private final DeliveryGateway gateway;

    public ChannelDeliveryDecorator(NotificationSender inner, DeliveryChannel channel, DeliveryGateway gateway) {
        this.inner = inner;
        this.channel = channel;
        this.gateway = gateway;
    }

    @Override
    public void send(NotificationMessage message) {
        inner.send(message);

        if (message.deliveries().contains(channel)) {
            gateway.deliver(message);
        }
    }
}
