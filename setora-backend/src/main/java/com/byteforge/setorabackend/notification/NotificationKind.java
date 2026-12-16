package com.byteforge.setorabackend.notification;

import com.byteforge.setorabackend.common.event.ActionType;
import java.util.Map;
import java.util.Optional;

/** The kinds of notifications a user can configure. Stored by name: do not rename existing constants. */
public enum NotificationKind {
    BOOKING_CONFIRMED("Booking confirmed"),
    BOOKING_CANCELLED("Booking cancelled"),
    // TODO reminder job: @EnableScheduling + a job that finds appointments starting in about 1 hour
    //  and a reminder_sent_at column on appointments, so each reminder is sent once
    REMINDER("Appointment reminder");

    // only these actions are relevant for notifications
    // TODO map a future reschedule ("moved") action here
    private static final Map<ActionType, NotificationKind> BY_ACTION = Map.of(
            ActionType.APPOINTMENT_CREATED, BOOKING_CONFIRMED,
            ActionType.APPOINTMENT_CANCELLED, BOOKING_CANCELLED);

    private final String title;

    NotificationKind(String title) {
        this.title = title;
    }

    public String getTitle() {
        return title;
    }

    public static Optional<NotificationKind> forAction(ActionType type) {
        return Optional.ofNullable(BY_ACTION.get(type));
    }
}
