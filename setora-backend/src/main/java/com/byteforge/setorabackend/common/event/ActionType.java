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
    BUSINESS_UPDATED("Business updated"),
    BUSINESS_DELETED("Business deleted"),
    EMPLOYEE_ADDED("Employee added"),
    EMPLOYEE_REMOVED("Employee removed"),
    REVIEW_CREATED("Review sent"),
    REVIEW_DELETED("Review deleted"),
    REFUND_ISSUED("Refund issued"), // published by the payment feature once it exists
    BUSINESS_TRANSFER_REQUESTED("Business transfer requested"),
    BUSINESS_TRANSFER_ACCEPTED("Business transfer accepted"),
    BUSINESS_TRANSFER_DECLINED("Business transfer declined"),
    BUSINESS_TRANSFER_CANCELLED("Business transfer cancelled");

    private final String title;

    ActionType(String title) {
        this.title = title;
    }

    public String getTitle() {
        return title;
    }
}
