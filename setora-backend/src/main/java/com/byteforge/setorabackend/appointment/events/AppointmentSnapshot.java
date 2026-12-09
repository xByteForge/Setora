package com.byteforge.setorabackend.appointment.events;

import com.byteforge.setorabackend.appointment.Appointment;
import com.byteforge.setorabackend.appointment.AppointmentStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

/**
 * What the user sees about an appointment in their history, frozen at the time of the action.
 * The id is kept only so the frontend can link to the appointment; date and times are in the business timezone.
 */
public record AppointmentSnapshot(
        int appointmentId,
        String businessName,
        String serviceName,
        String employeeName,
        String clientName,
        LocalDate date,
        LocalTime startTime,
        LocalTime endTime,
        AppointmentStatus status,
        BigDecimal price) {

    public static AppointmentSnapshot from(Appointment appointment) {
        var service = appointment.getServiceItem();
        var business = service.getBusiness();
        var client = appointment.getClient();
        ZoneId zone = business.getTimezone();

        var start = appointment.getInterval().getStart().atZone(zone);
        var end = appointment.getInterval().getEnd().atZone(zone);

        return new AppointmentSnapshot(
                appointment.getId(),
                business.getName(),
                service.getName(),
                appointment.getEmployee().getUser().getName(),
                client != null ? client.getName() : appointment.getClientName(),
                start.toLocalDate(),
                start.toLocalTime(),
                end.toLocalTime(),
                appointment.getStatus(),
                appointment.getPriceAtAppointment());
    }
}
