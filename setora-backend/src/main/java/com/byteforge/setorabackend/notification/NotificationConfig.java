package com.byteforge.setorabackend.notification;

import com.byteforge.setorabackend.notification.delivery.ChannelDeliveryDecorator;
import com.byteforge.setorabackend.notification.delivery.DeliveryChannel;
import com.byteforge.setorabackend.notification.delivery.DeliveryGateway;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

@Configuration
public class NotificationConfig {

    /**
     * The saved notification, with one decorator per extra delivery channel on top.
     * A new channel = a {@link DeliveryChannel} constant + a {@link DeliveryGateway} bean + one layer here.
     */
    @Bean
    @Primary
    public NotificationSender notificationSender(
            @Qualifier("inAppNotificationSender") NotificationSender inApp,
            @Qualifier("emailDeliveryGateway") DeliveryGateway emailGateway,
            @Qualifier("smsDeliveryGateway") DeliveryGateway smsGateway) {
        NotificationSender withEmail = new ChannelDeliveryDecorator(inApp, DeliveryChannel.EMAIL, emailGateway);
        return new ChannelDeliveryDecorator(withEmail, DeliveryChannel.SMS, smsGateway);
    }
}
