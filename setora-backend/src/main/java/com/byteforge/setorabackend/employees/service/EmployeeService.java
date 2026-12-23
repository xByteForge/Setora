package com.byteforge.setorabackend.employees.service;

import com.byteforge.setorabackend.appointment.Appointment;
import com.byteforge.setorabackend.appointment.AppointmentRepository;
import com.byteforge.setorabackend.appointment.AppointmentStatus;
import com.byteforge.setorabackend.appointment.events.AppointmentSnapshot;
import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.business.repository.BusinessRepository;
import com.byteforge.setorabackend.common.PaginationParams;
import com.byteforge.setorabackend.common.TimeInterval;
import com.byteforge.setorabackend.common.event.ActionType;
import com.byteforge.setorabackend.common.event.DomainEvent;
import com.byteforge.setorabackend.employees.events.EmployeeSnapshot;
import com.byteforge.setorabackend.employees.model.*;
import com.byteforge.setorabackend.employees.model.AvailabilityDtos.*;
import com.byteforge.setorabackend.employees.repository.*;
import com.byteforge.setorabackend.error.exceptions.ConflictException;
import com.byteforge.setorabackend.error.exceptions.InvalidInputException;
import com.byteforge.setorabackend.error.exceptions.InvalidStateException;
import com.byteforge.setorabackend.serviceItem.dtos.ServiceResponseDto;
import com.byteforge.setorabackend.serviceItem.mapper.ServiceItemMapper;
import com.byteforge.setorabackend.serviceItem.model.ServiceItem;
import com.byteforge.setorabackend.serviceItem.repository.ServiceItemRepository;
import com.byteforge.setorabackend.user.User;
import com.byteforge.setorabackend.user.UserRepository;
import com.byteforge.setorabackend.user.UserService;
import jakarta.persistence.EntityNotFoundException;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmployeeService {
    private static final long MAX_RANGE_DAYS = 366;

    private final EmployeeRepository employeeRepository;
    private final WorkScheduleRepository workScheduleRepository;
    private final UnavailableSlotRepository unavailableSlotRepository;
    private final AppointmentRepository appointmentRepository;
    private final ServiceItemMapper serviceItemMapper;
    private final BusinessRepository businessRepository;
    private final UserService userService;
    private final UserRepository userRepository;
    private final ServiceItemRepository serviceItemRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public WorkingHours getWorkingHours(int employeeId) {
        if (employeeId <= 0) {
            throw new InvalidInputException("Employee id must be positive");
        }
        Employee employee = findEmployee(employeeId);
        List<WorkingDay> days = workScheduleRepository.findByEmployeeId(employeeId).stream()
                .sorted(Comparator.comparing(WorkSchedule::getDayOfWeek))
                .map(schedule -> new WorkingDay(
                        schedule.getDayOfWeek(),
                        schedule.getInterval().getStart(),
                        schedule.getInterval().getEnd()))
                .toList();
        return new WorkingHours(employeeId, zoneOf(employee), days);
    }

    @Transactional(readOnly = true)
    public UnavailableSlots getUnavailableSlots(int employeeId, LocalDate date, LocalDate from, LocalDate to) {
        if (employeeId <= 0) {
            throw new InvalidInputException("Employee id must be positive");
        }
        Employee employee = findEmployee(employeeId);

        if (date != null && (from != null || to != null)) {
            throw badRequest("Use either date or from/to, not both");
        }
        LocalDate start = date != null ? date : from;
        LocalDate end = date != null ? date : to;
        if (start == null || end == null) {
            throw badRequest("Provide date, or both from and to");
        }
        if (start.isAfter(end)) {
            throw badRequest("from must not be after to");
        }
        if (ChronoUnit.DAYS.between(start, end) > MAX_RANGE_DAYS) {
            throw badRequest("The range cannot be longer than " + MAX_RANGE_DAYS + " days");
        }

        List<UnavailableSlot> slots = unavailableSlotRepository.findForRange(employeeId, start, end);
        List<UnavailableOccurrence> occurrences = start.datesUntil(end.plusDays(1))
                .flatMap(
                        day -> slots.stream().filter(slot -> slot.occursOn(day)).map(slot -> toOccurrence(slot, day)))
                .sorted(Comparator.comparing(UnavailableOccurrence::date).thenComparing(UnavailableOccurrence::start))
                .toList();
        return new UnavailableSlots(employeeId, zoneOf(employee), start, end, occurrences);
    }

    @Transactional
    public CreateSlotResponse createUnavailableSlot(Integer employeeId, UnavailableSlotRequest request, int actorId) {
        if (employeeId == null || request == null || request.type() == null) {
            throw badRequest("employeeId and type are required");
        }
        if (employeeId <= 0) {
            throw new InvalidInputException("Employee id must be positive");
        }
        boolean oneOff = request.date() != null;
        boolean recurring = request.dayOfWeek() != null;
        if (oneOff == recurring) {
            throw badRequest("Provide either date (one-off) or dayOfWeek (recurring), not both");
        }
        TimeInterval interval = toInterval(request.start(), request.end());

        // same lock as appointment creation, so a booking cannot slip in while the slot is added
        Employee employee = findByIdForUpdate(employeeId);
        ZoneId zone = zoneOf(employee);
        LocalDate today = LocalDate.now(zone);
        if (oneOff && request.date().isBefore(today)) {
            throw badRequest("The date cannot be in the past");
        }

        UnavailableSlot slot = new UnavailableSlot();
        slot.setEmployee(employee);
        slot.setType(request.type());
        slot.setReason(blankToNull(request.reason()));
        slot.setSpecificDate(request.date());
        slot.setDayOfWeek(request.dayOfWeek());
        slot.setInterval(interval);

        for (UnavailableSlot existing : unavailableSlotRepository.findByEmployeeId(employeeId)) {
            if (conflicts(slot, existing, today)) {
                throw new InvalidStateException("The interval overlaps an existing unavailable interval");
            }
        }

        UnavailableSlot savedSlot = unavailableSlotRepository.save(slot);

        List<Appointment> activeAppointments =
                appointmentRepository.findByEmployeeIdAndStatusNot(employeeId, AppointmentStatus.CANCELLED);

        List<Appointment> affectedAppointments = activeAppointments.stream()
                .filter(app -> isAppointmentAffected(app, savedSlot, zone, today))
                .toList();

        List<Integer> cancelledIds = new ArrayList<>();
        for (Appointment app : affectedAppointments) {
            app.setStatus(AppointmentStatus.CANCELLED);
            cancelledIds.add(app.getId());
        }

        if (!affectedAppointments.isEmpty()) {
            appointmentRepository.saveAll(affectedAppointments);
        }

        // the clients of the cancelled appointments are notified like for any other cancellation
        for (Appointment app : affectedAppointments) {
            eventPublisher.publishEvent(
                    DomainEvent.of(ActionType.APPOINTMENT_CANCELLED, actorId, AppointmentSnapshot.from(app)));
        }

        return new CreateSlotResponse(toResponse(savedSlot), cancelledIds);
    }

    @Transactional
    public void deleteUnavailableSlot(int employeeId, int slotId) {
        if (employeeId <= 0) {
            throw new InvalidInputException("Employee id must be positive");
        }
        UnavailableSlot slot = unavailableSlotRepository
                .findById(slotId)
                .orElseThrow(() -> new EntityNotFoundException("Unavailable slot not found"));
        if (!(slot.getEmployee().getId() == employeeId)) {
            throw new EntityNotFoundException("Unavailable slot not found for this employee");
        }
        unavailableSlotRepository.delete(slot);
    }

    private boolean isAppointmentAffected(Appointment app, UnavailableSlot slot, ZoneId zone, LocalDate today) {
        ZonedDateTime appZonedStart = app.getInterval().getStart().atZone(zone);
        ZonedDateTime appZonedEnd = app.getInterval().getEnd().atZone(zone);

        LocalDate appDate = appZonedStart.toLocalDate();
        LocalTime appStartTime = appZonedStart.toLocalTime();
        LocalTime appEndTime = appZonedEnd.toLocalTime();

        if (appDate.isBefore(today)) {
            return false;
        }

        boolean isSameDay = slot.isRecurring()
                ? appDate.getDayOfWeek() == slot.getDayOfWeek()
                : appDate.equals(slot.getSpecificDate());

        if (!isSameDay) {
            return false;
        }

        return appStartTime.isBefore(slot.getInterval().getEnd())
                && slot.getInterval().getStart().isBefore(appEndTime);
    }

    private boolean conflicts(UnavailableSlot candidate, UnavailableSlot existing, LocalDate today) {
        if (!candidate.getInterval().overlaps(existing.getInterval())) {
            return false;
        }
        if (candidate.isRecurring() && existing.isRecurring()) {
            return candidate.getDayOfWeek() == existing.getDayOfWeek();
        }
        if (!candidate.isRecurring() && !existing.isRecurring()) {
            return candidate.getSpecificDate().equals(existing.getSpecificDate());
        }
        UnavailableSlot recurring = candidate.isRecurring() ? candidate : existing;
        UnavailableSlot oneOff = candidate.isRecurring() ? existing : candidate;
        return !oneOff.getSpecificDate().isBefore(today)
                && oneOff.getSpecificDate().getDayOfWeek() == recurring.getDayOfWeek();
    }

    private TimeInterval toInterval(LocalTime start, LocalTime end) {
        try {
            return new TimeInterval(start, end);
        } catch (IllegalArgumentException e) {
            throw badRequest("start and end are required and start must be before end");
        }
    }

    private Employee findEmployee(int employeeId) {
        return employeeRepository
                .findById(employeeId)
                .orElseThrow(() -> new EntityNotFoundException("Employee not found"));
    }

    private ZoneId zoneOf(Employee employee) {
        ZoneId zone = employee.getBusiness().getTimezone();
        return zone != null ? zone : ZoneOffset.UTC;
    }

    private UnavailableOccurrence toOccurrence(UnavailableSlot slot, LocalDate day) {
        return new UnavailableOccurrence(
                slot.getId(),
                slot.getType(),
                slot.getReason(),
                slot.isRecurring(),
                day,
                slot.getInterval().getStart(),
                slot.getInterval().getEnd());
    }

    private UnavailableSlotResponse toResponse(UnavailableSlot slot) {
        return new UnavailableSlotResponse(
                slot.getId(),
                slot.getEmployee().getId(),
                slot.getType(),
                slot.getReason(),
                slot.isRecurring(),
                slot.getSpecificDate(),
                slot.getDayOfWeek(),
                slot.getInterval().getStart(),
                slot.getInterval().getEnd());
    }

    private String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }

    private InvalidInputException badRequest(String message) {
        return new InvalidInputException(message);
    }

    public Employee findById(int id) {
        return employeeRepository.findById(id).orElseThrow(() -> new EntityNotFoundException("Employee not found"));
    }

    /**
     * Must be called inside a transaction; the row lock is held until it ends.
     */
    public Employee findByIdForUpdate(int id) {
        return employeeRepository
                .findByIdForUpdate(id)
                .orElseThrow(() -> new EntityNotFoundException("Employee not found"));
    }

    public List<Employee> findAllEmployeesByServiceId(int serviceId) {
        return employeeRepository.findAllByActiveTrueAndServiceItems_Id(serviceId);
    }

    public Optional<WorkSchedule> findWorkScheduleByEmployeeId(int employeeId, DayOfWeek dayOfWeek) {
        return workScheduleRepository.findByEmployee_IdAndDayOfWeek(employeeId, dayOfWeek);
    }

    public Optional<WorkSchedule> findWorkScheduleByEmployeeId(int employeeId) {
        return workScheduleRepository.findById(employeeId);
    }

    @Transactional(readOnly = true)
    public List<EmployeeResponseDto> getEmployeesByBusinessId(int businessId) {
        if (businessId <= 0) {
            throw new InvalidInputException("Business id must be positive");
        }
        return employeeRepository.findByBusinessId(businessId).stream()
                .map(EmployeeResponseDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ServiceResponseDto> getServicesByEmployeeId(int employeeId) {
        Employee employee = findEmployee(employeeId);
        return employee.getServiceItems().stream()
                .filter(ServiceItem::isActive)
                .sorted(Comparator.comparing(ServiceItem::getName))
                .map(serviceItemMapper::toResponseDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<EmployeeResponseDto> getEmployeesByBusinessIdPaginated(int businessId, PaginationParams pageParams) {
        if (!businessRepository.existsById(businessId)) throw new EntityNotFoundException("Business not found");

        PageRequest pageable = PageRequest.of(pageParams.page(), pageParams.size(), Sort.by(Sort.Direction.ASC, "id"));

        return employeeRepository.findByBusinessId(businessId, pageable).map(EmployeeResponseDto::from);
    }

    private Business findOwnedBusiness(int businessId, int currentUserId) {
        Business business = businessRepository
                .findById(businessId)
                .orElseThrow(() -> new EntityNotFoundException("Business not found"));

        if (business.getOwner().getId() != currentUserId)
            throw new AccessDeniedException("You cannot manage this business");

        return business;
    }

    private Employee findEmployeeForBusiness(int businessId, int employeeId) {
        return employeeRepository
                .findByIdAndBusinessId(employeeId, businessId)
                .orElseThrow(() -> new EntityNotFoundException("Employee not found"));
    }

    @Transactional(readOnly = true)
    public EmployeeResponseDto getEmployeeByBusinessId(int businessId, int employeeId) {
        return EmployeeResponseDto.from(findEmployeeForBusiness(businessId, employeeId));
    }

    @Transactional
    public EmployeeResponseDto createEmployee(int businessId, int currentUserId, CreateEmployeeRequestDto request) {
        Business business = findOwnedBusiness(businessId, currentUserId);

        if (request == null || request.userId() == null || request.userId() <= 0)
            throw badRequest("A valid userId is required");

        User user = userRepository
                .findById(request.userId())
                .orElseThrow(() -> new EntityNotFoundException("User not found"));

        if (user.isDeleted()) throw new EntityNotFoundException("User not found");

        if (employeeRepository.existsByUserIdAndBusinessId(user.getId(), businessId))
            throw new ConflictException("User is already registered as an employee");

        Employee employee = new Employee();
        employee.setBusiness(business);
        employee.setUser(user);
        employee.setEmploymentRole(
                request.employmentRole() == null
                        ? null
                        : request.employmentRole().trim());
        employee.setActive(true);

        Employee saved = employeeRepository.saveAndFlush(employee);
        eventPublisher.publishEvent(
                DomainEvent.of(ActionType.EMPLOYEE_ADDED, currentUserId, EmployeeSnapshot.from(saved)));

        log.info("Employee created: employeeId={}, businessId={}, userId={}", saved.getId(), businessId, user.getId());
        return EmployeeResponseDto.from(saved);
    }

    @Transactional
    public EmployeeResponseDto updateEmployee(
            int businessId, int employeeId, int currentUserId, UpdateEmployeeRequestDto request) {
        findOwnedBusiness(businessId, currentUserId);

        Employee employee = findEmployeeForBusiness(businessId, employeeId);

        if (request == null) throw new IllegalArgumentException("Employee update details are required");

        if (request.user() != null) throw badRequest("User account details cannot be modified here");

        if (request.employmentRole() == null && request.active() == null)
            throw badRequest("At least one employee field must be provided");

        if (request.employmentRole() != null)
            employee.setEmploymentRole(request.employmentRole().trim());

        if (request.active() != null) employee.setActive(request.active());

        Employee saved = employeeRepository.saveAndFlush(employee);

        log.info("Employee updated: employeeId={}, businessId={}", employeeId, businessId);
        return EmployeeResponseDto.from(saved);
    }

    @Transactional
    public void deleteEmployee(int businessId, int employeeId, int currentUserId) {
        findOwnedBusiness(businessId, currentUserId);

        Employee employee = findEmployeeForBusiness(businessId, employeeId);

        // snapshot taken before the delete, while the employee and its relations are still loaded
        EmployeeSnapshot snapshot = EmployeeSnapshot.from(employee);
        employeeRepository.delete(employee);
        eventPublisher.publishEvent(DomainEvent.of(ActionType.EMPLOYEE_REMOVED, currentUserId, snapshot));

        log.info("Employee deleted: employeeId={}, businessId={}", employeeId, businessId);
    }

    @Transactional
    public EmployeeResponseDto updateEmployeeServices(
            int businessId, int employeeId, int currentUserId, UpdateEmployeeServicesRequestDto request) {
        findOwnedBusiness(businessId, currentUserId);

        Employee employee = findEmployeeForBusiness(businessId, employeeId);

        if (request == null || request.serviceIds() == null)
            throw new IllegalArgumentException("Service IDs are required");

        if (request.serviceIds().contains(null)) throw new IllegalArgumentException("Service IDs cannot contain null");

        Set<Integer> ids = new HashSet<>(request.serviceIds());
        List<ServiceItem> services = serviceItemRepository.findAllById(ids);

        if (services.size() != ids.size()) throw new EntityNotFoundException("One or more services were not found");

        for (ServiceItem service : services)
            if (service.getBusiness().getId() != businessId)
                throw new IllegalArgumentException("All services must belong to the employee's business");

        employee.getServiceItems().clear();
        employee.getServiceItems().addAll(services);

        Employee saved = employeeRepository.saveAndFlush(employee);

        log.info("Employee services updated: employeeId={}, businessId={}", employeeId, businessId);
        return EmployeeResponseDto.from(saved);
    }

    @Transactional(readOnly = true)
    public List<EmployeeCandidateResponseDto> searchEmployeeCandidates(
            int businessId, int currentUserId, String query) {
        findOwnedBusiness(businessId, currentUserId);

        if (query == null || query.trim().length() < 2) return List.of();

        String normalizedQuery = query.trim().toLowerCase();

        if (normalizedQuery.matches("[+0-9\\s().-]+")
                && normalizedQuery.replaceAll("\\D", "").length() < 7) // so we don't get very broad number searches
        return List.of();

        if (normalizedQuery.length() > 80) throw badRequest("Search query is too long");

        List<User> users = userRepository.searchEmployeeCandidates(businessId, normalizedQuery, PageRequest.of(0, 10));

        return users.stream()
                .map(user -> new EmployeeCandidateResponseDto(user.getId(), user.getName()))
                .toList();
    }
}
