package com.byteforge.setorabackend.common;

import com.byteforge.setorabackend.error.exceptions.InvalidInputException;
import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

public final class DateTimeUtils {
    private DateTimeUtils() {}

    public static ZoneId parseZoneId(String rawTimezone) {
        if (rawTimezone == null || rawTimezone.isBlank()) {
            throw new InvalidInputException("Timezone is required");
        }
        try {
            return ZoneId.of(rawTimezone.trim());
        } catch (DateTimeException ex) {
            throw new InvalidInputException("Invalid timezone: " + rawTimezone);
        }
    }

    /**
     * Throws if {@code appointmentLocalStartTime}, relative to {@code businessTimeZone}, is after the current local time in the {@code businessTimeZone}}
     * @param businessTimezone business timezone id
     * @param appointmentLocalStartTime start local datetime of the appointment
     */
    public static void requireAppointmentDateAfterLocalBusinessTime(
            ZoneId businessTimezone, LocalDateTime appointmentLocalStartTime) {
        if (ZonedDateTime.now(businessTimezone).isAfter(appointmentLocalStartTime.atZone(businessTimezone))) {
            throw new InvalidInputException("Chosen appointment time has passed. It is after business time.");
        }
    }
}
