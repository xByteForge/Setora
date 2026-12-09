package com.byteforge.setorabackend.appointment;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.byteforge.setorabackend.appointment.dtos.AppointmentResponseDto;
import com.byteforge.setorabackend.appointment.dtos.AppointmentsTodaySummaryDto;
import com.byteforge.setorabackend.appointment.dtos.AppointmentsTodaySummaryProjection;
import com.byteforge.setorabackend.appointment.dtos.CreateAppointmentGhostClientRequestDto;
import com.byteforge.setorabackend.appointment.dtos.CreateAppointmentRequestDto;
import com.byteforge.setorabackend.appointment.dtos.UpdateAppointmentRequestDto;
import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.business.service.BusinessService;
import com.byteforge.setorabackend.common.DateTimeInterval;
import com.byteforge.setorabackend.common.TimeInterval;
import com.byteforge.setorabackend.common.event.ActionType;
import com.byteforge.setorabackend.common.event.DomainEvent;
import com.byteforge.setorabackend.employees.model.AvailabilityDtos.UnavailableOccurrence;
import com.byteforge.setorabackend.employees.model.AvailabilityDtos.UnavailableSlots;
import com.byteforge.setorabackend.employees.model.Employee;
import com.byteforge.setorabackend.employees.model.UnavailableType;
import com.byteforge.setorabackend.employees.model.WorkSchedule;
import com.byteforge.setorabackend.employees.service.EmployeeService;
import com.byteforge.setorabackend.error.exceptions.DataConflictException;
import com.byteforge.setorabackend.error.exceptions.InvalidInputException;
import com.byteforge.setorabackend.error.exceptions.InvalidStateException;
import com.byteforge.setorabackend.serviceItem.ServiceItem;
import com.byteforge.setorabackend.serviceItem.ServiceItemService;
import com.byteforge.setorabackend.user.User;
import com.byteforge.setorabackend.user.UserService;
import jakarta.persistence.EntityNotFoundException;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class AppointmentServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Bucharest");
    private static final LocalDate GUEST_DATE = LocalDate.of(2026, 12, 1);
    private static final LocalTime WORK_START = LocalTime.of(9, 0);
    private static final LocalTime WORK_END = LocalTime.of(18, 0);
    private static final Integer ACTOR_ID = 100;

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private BusinessService businessService;

    @Mock
    private ServiceItemService serviceItemService;

    @Mock
    private EmployeeService employeeService;

    @Mock
    private UserService userService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private AppointmentService appointmentService;

    private Business business;
    private ServiceItem service;
    private Employee employee;
    private User employeeUser;
    private User registeredClient;

    @BeforeEach
    void setUp() {
        business = createBusiness(1, "Studio Test", ZONE);
        service = createService(10, business, "Haircut", 45, BigDecimal.valueOf(60.00));
        employeeUser = createUser(50, "George", "Ionescu", "george@example.com", "+40733445566");
        employee = createEmployee(20, business, employeeUser);
        employee.getServiceItems().add(service);
        registeredClient = createUser(100, "Maria", "Popescu", "maria@example.com", "+40722334455");
    }

    // region createAppointment

    @Test
    void createAppointment_registeredClientAndFreeSlot_returnsSavedAppointment() {
        CreateAppointmentRequestDto request = validRequest(100, null, null, null);

        when(serviceItemService.findById(10)).thenReturn(service);
        when(employeeService.findByIdForUpdate(20)).thenReturn(employee);
        when(userService.findActiveUserById(100)).thenReturn(registeredClient);
        stubFreeSlot(LocalDate.of(2026, 12, 1));
        stubSaveWithId(999);

        AppointmentResponseDto response = appointmentService.createAppointment(request, ACTOR_ID);

        assertNotNull(response);
        assertEquals(999, response.id());
        assertEquals(1, response.businessId());
        assertEquals(10, response.serviceId());
        assertEquals("Haircut", response.serviceName());
        assertEquals(100, response.clientId());
        assertEquals("Maria Popescu", response.clientName());
        assertEquals("maria@example.com", response.clientEmail());
        assertEquals("+40722334455", response.clientPhone());
        assertEquals(20, response.employeeId());
        assertEquals("George Ionescu", response.employeeName());
        assertEquals(LocalDate.of(2026, 12, 1), response.date());
        assertEquals(LocalTime.of(14, 0), response.startTime());
        assertEquals(LocalTime.of(14, 45), response.endTime());
        assertEquals(AppointmentStatus.CONFIRMED, response.status());
        assertEquals(BigDecimal.valueOf(60.00), response.price());
        assertEquals(PaymentMethod.PHYSICAL, response.paymentMethod());
        assertEquals("Please be on time", response.clientNote());

        verify(appointmentRepository).save(any(Appointment.class));
    }

    @Test
    void createAppointment_validRequest_publishesAppointmentCreatedEvent() {
        when(serviceItemService.findById(10)).thenReturn(service);
        when(employeeService.findByIdForUpdate(20)).thenReturn(employee);
        when(userService.findActiveUserById(100)).thenReturn(registeredClient);
        stubFreeSlot(LocalDate.of(2026, 12, 1));
        stubSaveWithId(999);

        appointmentService.createAppointment(validRequest(100, null, null, null), ACTOR_ID);

        verifyPublished(ActionType.APPOINTMENT_CREATED);
    }

    @Test
    void createAppointment_guestClientAndFreeSlot_returnsSavedAppointmentWithoutUser() {
        CreateAppointmentRequestDto request = new CreateAppointmentRequestDto(
                1,
                10,
                20,
                null,
                "Ana Guest",
                "ana.guest@example.com",
                "+40799887766",
                LocalDate.of(2026, 12, 2),
                LocalTime.of(10, 30),
                null,
                null,
                "First time visit");

        when(serviceItemService.findById(10)).thenReturn(service);
        when(employeeService.findByIdForUpdate(20)).thenReturn(employee);
        stubFreeSlot(LocalDate.of(2026, 12, 2));
        stubSaveWithId(1000);

        AppointmentResponseDto response = appointmentService.createAppointment(request, ACTOR_ID);

        assertNotNull(response);
        assertEquals(1000, response.id());
        assertNull(response.clientId());
        assertEquals("Ana Guest", response.clientName());
        assertEquals("ana.guest@example.com", response.clientEmail());
        assertEquals("+40799887766", response.clientPhone());
        assertEquals(AppointmentStatus.CONFIRMED, response.status());
        assertEquals(PaymentMethod.PHYSICAL, response.paymentMethod());

        verify(appointmentRepository).save(any(Appointment.class));
        verifyNoInteractions(userService);
    }

    @Test
    void createAppointment_nullRequest_throwsInvalidInputException() {
        InvalidInputException ex =
                assertThrows(InvalidInputException.class, () -> appointmentService.createAppointment(null, ACTOR_ID));
        assertTrue(ex.getMessage().contains("Request body is required"));
    }

    @Test
    void createAppointment_missingServiceId_throwsInvalidInputException() {
        CreateAppointmentRequestDto request = new CreateAppointmentRequestDto(
                1, null, 20, 100, null, null, null, LocalDate.of(2026, 12, 1), LocalTime.of(10, 0), null, null, null);

        InvalidInputException ex = assertThrows(
                InvalidInputException.class, () -> appointmentService.createAppointment(request, ACTOR_ID));
        assertTrue(ex.getMessage().contains("serviceId is required"));
    }

    @Test
    void createAppointment_missingEmployeeId_throwsInvalidInputException() {
        CreateAppointmentRequestDto request = new CreateAppointmentRequestDto(
                1, 10, null, 100, null, null, null, LocalDate.of(2026, 12, 1), LocalTime.of(10, 0), null, null, null);

        InvalidInputException ex = assertThrows(
                InvalidInputException.class, () -> appointmentService.createAppointment(request, ACTOR_ID));
        assertTrue(ex.getMessage().contains("employeeId is required"));
    }

    @Test
    void createAppointment_missingDate_throwsInvalidInputException() {
        CreateAppointmentRequestDto request = new CreateAppointmentRequestDto(
                1, 10, 20, 100, null, null, null, null, LocalTime.of(10, 0), null, null, null);

        InvalidInputException ex = assertThrows(
                InvalidInputException.class, () -> appointmentService.createAppointment(request, ACTOR_ID));
        assertTrue(ex.getMessage().contains("date is required"));
    }

    @Test
    void createAppointment_missingStartTime_throwsInvalidInputException() {
        CreateAppointmentRequestDto request = new CreateAppointmentRequestDto(
                1, 10, 20, 100, null, null, null, LocalDate.of(2026, 12, 1), null, null, null, null);

        InvalidInputException ex = assertThrows(
                InvalidInputException.class, () -> appointmentService.createAppointment(request, ACTOR_ID));
        assertTrue(ex.getMessage().contains("startTime is required"));
    }

    @Test
    void createAppointment_employeeFromOtherBusiness_throwsInvalidInputException() {
        Business otherBusiness = createBusiness(2, "Other Studio", ZONE);
        employee.setBusiness(otherBusiness);

        CreateAppointmentRequestDto request = validRequest(100, null, null, null);

        when(serviceItemService.findById(10)).thenReturn(service);
        when(employeeService.findByIdForUpdate(20)).thenReturn(employee);

        InvalidInputException ex = assertThrows(
                InvalidInputException.class, () -> appointmentService.createAppointment(request, ACTOR_ID));
        assertTrue(ex.getMessage().contains("Employee does not belong to the business offering this service"));
    }

    @Test
    void createAppointment_employeeDoesNotPerformService_throwsInvalidInputException() {
        employee.getServiceItems().clear();

        CreateAppointmentRequestDto request = validRequest(100, null, null, null);

        when(serviceItemService.findById(10)).thenReturn(service);
        when(employeeService.findByIdForUpdate(20)).thenReturn(employee);

        InvalidInputException ex = assertThrows(
                InvalidInputException.class, () -> appointmentService.createAppointment(request, ACTOR_ID));
        assertEquals("Employee does not perform this service", ex.getMessage());
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    void createAppointment_employeeInactive_throwsInvalidInputException() {
        employee.setActive(false);

        CreateAppointmentRequestDto request = validRequest(100, null, null, null);

        when(serviceItemService.findById(10)).thenReturn(service);
        when(employeeService.findByIdForUpdate(20)).thenReturn(employee);

        InvalidInputException ex = assertThrows(
                InvalidInputException.class, () -> appointmentService.createAppointment(request, ACTOR_ID));
        assertTrue(ex.getMessage().contains("Employee is not active"));
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    void createAppointment_businessIdDoesNotMatchService_throwsInvalidInputException() {
        CreateAppointmentRequestDto request = new CreateAppointmentRequestDto(
                999, 10, 20, 100, null, null, null, LocalDate.of(2026, 12, 1), LocalTime.of(10, 0), null, null, null);

        when(serviceItemService.findById(10)).thenReturn(service);
        when(employeeService.findByIdForUpdate(20)).thenReturn(employee);

        InvalidInputException ex = assertThrows(
                InvalidInputException.class, () -> appointmentService.createAppointment(request, ACTOR_ID));
        assertTrue(ex.getMessage().contains("Service does not belong to the specified business"));
    }

    @Test
    void createAppointment_guestWithBlankName_throwsInvalidInputException() {
        CreateAppointmentRequestDto request = new CreateAppointmentRequestDto(
                1,
                10,
                20,
                null,
                "   ",
                "guest@example.com",
                "+40711111111",
                LocalDate.of(2026, 12, 1),
                LocalTime.of(10, 0),
                null,
                null,
                null);

        when(serviceItemService.findById(10)).thenReturn(service);
        when(employeeService.findByIdForUpdate(20)).thenReturn(employee);

        InvalidInputException ex = assertThrows(
                InvalidInputException.class, () -> appointmentService.createAppointment(request, ACTOR_ID));
        assertTrue(ex.getMessage().contains("clientName is required when clientId is not provided"));
    }

    @Test
    void createAppointment_guestWithoutEmailOrPhone_throwsInvalidInputException() {
        CreateAppointmentRequestDto request = new CreateAppointmentRequestDto(
                1,
                10,
                20,
                null,
                "Guest Name",
                null,
                "   ",
                LocalDate.of(2026, 12, 1),
                LocalTime.of(10, 0),
                null,
                null,
                null);

        when(serviceItemService.findById(10)).thenReturn(service);
        when(employeeService.findByIdForUpdate(20)).thenReturn(employee);

        InvalidInputException ex = assertThrows(
                InvalidInputException.class, () -> appointmentService.createAppointment(request, ACTOR_ID));
        assertTrue(ex.getMessage().contains("At least one of clientEmail or clientPhone must be provided"));
    }

    @Test
    void createAppointment_slotNotFree_throwsInvalidStateException() {
        CreateAppointmentRequestDto request = validRequest(100, null, null, null); // 14:00 - 14:45

        when(serviceItemService.findById(10)).thenReturn(service);
        when(employeeService.findByIdForUpdate(20)).thenReturn(employee);
        when(userService.findActiveUserById(100)).thenReturn(registeredClient);
        stubWorkSchedule(WORK_START, WORK_END);
        stubUnavailableSlots(LocalDate.of(2026, 12, 1), List.of());
        stubAppointmentsOfDay(List.of(existingAppointment(
                LocalDate.of(2026, 12, 1), LocalTime.of(13, 30), LocalTime.of(14, 30), AppointmentStatus.CONFIRMED)));

        InvalidStateException ex = assertThrows(
                InvalidStateException.class, () -> appointmentService.createAppointment(request, ACTOR_ID));
        assertTrue(ex.getMessage().contains("The selected time slot is not available"));
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    void createAppointment_saveViolatesDbConstraint_throwsDataConflictException() {
        CreateAppointmentRequestDto request = validRequest(100, null, null, null);

        when(serviceItemService.findById(10)).thenReturn(service);
        when(employeeService.findByIdForUpdate(20)).thenReturn(employee);
        when(userService.findActiveUserById(100)).thenReturn(registeredClient);
        stubFreeSlot(LocalDate.of(2026, 12, 1));
        when(appointmentRepository.save(any(Appointment.class)))
                .thenThrow(new DataIntegrityViolationException("chk_appointment_client"));

        DataConflictException ex = assertThrows(
                DataConflictException.class, () -> appointmentService.createAppointment(request, ACTOR_ID));
        assertTrue(ex.getMessage().contains("Appointment data violates database constraints"));
        assertInstanceOf(DataIntegrityViolationException.class, ex.getCause());
    }
    // endregion

    // region createGuestAppointment

    @Test
    void createGuestAppointment_slotFree_returnsSavedAppointment() {
        stubServiceAndEmployee();
        stubFreeSlot(GUEST_DATE);
        stubSaveWithId(500);

        AppointmentResponseDto response =
                appointmentService.createGuestAppointment(guestRequest(LocalTime.of(10, 0)), ACTOR_ID);

        assertNotNull(response);
        assertEquals(500, response.id());
        assertEquals(1, response.businessId());
        assertEquals(10, response.serviceId());
        assertNull(response.clientId());
        assertEquals("Ion Telefon", response.clientName());
        assertEquals("ion@example.com", response.clientEmail());
        assertEquals("+40700000000", response.clientPhone());
        assertEquals(20, response.employeeId());
        assertEquals(GUEST_DATE, response.date());
        assertEquals(LocalTime.of(10, 0), response.startTime());
        assertEquals(LocalTime.of(10, 45), response.endTime());
        assertEquals(AppointmentStatus.UNAVAILABLE, response.status());
        assertEquals(PaymentMethod.PHYSICAL, response.paymentMethod());
        assertEquals("Called by phone", response.clientNote());

        verify(appointmentRepository).save(any(Appointment.class));
    }

    @Test
    void createGuestAppointment_slotFree_publishesAppointmentCreatedEvent() {
        stubServiceAndEmployee();
        stubFreeSlot(GUEST_DATE);
        stubSaveWithId(500);

        appointmentService.createGuestAppointment(guestRequest(LocalTime.of(10, 0)), ACTOR_ID);

        verifyPublished(ActionType.APPOINTMENT_CREATED);
    }

    @Test
    void createGuestAppointment_noWorkScheduleOnDay_throwsInvalidStateException() {
        stubServiceAndEmployee();
        when(employeeService.findWorkScheduleByEmployeeId(eq(20), any(DayOfWeek.class)))
                .thenReturn(Optional.empty());

        assertSlotNotAvailable(guestRequest(LocalTime.of(10, 0)));
    }

    @Test
    void createGuestAppointment_startsBeforeWorkingHours_throwsInvalidStateException() {
        stubServiceAndEmployee();
        stubWorkSchedule(WORK_START, WORK_END);

        assertSlotNotAvailable(guestRequest(LocalTime.of(8, 30)));
    }

    @Test
    void createGuestAppointment_endsAfterWorkingHours_throwsInvalidStateException() {
        stubServiceAndEmployee();
        stubWorkSchedule(WORK_START, WORK_END);

        assertSlotNotAvailable(guestRequest(LocalTime.of(17, 30))); // ends 18:15
    }

    @Test
    void createGuestAppointment_fitsExactlyAtEndOfWorkingHours_returnsSavedAppointment() {
        stubServiceAndEmployee();
        stubFreeSlot(GUEST_DATE);
        stubSaveWithId(501);

        AppointmentResponseDto response =
                appointmentService.createGuestAppointment(guestRequest(LocalTime.of(17, 15)), ACTOR_ID); // ends 18:00

        assertEquals(LocalTime.of(18, 0), response.endTime());
        verify(appointmentRepository).save(any(Appointment.class));
    }

    @Test
    void createGuestAppointment_overlapsUnavailableSlot_throwsInvalidStateException() {
        stubServiceAndEmployee();
        stubWorkSchedule(WORK_START, WORK_END);
        stubUnavailableSlots(GUEST_DATE, List.of(breakOn(GUEST_DATE, LocalTime.of(12, 0), LocalTime.of(13, 0))));

        assertSlotNotAvailable(guestRequest(LocalTime.of(12, 30)));
    }

    @Test
    void createGuestAppointment_endsWhenUnavailableSlotStarts_returnsSavedAppointment() {
        stubServiceAndEmployee();
        stubWorkSchedule(WORK_START, WORK_END);
        stubUnavailableSlots(GUEST_DATE, List.of(breakOn(GUEST_DATE, LocalTime.of(12, 0), LocalTime.of(13, 0))));
        stubAppointmentsOfDay(List.of());
        stubSaveWithId(502);

        AppointmentResponseDto response =
                appointmentService.createGuestAppointment(guestRequest(LocalTime.of(11, 15)), ACTOR_ID); // ends 12:00

        assertEquals(LocalTime.of(12, 0), response.endTime());
        verify(appointmentRepository).save(any(Appointment.class));
    }

    @Test
    void createGuestAppointment_overlapsExistingAppointment_throwsInvalidStateException() {
        stubServiceAndEmployee();
        stubWorkSchedule(WORK_START, WORK_END);
        stubUnavailableSlots(GUEST_DATE, List.of());
        stubAppointmentsOfDay(List.of(existingAppointment(
                GUEST_DATE, LocalTime.of(10, 0), LocalTime.of(11, 0), AppointmentStatus.CONFIRMED)));

        assertSlotNotAvailable(guestRequest(LocalTime.of(10, 30)));
    }

    @Test
    void createGuestAppointment_overlapsCancelledAppointment_returnsSavedAppointment() {
        stubServiceAndEmployee();
        stubWorkSchedule(WORK_START, WORK_END);
        stubUnavailableSlots(GUEST_DATE, List.of());
        stubAppointmentsOfDay(List.of(existingAppointment(
                GUEST_DATE, LocalTime.of(10, 0), LocalTime.of(11, 0), AppointmentStatus.CANCELLED)));
        stubSaveWithId(503);

        AppointmentResponseDto response =
                appointmentService.createGuestAppointment(guestRequest(LocalTime.of(10, 30)), ACTOR_ID);

        assertEquals(503, response.id());
        verify(appointmentRepository).save(any(Appointment.class));
    }

    @Test
    void createGuestAppointment_startsWhenExistingAppointmentEnds_returnsSavedAppointment() {
        stubServiceAndEmployee();
        stubWorkSchedule(WORK_START, WORK_END);
        stubUnavailableSlots(GUEST_DATE, List.of());
        stubAppointmentsOfDay(List.of(
                existingAppointment(GUEST_DATE, LocalTime.of(9, 0), LocalTime.of(10, 0), AppointmentStatus.CONFIRMED)));
        stubSaveWithId(504);

        AppointmentResponseDto response =
                appointmentService.createGuestAppointment(guestRequest(LocalTime.of(10, 0)), ACTOR_ID);

        assertEquals(LocalTime.of(10, 0), response.startTime());
        verify(appointmentRepository).save(any(Appointment.class));
    }

    @Test
    void createGuestAppointment_serviceNotFound_throwsEntityNotFoundException() {
        when(serviceItemService.findById(10)).thenThrow(new EntityNotFoundException("Service not found"));

        assertThrows(
                EntityNotFoundException.class,
                () -> appointmentService.createGuestAppointment(guestRequest(LocalTime.of(10, 0)), ACTOR_ID));
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    void createGuestAppointment_employeeNotFound_throwsEntityNotFoundException() {
        when(serviceItemService.findById(10)).thenReturn(service);
        when(employeeService.findByIdForUpdate(20)).thenThrow(new EntityNotFoundException("Employee not found"));

        EntityNotFoundException ex = assertThrows(
                EntityNotFoundException.class,
                () -> appointmentService.createGuestAppointment(guestRequest(LocalTime.of(10, 0)), ACTOR_ID));
        assertTrue(ex.getMessage().contains("Employee not found"));
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    void createGuestAppointment_employeeFromOtherBusiness_throwsInvalidInputException() {
        employee.setBusiness(createBusiness(2, "Other Studio", ZONE));
        stubServiceAndEmployee();

        InvalidInputException ex = assertThrows(
                InvalidInputException.class,
                () -> appointmentService.createGuestAppointment(guestRequest(LocalTime.of(10, 0)), ACTOR_ID));
        assertTrue(ex.getMessage().contains("Employee does not belong to the business offering this service"));
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    void createGuestAppointment_employeeInactive_throwsInvalidInputException() {
        employee.setActive(false);
        stubServiceAndEmployee();

        InvalidInputException ex = assertThrows(
                InvalidInputException.class,
                () -> appointmentService.createGuestAppointment(guestRequest(LocalTime.of(10, 0)), ACTOR_ID));
        assertTrue(ex.getMessage().contains("Employee is not active"));
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    void createGuestAppointment_businessIdDoesNotMatchService_throwsInvalidInputException() {
        stubServiceAndEmployee();
        CreateAppointmentGhostClientRequestDto request = new CreateAppointmentGhostClientRequestDto(
                999,
                10,
                20,
                "Ion Telefon",
                "+40700000000",
                "ion@example.com",
                GUEST_DATE,
                LocalTime.of(10, 0),
                PaymentMethod.PHYSICAL,
                null);

        InvalidInputException ex = assertThrows(
                InvalidInputException.class, () -> appointmentService.createGuestAppointment(request, ACTOR_ID));
        assertTrue(ex.getMessage().contains("Service does not belong to the specified business"));
        verify(appointmentRepository, never()).save(any());
    }
    // endregion

    // region getDailySummary

    @Test
    void getDailySummary_validBusinessAndDate_calculatesTimezoneBoundsAndMapsDto() {
        // Arrange
        int businessId = 42;
        LocalDate date = LocalDate.of(2026, 11, 23);
        ZoneId zone = ZoneId.of("Europe/Bucharest"); // UTC+2 in November

        Business business = mock(Business.class);
        when(business.getTimezone()).thenReturn(zone);
        when(businessService.findById(businessId)).thenReturn(business);

        Instant expectedStart = Instant.parse("2026-11-22T22:00:00Z");
        Instant expectedEnd = Instant.parse("2026-11-23T22:00:00Z");

        AppointmentsTodaySummaryProjection projection = mock(AppointmentsTodaySummaryProjection.class);
        when(projection.getTotal()).thenReturn(10L);
        when(projection.getConfirmed()).thenReturn(6L);
        when(projection.getPending()).thenReturn(3L);
        when(projection.getCancelled()).thenReturn(1L);

        when(appointmentRepository.getDailySummary(
                        businessId,
                        expectedStart,
                        expectedEnd,
                        AppointmentStatus.CONFIRMED,
                        AppointmentStatus.UNAVAILABLE,
                        AppointmentStatus.CANCELLED))
                .thenReturn(projection);

        // Act
        AppointmentsTodaySummaryDto result = appointmentService.getDailySummary(businessId, date);

        // Assert
        assertEquals(10, result.number());
        assertEquals(6, result.confirmed());
        assertEquals(3, result.pending());
        assertEquals(1, result.cancelled());

        verify(appointmentRepository)
                .getDailySummary(
                        businessId,
                        expectedStart,
                        expectedEnd,
                        AppointmentStatus.CONFIRMED,
                        AppointmentStatus.UNAVAILABLE,
                        AppointmentStatus.CANCELLED);
    }

    @Test
    void getDailySummary_daylightSavingTransitionDay_calculates23HourWindow() {
        // Arrange: Europe/Bucharest springs forward on 2026-03-29 (03:00 -> 04:00)
        int businessId = 1;
        LocalDate dstStartDate = LocalDate.of(2026, 3, 29);
        ZoneId zone = ZoneId.of("Europe/Bucharest");

        Business business = mock(Business.class);
        when(business.getTimezone()).thenReturn(zone);
        when(businessService.findById(businessId)).thenReturn(business);

        Instant expectedStart = Instant.parse("2026-03-28T22:00:00Z");
        Instant expectedEnd = Instant.parse("2026-03-29T21:00:00Z"); // 23 hours later

        AppointmentsTodaySummaryProjection projection = mock(AppointmentsTodaySummaryProjection.class);
        when(appointmentRepository.getDailySummary(anyInt(), eq(expectedStart), eq(expectedEnd), any(), any(), any()))
                .thenReturn(projection);

        // Act
        appointmentService.getDailySummary(businessId, dstStartDate);

        // Assert
        verify(appointmentRepository)
                .getDailySummary(
                        businessId,
                        expectedStart,
                        expectedEnd,
                        AppointmentStatus.CONFIRMED,
                        AppointmentStatus.UNAVAILABLE,
                        AppointmentStatus.CANCELLED);
    }

    @Test
    void getDailySummary_countExceedsIntegerMax_throwsArithmeticException() {
        // Arrange
        int businessId = 1;
        LocalDate date = LocalDate.of(2026, 11, 23);

        Business business = mock(Business.class);
        when(business.getTimezone()).thenReturn(ZoneId.of("UTC"));
        when(businessService.findById(businessId)).thenReturn(business);

        AppointmentsTodaySummaryProjection projection = mock(AppointmentsTodaySummaryProjection.class);
        when(projection.getTotal()).thenReturn((long) Integer.MAX_VALUE + 1);

        when(appointmentRepository.getDailySummary(anyInt(), any(), any(), any(), any(), any()))
                .thenReturn(projection);

        // Act & Assert
        assertThrows(ArithmeticException.class, () -> appointmentService.getDailySummary(businessId, date));
    }
    // endregion

    // region cancelAppointment

    @Test
    void cancelAppointment_activeAppointment_returnsCancelledAppointment() {
        stubExistingAppointment(AppointmentStatus.CONFIRMED);

        AppointmentResponseDto response = appointmentService.cancelAppointment(77, ACTOR_ID);

        assertEquals(AppointmentStatus.CANCELLED, response.status());
    }

    @Test
    void cancelAppointment_activeAppointment_publishesAppointmentCancelledEvent() {
        stubExistingAppointment(AppointmentStatus.CONFIRMED);

        appointmentService.cancelAppointment(77, ACTOR_ID);

        verifyPublished(ActionType.APPOINTMENT_CANCELLED);
    }

    @Test
    void cancelAppointment_alreadyCancelled_throwsInvalidStateException() {
        stubCancelledAppointment();

        InvalidStateException ex =
                assertThrows(InvalidStateException.class, () -> appointmentService.cancelAppointment(77, ACTOR_ID));

        assertEquals("Appointment is already cancelled", ex.getMessage());
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    void cancelAppointment_alreadyCancelled_publishesNoEvent() {
        stubCancelledAppointment();

        assertThrows(InvalidStateException.class, () -> appointmentService.cancelAppointment(77, ACTOR_ID));

        verifyNoInteractions(eventPublisher);
    }

    // endregion

    // region updateAppointment

    @Test
    void updateAppointment_clientNoteOnly_returnsAppointmentWithNewNote() {
        stubExistingAppointment(AppointmentStatus.CONFIRMED);

        AppointmentResponseDto response = appointmentService.updateAppointment(
                77, new UpdateAppointmentRequestDto(null, null, null, null, "New note"), ACTOR_ID);

        assertEquals("New note", response.clientNote());
        verifyNoInteractions(userService);
    }

    @Test
    void updateAppointment_validRequest_publishesAppointmentUpdatedEvent() {
        stubExistingAppointment(AppointmentStatus.CONFIRMED);

        appointmentService.updateAppointment(
                77, new UpdateAppointmentRequestDto(null, null, null, null, "New note"), ACTOR_ID);

        verifyPublished(ActionType.APPOINTMENT_UPDATED);
    }

    // endregion

    // region helpers

    private void stubExistingAppointment(AppointmentStatus status) {
        Appointment appointment = existingAppointment(GUEST_DATE, LocalTime.of(10, 0), LocalTime.of(10, 45), status);
        when(appointmentRepository.findById(77)).thenReturn(Optional.of(appointment));
        when(appointmentRepository.save(appointment)).thenReturn(appointment);
    }

    private void stubCancelledAppointment() {
        Appointment appointment =
                existingAppointment(GUEST_DATE, LocalTime.of(10, 0), LocalTime.of(10, 45), AppointmentStatus.CANCELLED);
        when(appointmentRepository.findById(77)).thenReturn(Optional.of(appointment));
    }

    private void verifyPublished(ActionType type) {
        verify(eventPublisher)
                .publishEvent(argThat((DomainEvent e) -> e.type() == type && ACTOR_ID.equals(e.actorId())));
    }

    private void assertSlotNotAvailable(CreateAppointmentGhostClientRequestDto request) {
        InvalidStateException ex = assertThrows(
                InvalidStateException.class, () -> appointmentService.createGuestAppointment(request, ACTOR_ID));
        assertTrue(ex.getMessage().contains("The selected time slot is not available"));
        verify(appointmentRepository, never()).save(any());
    }

    private void stubServiceAndEmployee() {
        when(serviceItemService.findById(10)).thenReturn(service);
        when(employeeService.findByIdForUpdate(20)).thenReturn(employee);
    }

    private void stubFreeSlot(LocalDate date) {
        stubWorkSchedule(WORK_START, WORK_END);
        stubUnavailableSlots(date, List.of());
        stubAppointmentsOfDay(List.of());
    }

    private void stubWorkSchedule(LocalTime start, LocalTime end) {
        WorkSchedule schedule = new WorkSchedule();
        schedule.setEmployee(employee);
        schedule.setInterval(new TimeInterval(start, end));
        when(employeeService.findWorkScheduleByEmployeeId(eq(20), any(DayOfWeek.class)))
                .thenReturn(Optional.of(schedule));
    }

    private void stubUnavailableSlots(LocalDate date, List<UnavailableOccurrence> slots) {
        when(employeeService.getUnavailableSlots(20, date, null, null))
                .thenReturn(new UnavailableSlots(20, ZONE, date, date, slots));
    }

    private void stubAppointmentsOfDay(List<Appointment> appointments) {
        when(appointmentRepository.findByEmployee_IdOnDate(eq(20), any(Instant.class), any(Instant.class)))
                .thenReturn(appointments);
    }

    private void stubSaveWithId(int id) {
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> {
            Appointment a = inv.getArgument(0);
            a.setId(id);
            return a;
        });
    }

    private UnavailableOccurrence breakOn(LocalDate date, LocalTime start, LocalTime end) {
        return new UnavailableOccurrence(1, UnavailableType.BREAK, "Lunch", false, date, start, end);
    }

    private Appointment existingAppointment(LocalDate date, LocalTime start, LocalTime end, AppointmentStatus status) {
        Appointment a = new Appointment();
        a.setId(77);
        a.setEmployee(employee);
        a.setServiceItem(service);
        a.setStatus(status);
        a.setInterval(new DateTimeInterval(
                date.atTime(start).atZone(ZONE).toInstant(),
                date.atTime(end).atZone(ZONE).toInstant()));
        return a;
    }

    private CreateAppointmentGhostClientRequestDto guestRequest(LocalTime start) {
        return new CreateAppointmentGhostClientRequestDto(
                1,
                10,
                20,
                "Ion Telefon",
                "+40700000000",
                "ion@example.com",
                GUEST_DATE,
                start,
                PaymentMethod.PHYSICAL,
                "Called by phone");
    }

    private Business createBusiness(int id, String name, ZoneId timezone) {
        Business b = new Business();
        b.setId(id);
        b.setName(name);
        b.setTimezone(timezone);
        return b;
    }

    private ServiceItem createService(int id, Business b, String name, int duration, BigDecimal price) {
        ServiceItem s = new ServiceItem();
        s.setId(id);
        s.setBusiness(b);
        s.setName(name);
        s.setDurationMinutes(duration);
        s.setPrice(price);
        s.setPaymentMethod(PaymentMethod.PHYSICAL);
        return s;
    }

    private User createUser(int id, String first, String last, String email, String phone) {
        User u = new User();
        u.setId(id);
        u.setFirstName(first);
        u.setLastName(last);
        u.setEmail(email);
        u.setPhoneNumber(phone);
        return u;
    }

    private Employee createEmployee(int id, Business b, User u) {
        Employee e = new Employee();
        e.setId(id);
        e.setBusiness(b);
        e.setUser(u);
        return e;
    }

    private CreateAppointmentRequestDto validRequest(Integer clientId, String name, String email, String phone) {
        return new CreateAppointmentRequestDto(
                1,
                10,
                20,
                clientId,
                name,
                email,
                phone,
                LocalDate.of(2026, 12, 1),
                LocalTime.of(14, 0),
                PaymentMethod.PHYSICAL,
                AppointmentStatus.CONFIRMED,
                "Please be on time");
    }
    // endregion
}
