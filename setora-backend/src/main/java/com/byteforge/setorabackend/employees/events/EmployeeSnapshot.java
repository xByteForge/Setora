package com.byteforge.setorabackend.employees.events;

import com.byteforge.setorabackend.employees.model.Employee;

/**
 * What the user sees about an employee in their history, frozen at the time of the action.
 * The userId is kept because, once the employee is removed, it is the only link to the person to notify.
 */
public record EmployeeSnapshot(int employeeId, String businessName, String employeeName, int userId) {

    public static EmployeeSnapshot from(Employee employee) {
        return new EmployeeSnapshot(
                employee.getId(),
                employee.getBusiness().getName(),
                employee.getUser().getName(),
                employee.getUser().getId());
    }
}
