package com.byteforge.setorabackend.unit.employees;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.byteforge.setorabackend.appointment.Appointment;
import com.byteforge.setorabackend.appointment.AppointmentRepository;
import com.byteforge.setorabackend.appointment.AppointmentStatus;
import com.byteforge.setorabackend.appointment.PaymentMethod;
import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.business.model.Category;
import com.byteforge.setorabackend.business.repository.BusinessRepository;
import com.byteforge.setorabackend.common.DateTimeInterval;
import com.byteforge.setorabackend.common.TimeInterval;
import com.byteforge.setorabackend.common.event.ActionType;
import com.byteforge.setorabackend.common.event.DomainEvent;
import com.byteforge.setorabackend.employees.model.AvailabilityDtos.*;
import com.byteforge.setorabackend.employees.model.CreateEmployeeRequestDto;
import com.byteforge.setorabackend.employees.model.Employee;
import com.byteforge.setorabackend.employees.model.EmployeeResponseDto;
import com.byteforge.setorabackend.employees.model.UnavailableSlot;
import com.byteforge.setorabackend.employees.model.UnavailableType;
import com.byteforge.setorabackend.employees.model.WorkSchedule;
import com.byteforge.setorabackend.employees.repository.EmployeeRepository;
import com.byteforge.setorabackend.employees.repository.UnavailableSlotRepository;
import com.byteforge.setorabackend.employees.repository.WorkScheduleRepository;
import com.byteforge.setorabackend.employees.service.EmployeeService;
import com.byteforge.setorabackend.error.exceptions.InvalidInputException;
import com.byteforge.setorabackend.error.exceptions.InvalidStateException;
import com.byteforge.setorabackend.serviceItem.dtos.ServiceResponseDto;
import com.byteforge.setorabackend.serviceItem.mapper.ServiceItemMapper;
import com.byteforge.setorabackend.serviceItem.model.ServiceItem;
import com.byteforge.setorabackend.serviceItem.model.ServiceType;
import com.byteforge.setorabackend.user.User;
import com.byteforge.setorabackend.user.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class EmployeeServiceTest {
    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private WorkScheduleRepository workScheduleRepository;

    @Mock
    private UnavailableSlotRepository unavailableSlotRepository;

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private BusinessRepository businessRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Spy
    private ServiceItemMapper serviceItemMapper =
            new ServiceItemMapper(); // passed automatically in the EmployeeService constructor

    @InjectMocks
    private EmployeeService service;

    private static final int ACTOR_ID = 30;

    private final int employeeId = new Random().nextInt(1000);
    // business timezone is not set in these tests, so the service uses UTC
    private final LocalDate nextWeek = LocalDate.now(ZoneOffset.UTC).plusDays(7);

    @Test
    void createsOneOffSlot() {
        stubLockedEmployee();
        when(unavailableSlotRepository.findByEmployeeId(employeeId)).thenReturn(List.of());
        when(unavailableSlotRepository.save(any(UnavailableSlot.class))).thenAnswer(call -> call.getArgument(0));

        // Când se caută programări, returnăm o listă goală (nu există suprapuneri)
        when(appointmentRepository.findByEmployeeIdAndStatusNot(eq(employeeId), eq(AppointmentStatus.CANCELLED)))
                .thenReturn(List.of());

        // Actualizat pentru a folosi noul DTO (CreateSlotResponse)
        CreateSlotResponse response =
                service.createUnavailableSlot(employeeId, oneOffRequest(nextWeek, 12, 13), ACTOR_ID);

        // Actualizat pentru a verifica valorile din interiorul .slot()
        assertEquals(employeeId, response.slot().employeeId());
        assertEquals(nextWeek, response.slot().date());
        assertEquals(LocalTime.of(12, 0), response.slot().start());
        assertEquals(LocalTime.of(13, 0), response.slot().end());
        assertFalse(response.slot().recurring());
        assertTrue(response.cancelledAppointmentIds().isEmpty()); // Lista de anulări e goală
    }

    @Test
    void cancelsOverlappingAppointments() {
        stubLockedEmployee();
        when(unavailableSlotRepository.findByEmployeeId(employeeId)).thenReturn(List.of());
        when(unavailableSlotRepository.save(any(UnavailableSlot.class))).thenAnswer(call -> call.getArgument(0));

        // Creăm un mock pentru o programare care se va suprapune cu slotul (12:00 - 13:00)
        int appId = new Random().nextInt(1000);
        // Simulăm un interval orar de la 12:30 la 13:30 (suprapunere de 30 de minute)
        Appointment overlappingApp = spy(appointmentAt(appId, LocalTime.of(12, 30), LocalTime.of(13, 30)));

        when(appointmentRepository.findByEmployeeIdAndStatusNot(eq(employeeId), eq(AppointmentStatus.CANCELLED)))
                .thenReturn(List.of(overlappingApp));

        CreateSlotResponse response =
                service.createUnavailableSlot(employeeId, oneOffRequest(nextWeek, 12, 13), ACTOR_ID);

        // Verificăm dacă programarea a fost mutată pe statusul CANCELLED
        verify(overlappingApp).setStatus(AppointmentStatus.CANCELLED);
        // Verificăm dacă s-a dat saveAll pentru ea
        verify(appointmentRepository).saveAll(List.of(overlappingApp));
        // Ne asigurăm că frontend-ul primește ID-ul anulat
        assertEquals(1, response.cancelledAppointmentIds().size());
        assertTrue(response.cancelledAppointmentIds().contains(appId));
    }

    @Test
    void rejectsEndBeforeStart() {
        InvalidInputException e = assertThrows(
                InvalidInputException.class,
                () -> service.createUnavailableSlot(employeeId, oneOffRequest(nextWeek, 13, 12), ACTOR_ID));
    }

    @Test
    void rejectsDateAndDayOfWeekTogether() {
        UnavailableSlotRequest request = new UnavailableSlotRequest(
                UnavailableType.BREAK, null, nextWeek, DayOfWeek.MONDAY, LocalTime.of(12, 0), LocalTime.of(13, 0));
        assertThrows(InvalidInputException.class, () -> service.createUnavailableSlot(employeeId, request, ACTOR_ID));
    }

    @Test
    void rejectsPastDate() {
        stubLockedEmployee();
        assertThrows(
                InvalidInputException.class,
                () -> service.createUnavailableSlot(
                        employeeId, oneOffRequest(LocalDate.now(ZoneOffset.UTC).minusDays(1), 12, 13), ACTOR_ID));
    }

    @Test
    void rejectsOverlappingOneOffSlot() {
        stubLockedEmployee();
        when(unavailableSlotRepository.findByEmployeeId(employeeId)).thenReturn(List.of(oneOffSlot(nextWeek, 12, 13)));

        UnavailableSlotRequest overlapping = new UnavailableSlotRequest(
                UnavailableType.BLOCKED, null, nextWeek, null, LocalTime.of(12, 30), LocalTime.of(13, 30));
        assertThrows(
                InvalidStateException.class, () -> service.createUnavailableSlot(employeeId, overlapping, ACTOR_ID));
    }

    @Test
    void allowsTouchingIntervals() {
        stubLockedEmployee();
        when(unavailableSlotRepository.findByEmployeeId(employeeId)).thenReturn(List.of(oneOffSlot(nextWeek, 12, 13)));
        when(unavailableSlotRepository.save(any(UnavailableSlot.class))).thenAnswer(call -> call.getArgument(0));

        when(appointmentRepository.findByEmployeeIdAndStatusNot(eq(employeeId), eq(AppointmentStatus.CANCELLED)))
                .thenReturn(List.of());

        CreateSlotResponse response =
                service.createUnavailableSlot(employeeId, oneOffRequest(nextWeek, 13, 14), ACTOR_ID);

        assertEquals(LocalTime.of(13, 0), response.slot().start());
    }

    @Test
    void rejectsRecurringSlotOverlappingFutureOneOffSlot() {
        stubLockedEmployee();
        when(unavailableSlotRepository.findByEmployeeId(employeeId)).thenReturn(List.of(oneOffSlot(nextWeek, 12, 13)));

        UnavailableSlotRequest recurring = new UnavailableSlotRequest(
                UnavailableType.BREAK,
                "Lunch",
                null,
                nextWeek.getDayOfWeek(),
                LocalTime.of(12, 30),
                LocalTime.of(13, 30));
        assertThrows(InvalidStateException.class, () -> service.createUnavailableSlot(employeeId, recurring, ACTOR_ID));
    }

    @Test
    void expandsRecurringSlotsForEveryDateInRange() {
        stubEmployee();
        UnavailableSlot lunch = new UnavailableSlot();
        lunch.setType(UnavailableType.BREAK);
        lunch.setDayOfWeek(nextWeek.getDayOfWeek());
        lunch.setInterval(new TimeInterval(LocalTime.of(12, 0), LocalTime.of(13, 0)));
        UnavailableSlot blocked = oneOffSlot(nextWeek.plusDays(1), 9, 10);
        LocalDate to = nextWeek.plusDays(7);
        when(unavailableSlotRepository.findForRange(eq(employeeId), eq(nextWeek), eq(to)))
                .thenReturn(List.of(lunch, blocked));

        UnavailableSlots result = service.getUnavailableSlots(employeeId, null, nextWeek, to);

        assertEquals(3, result.slots().size());
        assertEquals(nextWeek, result.slots().get(0).date());
        assertTrue(result.slots().get(0).recurring());
        assertFalse(result.slots().get(1).recurring());
    }

    @Test
    void rejectsRangeWhereFromIsAfterTo() {
        stubEmployee();
        assertThrows(
                InvalidInputException.class,
                () -> service.getUnavailableSlots(employeeId, null, nextWeek.plusDays(1), nextWeek));
    }

    @Test
    void returnsWorkingHoursOrderedByDay() {
        stubEmployee();
        when(workScheduleRepository.findByEmployeeId(employeeId))
                .thenReturn(List.of(workDay(DayOfWeek.WEDNESDAY), workDay(DayOfWeek.MONDAY)));

        WorkingHours result = service.getWorkingHours(employeeId);

        assertEquals(DayOfWeek.MONDAY, result.days().get(0).dayOfWeek());
        assertEquals(DayOfWeek.WEDNESDAY, result.days().get(1).dayOfWeek());
    }

    @Test
    void returnsEmployeesForBusiness() {
        int bId = 5;
        Employee employee = createEmployee(10, bId, "John", "Doe", "Barber");

        when(employeeRepository.findByBusinessId(bId)).thenReturn(List.of(employee));

        List<EmployeeResponseDto> result = service.getEmployeesByBusinessId(bId);

        assertEquals(1, result.size());
        EmployeeResponseDto dto = result.get(0);
        assertEquals(10, dto.id());
        assertEquals(bId, dto.businessId());
        assertEquals("John Doe", dto.name());
        assertEquals("john.doe@example.com", dto.email());
        assertEquals("+40712345678", dto.phoneNumber());
        assertEquals("Barber", dto.employmentRole());
        assertTrue(dto.active());
        verify(employeeRepository).findByBusinessId(bId);
    }

    @Test
    void returnsEmptyListWhenNoEmployeesForBusiness() {
        int bId = 99;
        when(employeeRepository.findByBusinessId(bId)).thenReturn(List.of());

        List<EmployeeResponseDto> result = service.getEmployeesByBusinessId(bId);

        assertTrue(result.isEmpty());
        verify(employeeRepository).findByBusinessId(bId);
    }

    @Test
    void returnsEmployeeWhenExists() {
        stubEmployee();

        Employee found = service.findById(employeeId);

        assertEquals(employeeId, found.getId());
        verify(employeeRepository).findById(employeeId);
    }

    @Test
    void rejectsMissingEmployee() {
        when(employeeRepository.findById(999)).thenReturn(Optional.empty());

        EntityNotFoundException ex = assertThrows(EntityNotFoundException.class, () -> service.findById(999));

        assertEquals("Employee not found", ex.getMessage());
        verify(employeeRepository).findById(999);
    }

    // region getServicesByEmployeeId
    @Test
    void getServicesByEmployeeId_employeeHasServices_returnsServicesWithDetailsSortedByName() {
        Business business = new Business();
        business.setId(5);

        Category category = new Category();
        category.setId(3);
        ServiceType type = new ServiceType();
        type.setId(7);
        type.setName("Haircut");
        type.setCategory(category);

        ServiceItem trim = serviceItem(2, business, "Trim", true);
        ServiceItem beard = serviceItem(1, business, "Beard", true);
        beard.setServiceType(type);

        stubEmployeeWithServices(Set.of(trim, beard));

        List<ServiceResponseDto> result = service.getServicesByEmployeeId(employeeId);

        assertEquals(2, result.size());
        assertEquals("Beard", result.get(0).name());
        assertEquals("Trim", result.get(1).name());

        ServiceResponseDto dto = result.get(0);
        assertEquals(1, dto.id());
        assertEquals(5, dto.businessId());
        assertEquals("Beard description", dto.description());
        assertEquals(new BigDecimal("50.00"), dto.price());
        assertEquals(30, dto.durationMinutes());
        assertTrue(dto.active());
        assertEquals(PaymentMethod.ONLINE, dto.paymentMethod());
        assertEquals(7, dto.type().id());
        assertEquals("Haircut", dto.type().name());
        assertEquals(3, dto.type().categoryId());
        assertNull(result.get(1).type());
    }

    @Test
    void getServicesByEmployeeId_employeeHasInactiveServices_returnsOnlyActiveServices() {
        Business business = new Business();
        business.setId(5);
        ServiceItem active = serviceItem(1, business, "Active", true);
        ServiceItem inactive = serviceItem(2, business, "Inactive", false);

        stubEmployeeWithServices(Set.of(active, inactive));

        List<ServiceResponseDto> result = service.getServicesByEmployeeId(employeeId);

        assertEquals(1, result.size());
        assertEquals(1, result.getFirst().id());
        assertEquals("Active", result.getFirst().name());
    }

    @Test
    void getServicesByEmployeeId_employeeHasNoServices_returnsEmptyList() {
        stubEmployee();

        List<ServiceResponseDto> result = service.getServicesByEmployeeId(employeeId);

        assertTrue(result.isEmpty());
        verify(employeeRepository).findById(employeeId);
    }

    @Test
    void getServicesByEmployeeId_employeeNotFound_throwsEntityNotFoundException() {
        when(employeeRepository.findById(999)).thenReturn(Optional.empty());

        EntityNotFoundException ex =
                assertThrows(EntityNotFoundException.class, () -> service.getServicesByEmployeeId(999));

        assertEquals("Employee not found", ex.getMessage());
    }

    // endregion

    @Test
    void deletesUnavailableSlotWhenOwnedByEmployee() {
        int slotId = 55;
        Employee owner = new Employee();
        owner.setId(employeeId);

        UnavailableSlot slot = new UnavailableSlot();
        slot.setId(slotId);
        slot.setEmployee(owner);

        when(unavailableSlotRepository.findById(slotId)).thenReturn(Optional.of(slot));

        service.deleteUnavailableSlot(employeeId, slotId);

        verify(unavailableSlotRepository).delete(slot);
    }

    @Test
    void throwsNotFoundWhenDeletingMissingSlot() {
        when(unavailableSlotRepository.findById(55)).thenReturn(Optional.empty());

        EntityNotFoundException ex =
                assertThrows(EntityNotFoundException.class, () -> service.deleteUnavailableSlot(employeeId, 55));

        assertEquals("Unavailable slot not found", ex.getMessage());
    }

    @Test
    void throwsNotFoundWhenDeletingSlotOfDifferentEmployee() {
        int slotId = 55;
        Employee otherEmployee = new Employee();
        otherEmployee.setId(employeeId + 1);

        UnavailableSlot slot = new UnavailableSlot();
        slot.setId(slotId);
        slot.setEmployee(otherEmployee);

        when(unavailableSlotRepository.findById(slotId)).thenReturn(Optional.of(slot));

        EntityNotFoundException ex =
                assertThrows(EntityNotFoundException.class, () -> service.deleteUnavailableSlot(employeeId, slotId));

        assertEquals("Unavailable slot not found for this employee", ex.getMessage());
    }

    @Test
    void returnsAllActiveEmployeesByServiceId() {
        Employee emp = createEmployee(10, 5, "Ana", "Pop", "Stylist");
        when(employeeRepository.findAllByActiveTrueAndServiceItems_Id(100)).thenReturn(List.of(emp));

        List<Employee> result = service.findAllEmployeesByServiceId(100);

        assertEquals(1, result.size());
        assertEquals(10, result.getFirst().getId());
        verify(employeeRepository).findAllByActiveTrueAndServiceItems_Id(100);
    }

    // region notification events

    @Test
    void createEmployee_validRequest_publishesEmployeeAddedEvent() {
        int businessId = 5;
        stubOwnedBusiness(businessId, ACTOR_ID);
        User user = createEmployee(10, businessId, "Ana", "Pop", "Stylist").getUser();
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(employeeRepository.saveAndFlush(any(Employee.class))).thenAnswer(call -> call.getArgument(0));

        service.createEmployee(businessId, ACTOR_ID, new CreateEmployeeRequestDto(user.getId(), "Stylist"));

        verifyPublished(ActionType.EMPLOYEE_ADDED, ACTOR_ID);
    }

    @Test
    void deleteEmployee_ownedEmployee_publishesEmployeeRemovedEvent() {
        int businessId = 5;
        stubOwnedBusiness(businessId, ACTOR_ID);
        Employee employee = createEmployee(10, businessId, "Ana", "Pop", "Stylist");
        when(employeeRepository.findByIdAndBusinessId(10, businessId)).thenReturn(Optional.of(employee));

        service.deleteEmployee(businessId, 10, ACTOR_ID);

        verifyPublished(ActionType.EMPLOYEE_REMOVED, ACTOR_ID);
    }

    @Test
    void createUnavailableSlot_affectsAppointments_publishesAppointmentCancelledEvents() {
        stubLockedEmployee();
        when(unavailableSlotRepository.findByEmployeeId(employeeId)).thenReturn(List.of());
        when(unavailableSlotRepository.save(any(UnavailableSlot.class))).thenAnswer(call -> call.getArgument(0));
        when(appointmentRepository.findByEmployeeIdAndStatusNot(eq(employeeId), eq(AppointmentStatus.CANCELLED)))
                .thenReturn(List.of(
                        appointmentAt(1, LocalTime.of(12, 0), LocalTime.of(12, 30)),
                        appointmentAt(2, LocalTime.of(12, 30), LocalTime.of(13, 0))));

        service.createUnavailableSlot(employeeId, oneOffRequest(nextWeek, 12, 13), ACTOR_ID);

        verify(eventPublisher, times(2))
                .publishEvent(argThat(
                        (DomainEvent e) -> e.type() == ActionType.APPOINTMENT_CANCELLED && e.actorId() == ACTOR_ID));
    }

    @Test
    void createUnavailableSlot_noAffectedAppointments_publishesNoEvent() {
        stubLockedEmployee();
        when(unavailableSlotRepository.findByEmployeeId(employeeId)).thenReturn(List.of());
        when(unavailableSlotRepository.save(any(UnavailableSlot.class))).thenAnswer(call -> call.getArgument(0));
        when(appointmentRepository.findByEmployeeIdAndStatusNot(eq(employeeId), eq(AppointmentStatus.CANCELLED)))
                .thenReturn(List.of(appointmentAt(1, LocalTime.of(15, 0), LocalTime.of(16, 0))));

        service.createUnavailableSlot(employeeId, oneOffRequest(nextWeek, 12, 13), ACTOR_ID);

        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    // endregion

    private ServiceItem serviceItem(int id, Business business, String name, boolean active) {
        ServiceItem item = new ServiceItem();
        item.setId(id);
        item.setBusiness(business);
        item.setName(name);
        item.setDescription(name + " description");
        item.setPrice(new BigDecimal("50.00"));
        item.setDurationMinutes(30);
        item.setActive(active);
        item.setPaymentMethod(PaymentMethod.ONLINE);
        return item;
    }

    private void stubEmployeeWithServices(Set<ServiceItem> services) {
        Employee employee = new Employee();
        employee.setId(employeeId);
        employee.setBusiness(new Business());
        employee.setServiceItems(services);
        when(employeeRepository.findById(employeeId)).thenReturn(Optional.of(employee));
    }

    private Employee createEmployee(int id, int businessId, String firstName, String lastName, String role) {
        Business business = new Business();
        business.setId(businessId);

        User user = new User();
        user.setId(id * 10);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setEmail(firstName.toLowerCase() + "." + lastName.toLowerCase() + "@example.com");
        user.setPhoneNumber("+40712345678");

        Employee emp = new Employee();
        emp.setId(id);
        emp.setBusiness(business);
        emp.setUser(user);
        emp.setEmploymentRole(role);
        emp.setActive(true);
        return emp;
    }

    private void stubEmployee() {
        Employee employee = new Employee();
        employee.setId(employeeId);
        employee.setBusiness(new Business());
        when(employeeRepository.findById(employeeId)).thenReturn(Optional.of(employee));
    }

    private void stubLockedEmployee() {
        Employee employee = new Employee();
        employee.setId(employeeId);
        employee.setBusiness(new Business());
        when(employeeRepository.findByIdForUpdate(employeeId)).thenReturn(Optional.of(employee));
    }

    private UnavailableSlotRequest oneOffRequest(LocalDate date, int fromHour, int toHour) {
        return new UnavailableSlotRequest(
                UnavailableType.BREAK, "Lunch", date, null, LocalTime.of(fromHour, 0), LocalTime.of(toHour, 0));
    }

    private UnavailableSlot oneOffSlot(LocalDate date, int fromHour, int toHour) {
        UnavailableSlot slot = new UnavailableSlot();
        slot.setType(UnavailableType.BREAK);
        slot.setSpecificDate(date);
        slot.setInterval(new TimeInterval(LocalTime.of(fromHour, 0), LocalTime.of(toHour, 0)));
        return slot;
    }

    private void stubOwnedBusiness(int businessId, int ownerId) {
        User owner = new User();
        owner.setId(ownerId);
        Business business = new Business();
        business.setId(businessId);
        business.setOwner(owner);
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
    }

    // a real appointment next week (UTC) with the relations the event snapshot reads
    private Appointment appointmentAt(int id, LocalTime start, LocalTime end) {
        Business business = new Business();
        business.setName("Studio Test");
        business.setTimezone(ZoneOffset.UTC);

        Employee employee = createEmployee(employeeId, 5, "Ana", "Pop", "Stylist");
        employee.setBusiness(business);

        Appointment appointment = new Appointment();
        appointment.setId(id);
        appointment.setEmployee(employee);
        appointment.setServiceItem(serviceItem(1, business, "Haircut", true));
        appointment.setClientName("Maria Popescu");
        appointment.setStatus(AppointmentStatus.CONFIRMED);
        appointment.setInterval(new DateTimeInterval(
                nextWeek.atTime(start).toInstant(ZoneOffset.UTC),
                nextWeek.atTime(end).toInstant(ZoneOffset.UTC)));
        return appointment;
    }

    private void verifyPublished(ActionType type, int actorId) {
        verify(eventPublisher).publishEvent(argThat((DomainEvent e) -> e.type() == type && e.actorId() == actorId));
    }

    private WorkSchedule workDay(DayOfWeek day) {
        WorkSchedule schedule = new WorkSchedule();
        schedule.setDayOfWeek(day);
        schedule.setInterval(new TimeInterval(LocalTime.of(9, 0), LocalTime.of(17, 0)));
        return schedule;
    }
}
