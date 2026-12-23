package com.byteforge.setorabackend.appointment;

import com.byteforge.setorabackend.appointment.dtos.*;
import com.byteforge.setorabackend.appointment.events.AppointmentSnapshot;
import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.business.service.BusinessService;
import com.byteforge.setorabackend.common.BusinessConsistency;
import com.byteforge.setorabackend.common.DateTimeInterval;
import com.byteforge.setorabackend.common.DateTimeUtils;
import com.byteforge.setorabackend.common.TimeInterval;
import com.byteforge.setorabackend.common.event.ActionType;
import com.byteforge.setorabackend.common.event.DomainEvent;
import com.byteforge.setorabackend.employees.model.Employee;
import com.byteforge.setorabackend.employees.model.WorkSchedule;
import com.byteforge.setorabackend.employees.service.EmployeeService;
import com.byteforge.setorabackend.error.exceptions.ConflictException;
import com.byteforge.setorabackend.error.exceptions.DataConflictException;
import com.byteforge.setorabackend.error.exceptions.InvalidInputException;
import com.byteforge.setorabackend.error.exceptions.InvalidStateException;
import com.byteforge.setorabackend.serviceItem.model.ServiceItem;
import com.byteforge.setorabackend.serviceItem.service.ServiceItemService;
import com.byteforge.setorabackend.user.User;
import com.byteforge.setorabackend.user.UserService;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import java.time.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final BusinessService businessService;
    private final ServiceItemService serviceItemService;
    private final EmployeeService employeeService;
    private final UserService userService;
    private final ApplicationEventPublisher eventPublisher;

    public AppointmentsTodaySummaryDto getDailySummary(int businessId, LocalDate date) {
        if (businessId <= 0) {
            throw new InvalidInputException("Business id must be positive");
        }
        Business business = businessService.findById(businessId);

        ZoneId zone = business.getTimezone();

        Instant start = date.atStartOfDay(zone).toInstant();
        Instant end = date.plusDays(1).atStartOfDay(zone).toInstant();

        AppointmentsTodaySummaryProjection summary = appointmentRepository.getDailySummary(
                businessId,
                start,
                end,
                AppointmentStatus.CONFIRMED,
                AppointmentStatus.UNAVAILABLE,
                AppointmentStatus.CANCELLED);

        return new AppointmentsTodaySummaryDto(
                Math.toIntExact(summary.getTotal()),
                Math.toIntExact(summary.getConfirmed()),
                Math.toIntExact(summary.getPending()),
                Math.toIntExact(summary.getCancelled()));
    }

    @Transactional(readOnly = true)
    public AppointmentResponseDto getAppointmentById(int id) {
        if (id <= 0) {
            throw new InvalidInputException("Id must be positive");
        }

        Appointment appointment = appointmentRepository
                .findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Appointment not found"));

        return AppointmentMapper.toResponseDto(appointment);
    }

    @Transactional
    public AppointmentResponseDto cancelAppointment(int id, int actorId) {
        if (id <= 0) throw new InvalidInputException("Appointment id must be positive");
        Appointment appointment = appointmentRepository
                .findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Appointment not found"));

        AppointmentAccess.requireCanManage(actorId, appointment);

        if (appointment.getStatus() == AppointmentStatus.CANCELLED) {
            throw new InvalidStateException("Appointment is already cancelled");
        }

        appointment.setStatus(AppointmentStatus.CANCELLED);
        Appointment savedAppointment = appointmentRepository.save(appointment);

        eventPublisher.publishEvent(
                DomainEvent.of(ActionType.APPOINTMENT_CANCELLED, actorId, AppointmentSnapshot.from(savedAppointment)));

        return AppointmentMapper.toResponseDto(savedAppointment);
    }

    @Transactional
    public AppointmentResponseDto updateAppointment(int id, UpdateAppointmentRequestDto request, int actorId) {
        if (id <= 0) {
            throw new InvalidInputException("Id must be positive");
        }
        Appointment appointment = appointmentRepository
                .findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Appointment not found"));

        AppointmentAccess.requireCanManage(actorId, appointment);

        if (appointment.getStatus() == AppointmentStatus.CANCELLED
                || appointment.getStatus() == AppointmentStatus.UNAVAILABLE) {
            throw new InvalidStateException("This appointment cannot be modified");
        }

        if (request == null
                || (request.surname() == null
                        && request.firstname() == null
                        && request.email() == null
                        && request.phoneNumber() == null
                        && request.clientNote() == null)) {
            throw new InvalidInputException("At least one field must be provided");
        }

        User client = appointment.getClient();

        boolean updatingClient = request.surname() != null
                || request.firstname() != null
                || request.email() != null
                || request.phoneNumber() != null;

        if (updatingClient) {
            userService.updateClientDetails(
                    client, request.surname(), request.firstname(), request.email(), request.phoneNumber());
        }

        if (request.clientNote() != null) {
            appointment.setClientNote(request.clientNote());
        }

        Appointment savedAppointment = appointmentRepository.save(appointment);

        eventPublisher.publishEvent(
                DomainEvent.of(ActionType.APPOINTMENT_UPDATED, actorId, AppointmentSnapshot.from(savedAppointment)));

        return AppointmentMapper.toResponseDto(savedAppointment);
    }

    @Transactional
    public AppointmentResponseDto createAppointment(@Valid CreateAppointmentRequestDto request, int actorId) {
        if (request == null) {
            throw new InvalidInputException("Request body is required");
        }

        if (request.serviceId() == null) {
            throw new InvalidInputException("serviceId is required");
        }

        if (request.employeeId() == null) {
            throw new InvalidInputException("employeeId is required");
        }

        if (request.date() == null) {
            throw new InvalidInputException("date is required");
        }

        if (request.startTime() == null) {
            throw new InvalidInputException("startTime is required");
        }

        // a client without an account is booked through createGuestAppointment
        if (request.clientId() == null) {
            throw new InvalidInputException("clientId is required");
        }

        ServiceItem service = serviceItemService.findById(request.serviceId());
        Employee employee = employeeService.findByIdForUpdate(request.employeeId());

        Business business = service.getBusiness();

        BusinessConsistency.requireEmployeeWorksForService(employee, service);
        validateEmployeeService(employee, service);

        if (request.businessId() != null) {
            BusinessConsistency.requireServiceInBusiness(service, request.businessId());
        }

        AppointmentAccess.requireCanBook(actorId, request.clientId(), employee);

        User client = null;
        String clientName = null;
        String clientEmail = null;
        String clientPhone = null;

        if (request.clientId() != null) {
            client = userService.findActiveUserById(request.clientId());
        } else {
            if (request.clientName() == null || request.clientName().isBlank()) {
                throw new InvalidInputException("clientName is required when clientId is not provided");
            }

            if ((request.clientEmail() == null || request.clientEmail().isBlank())
                    && (request.clientPhone() == null || request.clientPhone().isBlank())) {
                throw new InvalidInputException(
                        "At least one of clientEmail or clientPhone must be provided when clientId is not provided");
            }

            clientName = request.clientName().trim();

            clientEmail =
                    request.clientEmail() != null && !request.clientEmail().isBlank()
                            ? request.clientEmail().trim().toLowerCase(Locale.ROOT)
                            : null;

            clientPhone =
                    request.clientPhone() != null && !request.clientPhone().isBlank()
                            ? request.clientPhone().trim()
                            : null;
        }

        ZoneId timezone = business.getTimezone() != null ? business.getTimezone() : ZoneId.of("Europe/Bucharest");

        ZonedDateTime start = request.date().atTime(request.startTime()).atZone(timezone);

        ZonedDateTime end = start.plusMinutes(service.getDurationMinutes());
        DateTimeUtils.requireAppointmentDateAfterLocalBusinessTime(
                timezone, request.date().atTime(request.startTime()));

        Appointment appointment = new Appointment();
        appointment.setClient(client);
        appointment.setClientName(clientName);
        appointment.setClientEmail(clientEmail);
        appointment.setClientPhone(clientPhone);

        appointment.setEmployee(employee);
        appointment.setServiceItem(service);

        appointment.setInterval(new DateTimeInterval(start.toInstant(), end.toInstant()));

        PaymentMethod paymentMethod = request.paymentMethod() != null
                ? request.paymentMethod()
                : (service.getPaymentMethod() != null ? service.getPaymentMethod() : PaymentMethod.PHYSICAL);

        appointment.setPaymentMethod(paymentMethod);
        appointment.setPriceAtAppointment(service.getPrice());

        AppointmentStatus status = request.status() != null ? request.status() : AppointmentStatus.CONFIRMED;

        appointment.setStatus(status);
        appointment.setClientNote(request.clientNote());

        if (existsOverlappingAppointments(appointment)) {
            throw new InvalidStateException("The selected time slot is not available");
        }

        try {
            Appointment saved = appointmentRepository.save(appointment);
            eventPublisher.publishEvent(
                    DomainEvent.of(ActionType.APPOINTMENT_CREATED, actorId, AppointmentSnapshot.from(saved)));
            return AppointmentMapper.toResponseDto(saved);
        } catch (DataIntegrityViolationException e) {
            throw new DataConflictException("Appointment data violates database constraints", e);
        }
    }

    @Transactional
    public AppointmentResponseDto createGuestAppointment(
            @Valid CreateAppointmentGhostClientRequestDto request, int actorId) {
        ServiceItem service = serviceItemService.findById(request.serviceId());
        Employee employee = employeeService.findByIdForUpdate(request.employeeId());

        Business business = service.getBusiness();

        validateEmployeeService(employee, service);
        BusinessConsistency.requireEmployeeWorksForService(employee, service);
        BusinessConsistency.requireServiceInBusiness(service, request.businessId());

        ZoneId timezone = business.getTimezone() != null ? business.getTimezone() : ZoneId.of("Europe/Bucharest");
        DateTimeUtils.requireAppointmentDateAfterLocalBusinessTime(
                timezone, request.date().atTime(request.startTime()));

        // phone/walk-in bookings are made by staff only
        AppointmentAccess.requireCanBook(actorId, null, employee);

        Appointment appointment = AppointmentMapper.toEntity(request, employee, service, null, timezone);

        appointment.setClientName(request.clientName());
        appointment.setClientEmail(request.clientEmail());
        appointment.setClientPhone(request.clientPhone());

        appointment.setClientNote(request.clientNote());

        if (existsOverlappingAppointments(appointment)) {
            throw new InvalidStateException("The selected time slot is not available");
        }

        Appointment saved = appointmentRepository.save(appointment);

        eventPublisher.publishEvent(
                DomainEvent.of(ActionType.APPOINTMENT_CREATED, actorId, AppointmentSnapshot.from(saved)));

        return AppointmentMapper.toResponseDto(saved);
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponseDto> getAppointments(
            Integer businessId,
            Integer clientId,
            Integer serviceId,
            String statusValue,
            LocalDate startDate,
            LocalDate endDate) {
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new InvalidInputException("Invalid date range");
        }

        if ((startDate == null) != (endDate == null)) {
            throw new InvalidInputException("Both startDate and endDate must be provided");
        }

        AppointmentStatus status = null;

        if (statusValue != null) {
            try {
                status = AppointmentStatus.valueOf(statusValue.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new InvalidInputException("Invalid appointment status");
            }
        }

        Instant rangeStart = null;
        Instant rangeEnd = null;

        if (startDate != null) {
            ZoneId zone;

            if (businessId != null) {
                zone = businessService.findById(businessId).getTimezone();
            } else {
                zone = ZoneId.of("UTC");
            }

            rangeStart = startDate.atStartOfDay(zone).toInstant();
            rangeEnd = endDate.plusDays(1).atStartOfDay(zone).toInstant();
        }

        Specification<Appointment> specification = AppointmentSpecifications.filterAppointments(
                businessId, clientId, serviceId, status, rangeStart, rangeEnd);

        return appointmentRepository.findAll(specification, Sort.by(Sort.Direction.ASC, "interval.start")).stream()
                .map(AppointmentMapper::toResponseDto)
                .toList();
    }

    public List<Appointment> findByBusinessIdAndDateRange(Integer businessId, Instant start, Instant end) {
        return appointmentRepository.findByBusinessIdAndDateRange(businessId, start, end);
    }

    private void validateEmployeeService(Employee employee, ServiceItem service) {
        if (!employee.isActive() || employee.getUser().isDeleted())
            throw new ConflictException("Employee is not active");

        if (!service.isActive()) throw new ConflictException("Service is inactive");

        boolean assigned = employee.getServiceItems().stream().anyMatch(item -> item.getId() == service.getId());

        if (!assigned) throw new ConflictException("Employee is not assigned to this service");
    }

    public List<Appointment> findByEmployeeIdInInterval(int employeeId, Instant start, Instant end) {
        if (start == null || end == null || !start.isBefore(end)) {
            throw new IllegalArgumentException("Invalid date interval");
        }
        return appointmentRepository.findByEmployee_IdOnDate(employeeId, start, end);
    }

    @Transactional(readOnly = true)
    public List<Appointment> findByEmployeeIdOnDate(int employeeId, LocalDate date) {
        Employee employee = employeeService.findById(employeeId);
        ZoneId zone = employee.getBusiness().getTimezone();

        Instant start = date.atStartOfDay(zone).toInstant();
        Instant end = date.plusDays(1).atStartOfDay(zone).toInstant();

        return appointmentRepository.findByEmployee_IdOnDate(employeeId, start, end);
    }

    /**
     * Returns true if the appointment cannot be placed: it is outside the employee's working hours
     * for that day, it overlaps an unavailable slot, or it overlaps another non-cancelled appointment
     * of the employee.
     */
    private boolean existsOverlappingAppointments(Appointment appointment) {
        Employee employee = appointment.getEmployee();
        ZoneId zone = employee.getBusiness().getTimezone() != null
                ? employee.getBusiness().getTimezone()
                : ZoneId.of("Europe/Bucharest");

        // checks working hours
        ZonedDateTime start = appointment.getInterval().getStart().atZone(zone);
        ZonedDateTime end = appointment.getInterval().getEnd().atZone(zone);
        LocalDate date = start.toLocalDate();

        // a working day never passes midnight
        if (!end.toLocalDate().equals(date)) {
            return true;
        }

        Optional<WorkSchedule> workSchedule =
                employeeService.findWorkScheduleByEmployeeId(employee.getId(), date.getDayOfWeek());
        if (workSchedule.isEmpty()) {
            return true;
        }

        TimeInterval workingHours = workSchedule.get().getInterval();
        LocalTime startTime = start.toLocalTime();
        LocalTime endTime = end.toLocalTime();

        if (startTime.isBefore(workingHours.getStart()) || endTime.isAfter(workingHours.getEnd())) {
            return true;
        }
        // checks unavailable slots
        TimeInterval requested = new TimeInterval(startTime, endTime);
        boolean overlapsUnavailable =
                employeeService.getUnavailableSlots(employee.getId(), date, null, null).slots().stream()
                        .anyMatch(slot -> new TimeInterval(slot.start(), slot.end()).overlaps(requested));
        if (overlapsUnavailable) {
            return true;
        }

        Instant dayStart = date.atStartOfDay(zone).toInstant();
        Instant dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant();

        // checks other existing appointments
        return appointmentRepository.findByEmployee_IdOnDate(employee.getId(), dayStart, dayEnd).stream()
                .filter(other -> other.getStatus() != AppointmentStatus.CANCELLED)
                .anyMatch(other -> other.getInterval().overlaps(appointment.getInterval()));
    }
}
