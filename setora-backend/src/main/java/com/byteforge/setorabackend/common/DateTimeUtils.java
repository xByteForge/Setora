package com.byteforge.setorabackend.common;

import com.byteforge.setorabackend.error.exceptions.InvalidInputException;
import java.time.DateTimeException;
import java.time.ZoneId;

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
}
