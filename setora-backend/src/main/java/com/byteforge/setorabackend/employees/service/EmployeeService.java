package com.byteforge.setorabackend.employees.service;

import com.byteforge.setorabackend.appointment.Appointment;
import com.byteforge.setorabackend.appointment.AppointmentRepository;
import com.byteforge.setorabackend.appointment.AppointmentStatus;
import com.byteforge.setorabackend.common.TimeInterval;
import com.byteforge.setorabackend.employees.model.*;
import com.byteforge.setorabackend.employees.model.AvailabilityDtos.*;
import com.byteforge.setorabackend.employees.repository.*;
import com.byteforge.setorabackend.error.exceptions.InvalidInputException;
import com.byteforge.setorabackend.error.exceptions.InvalidStateException;
import com.byteforge.setorabackend.serviceItem.ServiceItem;
import com.byteforge.setorabackend.serviceItem.dtos.ServiceResponseDto;
import com.byteforge.setorabackend.serviceItem.mapper.ServiceItemMapper;
import jakarta.persistence.EntityNotFoundException;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EmployeeService {
    private static final long MAX_RANGE_DAYS = 366;

    private final EmployeeRepository employeeRepository;
    private final WorkScheduleRepository workScheduleRepository;
    private final UnavailableSlotRepository unavailableSlotRepository;
    private final AppointmentRepository appointmentRepository;
    private final ServiceItemMapper serviceItemMapper;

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
    public CreateSlotResponse createUnavailableSlot(Integer employeeId, UnavailableSlotRequest request) {
        if (employeeId == null || request == null || request.type() == null) {
            throw badRequest("employeeId and type are required");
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

    /** Must be called inside a transaction; the row lock is held until it ends. */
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
}
