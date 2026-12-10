package com.byteforge.setorabackend.notification.preference;

import com.byteforge.setorabackend.notification.NotificationKind;
import com.byteforge.setorabackend.notification.delivery.DeliveryChannel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

/** One checkbox of a user: a delivery channel turned on or off for one kind of notification. */
@Entity
@Table(
        name = "notification_preferences",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_notification_preference",
                        columnNames = {"user_id", "kind", "channel"}))
@Getter
@Setter
public class NotificationPreference {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private int userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationKind kind;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeliveryChannel channel;

    @Column(nullable = false)
    private boolean enabled;
}
