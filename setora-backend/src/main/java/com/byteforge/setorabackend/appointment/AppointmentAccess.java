package com.byteforge.setorabackend.appointment;

import com.byteforge.setorabackend.employees.model.Employee;
import org.springframework.security.access.AccessDeniedException;

/**
 * Who may act on appointments: the client themselves, the assigned employee and the business owner.
 */
public final class AppointmentAccess {

    private AppointmentAccess() {}

    public static void requireCanBook(int actorId, Integer clientId, Employee employee) {
        boolean bookingForThemselves = clientId != null && clientId == actorId;

        if (!bookingForThemselves && !isStaff(actorId, employee)) {
            throw new AccessDeniedException("You are not allowed to book this appointment");
        }
    }

    public static void requireCanManage(int actorId, Appointment appointment) {
        boolean isClient =
                appointment.getClient() != null && appointment.getClient().getId() == actorId;

        if (!isClient && !isStaff(actorId, appointment.getEmployee())) {
            throw new AccessDeniedException("You are not allowed to modify this appointment");
        }
    }

    // the assigned employee or the owner of the employee's business
    private static boolean isStaff(int actorId, Employee employee) {
        return employee.getUser().getId() == actorId
                || employee.getBusiness().getOwner().getId() == actorId;
    }
}
