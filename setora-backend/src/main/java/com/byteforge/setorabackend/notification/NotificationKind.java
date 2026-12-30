package com.byteforge.setorabackend.notification;

import com.byteforge.setorabackend.common.event.ActionType;
import java.util.Map;
import java.util.Optional;

/** The kinds of notifications a user can configure. Stored by name: do not rename existing constants. */
public enum NotificationKind {
    BOOKING_CONFIRMED("Booking confirmed", true),
    BOOKING_CANCELLED("Booking cancelled", true),
    // TODO reminder job: @EnableScheduling + a job that finds appointments starting in about 1 hour
    //  and a reminder_sent_at column on appointments, so each reminder is sent once
    REMINDER("Appointment reminder", true),
    BOOKING_UPDATED("Booking updated", false),
    REVIEW_RECEIVED("Review received", false),
    EMPLOYMENT_CHANGED("Employment changed", false),
    REFUND_RECEIVED("Refund received", true),
    BUSINESS_TRANSFER("Business transfer", true);

    // only these actions are relevant for notifications
    // TODO map a future reschedule ("moved") action here
    private static final Map<ActionType, NotificationKind> BY_ACTION = Map.ofEntries(
            Map.entry(ActionType.APPOINTMENT_CREATED, BOOKING_CONFIRMED),
            Map.entry(ActionType.APPOINTMENT_CANCELLED, BOOKING_CANCELLED),
            Map.entry(ActionType.APPOINTMENT_UPDATED, BOOKING_UPDATED),
            Map.entry(ActionType.REVIEW_CREATED, REVIEW_RECEIVED),
            Map.entry(ActionType.EMPLOYEE_ADDED, EMPLOYMENT_CHANGED),
            Map.entry(ActionType.EMPLOYEE_REMOVED, EMPLOYMENT_CHANGED),
            Map.entry(ActionType.REFUND_ISSUED, REFUND_RECEIVED),
            Map.entry(ActionType.BUSINESS_TRANSFER_REQUESTED, BUSINESS_TRANSFER),
            Map.entry(ActionType.BUSINESS_TRANSFER_ACCEPTED, BUSINESS_TRANSFER),
            Map.entry(ActionType.BUSINESS_TRANSFER_DECLINED, BUSINESS_TRANSFER),
            Map.entry(ActionType.BUSINESS_TRANSFER_CANCELLED, BUSINESS_TRANSFER));

    private final String title;

    // false: only in-app until the user turns email/SMS on for this kind
    private final boolean externalByDefault;

    NotificationKind(String title, boolean externalByDefault) {
        this.title = title;
        this.externalByDefault = externalByDefault;
    }

    public String getTitle() {
        return title;
    }

    public boolean isExternalByDefault() {
        return externalByDefault;
    }

    public static Optional<NotificationKind> forAction(ActionType type) {
        return Optional.ofNullable(BY_ACTION.get(type));
    }
}
