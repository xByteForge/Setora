package com.byteforge.setorabackend.integration.appointment;

import com.byteforge.setorabackend.appointment.AppointmentStatus;
import com.byteforge.setorabackend.integration.AbstractTest;
import java.time.LocalTime;
import org.junit.jupiter.api.BeforeAll;

public abstract class AbstractAppointmentTest extends AbstractTest {

    public static String URL = "/api/appointments";

    @BeforeAll
    void setUpAppointmentFixtures() {

        createAppointment(AppointmentStatus.CONFIRMED, TEST_DATE, LocalTime.of(9, 0));
        createAppointment(AppointmentStatus.CONFIRMED, TEST_DATE, LocalTime.of(10, 0));

        createAppointment(AppointmentStatus.UNAVAILABLE, TEST_DATE, LocalTime.of(11, 0));
        createAppointment(AppointmentStatus.UNAVAILABLE, TEST_DATE, LocalTime.of(12, 0));
        createAppointment(AppointmentStatus.UNAVAILABLE, TEST_DATE, LocalTime.of(13, 0));

        createAppointment(AppointmentStatus.CANCELLED, TEST_DATE, LocalTime.of(14, 0));

        createAppointment(AppointmentStatus.CONFIRMED, TEST_DATE.minusDays(1), LocalTime.of(23, 30));

        createAppointment(AppointmentStatus.CONFIRMED, TEST_DATE.plusDays(1), LocalTime.MIDNIGHT);
    }
}
