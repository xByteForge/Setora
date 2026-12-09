package com.byteforge.setorabackend.common.event;

/**
 * Every action that can be published as a {@link DomainEvent}.
 * Stored by name in the database: do not rename existing constants.
 */
public enum ActionType {
    APPOINTMENT_CREATED("Appointment created"),
    APPOINTMENT_UPDATED("Appointment updated"),
    APPOINTMENT_CANCELLED("Appointment cancelled"),
    BUSINESS_CREATED("Business created"),
    BUSINESS_DELETED("Business deleted"),
    EMPLOYEE_ADDED("Employee added"), // TODO not implemented yet
    EMPLOYEE_REMOVED("Employee removed"), // TODO not implemented yet
    REVIEW_CREATED("Review sent"),
    REVIEW_DELETED("Review deleted");

    private final String title;

    ActionType(String title) {
        this.title = title;
    }

    public String getTitle() {
        return title;
    }
}
