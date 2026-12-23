package com.byteforge.setorabackend.common;

import com.byteforge.setorabackend.employees.model.Employee;
import com.byteforge.setorabackend.error.exceptions.InvalidInputException;
import com.byteforge.setorabackend.serviceItem.model.ServiceItem;

// checks that a business, its services and its employees fit together
public final class BusinessConsistency {

    private BusinessConsistency() {}

    public static void requireServiceInBusiness(ServiceItem service, int businessId) {
        if (service.getBusiness().getId() != businessId) {
            throw new InvalidInputException("Service does not belong to the specified business");
        }
    }

    public static void requireEmployeeInBusiness(Employee employee, int businessId) {
        if (employee.getBusiness().getId() != businessId) {
            throw new InvalidInputException("Employee does not belong to the specified business");
        }
    }

    public static void requirePerformsService(Employee employee, ServiceItem service) {
        boolean performsService = employee.getServiceItems().stream().anyMatch(item -> item.getId() == service.getId());
        if (!performsService) {
            throw new InvalidInputException("Employee does not perform this service");
        }
    }

    // the employee belongs to the business offering the service, is active and performs it
    public static void requireEmployeeWorksForService(Employee employee, ServiceItem service) {
        if (employee.getBusiness().getId() != service.getBusiness().getId()) {
            throw new InvalidInputException("Employee does not belong to the business offering this service");
        }
        requireActive(employee);
        requirePerformsService(employee, service);
    }

    public static void requireActive(ServiceItem service) {
        if (!service.isActive()) {
            throw new InvalidInputException("Service is not active");
        }
    }

    public static void requireActive(Employee employee) {
        if (!employee.isActive()) {
            throw new InvalidInputException("Employee is not active");
        }
    }
}
