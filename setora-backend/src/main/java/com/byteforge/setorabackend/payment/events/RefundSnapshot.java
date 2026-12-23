package com.byteforge.setorabackend.payment.events;

import com.byteforge.setorabackend.appointment.Appointment;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * What the user sees about a refund, frozen at the time of the action.
 * The appointment id links the refund to the paid appointment (and to the client who gets the money back);
 * the date is in the business timezone.
 */
public record RefundSnapshot(
        int appointmentId, String businessName, String serviceName, LocalDate appointmentDate, BigDecimal amount) {

    public static RefundSnapshot from(Appointment appointment, BigDecimal amount) {
        var service = appointment.getServiceItem();
        var business = service.getBusiness();

        return new RefundSnapshot(
                appointment.getId(),
                business.getName(),
                service.getName(),
                appointment
                        .getInterval()
                        .getStart()
                        .atZone(business.getTimezone())
                        .toLocalDate(),
                amount);
    }
}
