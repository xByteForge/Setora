package com.byteforge.setorabackend.unit.appointment;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.byteforge.setorabackend.appointment.*;
import com.byteforge.setorabackend.appointment.dtos.AppointmentResponseDto;
import com.byteforge.setorabackend.appointment.dtos.AppointmentsTodaySummaryDto;
import com.byteforge.setorabackend.appointment.dtos.AppointmentsTodaySummaryProjection;
import com.byteforge.setorabackend.appointment.dtos.CreateAppointmentGhostClientRequestDto;
import com.byteforge.setorabackend.appointment.dtos.CreateAppointmentRequestDto;
import com.byteforge.setorabackend.appointment.dtos.UpdateAppointmentRequestDto;
import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.business.service.BusinessService;
import com.byteforge.setorabackend.common.DateTimeInterval;
import com.byteforge.setorabackend.common.DateTimeUtils;
import com.byteforge.setorabackend.common.TimeInterval;
import com.byteforge.setorabackend.common.event.ActionType;
import com.byteforge.setorabackend.common.event.DomainEvent;
import com.byteforge.setorabackend.employees.model.AvailabilityDtos.UnavailableOccurrence;
import com.byteforge.setorabackend.employees.model.AvailabilityDtos.UnavailableSlots;
import com.byteforge.setorabackend.employees.model.Employee;
import com.byteforge.setorabackend.employees.model.UnavailableType;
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
import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class AppointmentServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Bucharest");
    private static final LocalDate GUEST_DATE = LocalDate.of(2026, 12, 1);
    private static final LocalTime WORK_START = LocalTime.of(9, 0);
    private static final LocalTime WORK_END = LocalTime.of(18, 0);
    private static final int BUSINESS_ID = 1;
    private static final int SERVICE_ID = 10;
    private static final int EMPLOYEE_ID = 20;
    private static final int APPOINTMENT_ID = 77;
    private static final int CLIENT_ID = 100;
    private static final int EMPLOYEE_USER_ID = 50;
    private static final int OWNER_ID = 30;
    private static final int OTHER_USER_ID = 999;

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
    private MockedStatic<DateTimeUtils> dateTimeUtilsMock;

    @BeforeEach
    void setUp() {
        business = createBusiness(BUSINESS_ID, "Studio Test", ZONE);
        service = createService(SERVICE_ID, business, "Haircut", 45, BigDecimal.valueOf(60.00));
        employeeUser = createUser(EMPLOYEE_USER_ID, "George", "Ionescu", "george@example.com", "+40733445566");
        employee = createEmployee(EMPLOYEE_ID, business, employeeUser);
        employee.getServiceItems().add(service);
        registeredClient = createUser(CLIENT_ID, "Maria", "Popescu", "maria@example.com", "+40722334455");
        business.setOwner(createUser(OWNER_ID, "Emma", "Pavel", "emma@example.com", "+40711223344"));
        dateTimeUtilsMock = Mockito.mockStatic(DateTimeUtils.class);
    }

    @AfterEach
    void tearDown() {
        dateTimeUtilsMock.close();
    }
    // region createAppointment

    @Test
    void createAppointment_registeredClientAndFreeSlot_returnsSavedAppointment() {
        CreateAppointmentRequestDto request = validRequest(CLIENT_ID, null, null, null);

        when(serviceItemService.findById(SERVICE_ID)).thenReturn(service);
        when(employeeService.findByIdForUpdate(EMPLOYEE_ID)).thenReturn(employee);
        when(userService.findActiveUserById(CLIENT_ID)).thenReturn(registeredClient);
        stubFreeSlot(LocalDate.of(2026, 12, 1));
        stubSaveWithId(999);

        AppointmentResponseDto response = appointmentService.createAppointment(request, CLIENT_ID);

        assertNotNull(response);
        assertEquals(999, response.id());
        assertEquals(BUSINESS_ID, response.businessId());
        assertEquals(SERVICE_ID, response.serviceId());
        assertEquals("Haircut", response.serviceName());
        assertEquals(CLIENT_ID, response.clientId());
        assertEquals("Maria Popescu", response.clientName());
        assertEquals("maria@example.com", response.clientEmail());
        assertEquals("+40722334455", response.clientPhone());
        assertEquals(EMPLOYEE_ID, response.employeeId());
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
        when(serviceItemService.findById(SERVICE_ID)).thenReturn(service);
        when(employeeService.findByIdForUpdate(EMPLOYEE_ID)).thenReturn(employee);
        when(userService.findActiveUserById(CLIENT_ID)).thenReturn(registeredClient);
        stubFreeSlot(LocalDate.of(2026, 12, 1));
        stubSaveWithId(999);

        appointmentService.createAppointment(validRequest(CLIENT_ID, null, null, null), CLIENT_ID);

        verifyPublished(ActionType.APPOINTMENT_CREATED, CLIENT_ID);
    }

    @Test
    void createAppointment_nullRequest_throwsInvalidInputException() {
        InvalidInputException ex =
                assertThrows(InvalidInputException.class, () -> appointmentService.createAppointment(null, CLIENT_ID));
        assertTrue(ex.getMessage().contains("Request body is required"));
    }

    @Test
    void createAppointment_missingServiceId_throwsInvalidInputException() {
        CreateAppointmentRequestDto request = new CreateAppointmentRequestDto(
                BUSINESS_ID,
                null,
                EMPLOYEE_ID,
                CLIENT_ID,
                null,
                null,
                null,
                LocalDate.of(2026, 12, 1),
                LocalTime.of(10, 0),
                null,
                null,
                null);

        InvalidInputException ex = assertThrows(
                InvalidInputException.class, () -> appointmentService.createAppointment(request, CLIENT_ID));
        assertTrue(ex.getMessage().contains("serviceId is required"));
    }

    @Test
    void createAppointment_missingEmployeeId_throwsInvalidInputException() {
        CreateAppointmentRequestDto request = new CreateAppointmentRequestDto(
                BUSINESS_ID,
                SERVICE_ID,
                null,
                CLIENT_ID,
                null,
                null,
                null,
                LocalDate.of(2026, 12, 1),
                LocalTime.of(10, 0),
                null,
                null,
                null);

        InvalidInputException ex = assertThrows(
                InvalidInputException.class, () -> appointmentService.createAppointment(request, CLIENT_ID));
        assertTrue(ex.getMessage().contains("employeeId is required"));
    }

    @Test
    void createAppointment_missingDate_throwsInvalidInputException() {
        CreateAppointmentRequestDto request = new CreateAppointmentRequestDto(
                BUSINESS_ID,
                SERVICE_ID,
                EMPLOYEE_ID,
                CLIENT_ID,
                null,
                null,
                null,
                null,
                LocalTime.of(10, 0),
                null,
                null,
                null);

        InvalidInputException ex = assertThrows(
                InvalidInputException.class, () -> appointmentService.createAppointment(request, CLIENT_ID));
        assertTrue(ex.getMessage().contains("date is required"));
    }

    @Test
    void createAppointment_missingStartTime_throwsInvalidInputException() {
        CreateAppointmentRequestDto request = new CreateAppointmentRequestDto(
                BUSINESS_ID,
                SERVICE_ID,
                EMPLOYEE_ID,
                CLIENT_ID,
                null,
                null,
                null,
                LocalDate.of(2026, 12, 1),
                null,
                null,
                null,
                null);

        InvalidInputException ex = assertThrows(
                InvalidInputException.class, () -> appointmentService.createAppointment(request, CLIENT_ID));
        assertTrue(ex.getMessage().contains("startTime is required"));
    }

    @Test
    void createAppointment_employeeFromOtherBusiness_throwsInvalidInputException() {
        Business otherBusiness = createBusiness(2, "Other Studio", ZONE);
        employee.setBusiness(otherBusiness);

        CreateAppointmentRequestDto request = validRequest(CLIENT_ID, null, null, null);

        when(serviceItemService.findById(SERVICE_ID)).thenReturn(service);
        when(employeeService.findByIdForUpdate(EMPLOYEE_ID)).thenReturn(employee);

        InvalidInputException ex = assertThrows(
                InvalidInputException.class, () -> appointmentService.createAppointment(request, CLIENT_ID));
        assertTrue(ex.getMessage().contains("Employee does not belong to the business offering this service"));
    }

    @Test
    void createAppointment_employeeDoesNotPerformService_throwsInvalidInputException() {
        employee.getServiceItems().clear();

        CreateAppointmentRequestDto request = validRequest(CLIENT_ID, null, null, null);

        when(serviceItemService.findById(SERVICE_ID)).thenReturn(service);
        when(employeeService.findByIdForUpdate(EMPLOYEE_ID)).thenReturn(employee);

        InvalidInputException ex = assertThrows(
                InvalidInputException.class, () -> appointmentService.createAppointment(request, CLIENT_ID));
        assertEquals("Employee does not perform this service", ex.getMessage());
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    void createAppointment_employeeInactive_throwsInvalidInputException() {
        employee.setActive(false);

        CreateAppointmentRequestDto request = validRequest(CLIENT_ID, null, null, null);

        when(serviceItemService.findById(SERVICE_ID)).thenReturn(service);
        when(employeeService.findByIdForUpdate(EMPLOYEE_ID)).thenReturn(employee);

        InvalidInputException ex = assertThrows(
                InvalidInputException.class, () -> appointmentService.createAppointment(request, CLIENT_ID));
        assertTrue(ex.getMessage().contains("Employee is not active"));
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    void createAppointment_businessIdDoesNotMatchService_throwsInvalidInputException() {
        CreateAppointmentRequestDto request = new CreateAppointmentRequestDto(
                999,
                SERVICE_ID,
                EMPLOYEE_ID,
                CLIENT_ID,
                null,
                null,
                null,
                LocalDate.of(2026, 12, 1),
                LocalTime.of(10, 0),
                null,
                null,
                null);

        when(serviceItemService.findById(SERVICE_ID)).thenReturn(service);
        when(employeeService.findByIdForUpdate(EMPLOYEE_ID)).thenReturn(employee);

        InvalidInputException ex = assertThrows(
                InvalidInputException.class, () -> appointmentService.createAppointment(request, CLIENT_ID));
        assertTrue(ex.getMessage().contains("Service does not belong to the specified business"));
    }

    @Test
    void createAppointment_slotNotFree_throwsInvalidStateException() {
        CreateAppointmentRequestDto request = validRequest(CLIENT_ID, null, null, null); // 14:00 - 14:45

        when(serviceItemService.findById(SERVICE_ID)).thenReturn(service);
        when(employeeService.findByIdForUpdate(EMPLOYEE_ID)).thenReturn(employee);
        when(userService.findActiveUserById(CLIENT_ID)).thenReturn(registeredClient);
        stubWorkSchedule(WORK_START, WORK_END);
        stubUnavailableSlots(LocalDate.of(2026, 12, 1), List.of());
        stubAppointmentsOfDay(List.of(existingAppointment(
                LocalDate.of(2026, 12, 1), LocalTime.of(13, 30), LocalTime.of(14, 30), AppointmentStatus.CONFIRMED)));

        InvalidStateException ex = assertThrows(
                InvalidStateException.class, () -> appointmentService.createAppointment(request, CLIENT_ID));
        assertTrue(ex.getMessage().contains("The selected time slot is not available"));
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    void createAppointment_saveViolatesDbConstraint_throwsDataConflictException() {
        CreateAppointmentRequestDto request = validRequest(CLIENT_ID, null, null, null);

        when(serviceItemService.findById(SERVICE_ID)).thenReturn(service);
        when(employeeService.findByIdForUpdate(EMPLOYEE_ID)).thenReturn(employee);
        when(userService.findActiveUserById(CLIENT_ID)).thenReturn(registeredClient);
        stubFreeSlot(LocalDate.of(2026, 12, 1));
        when(appointmentRepository.save(any(Appointment.class)))
                .thenThrow(new DataIntegrityViolationException("chk_appointment_client"));

        DataConflictException ex = assertThrows(
                DataConflictException.class, () -> appointmentService.createAppointment(request, CLIENT_ID));
        assertTrue(ex.getMessage().contains("Appointment data violates database constraints"));
        assertInstanceOf(DataIntegrityViolationException.class, ex.getCause());
    }

    @Test
    void createAppointment_missingClientId_throwsInvalidInputException() {
        CreateAppointmentRequestDto request = validRequest(null, "Ana Guest", "ana@example.com", null);

        InvalidInputException ex = assertThrows(
                InvalidInputException.class, () -> appointmentService.createAppointment(request, EMPLOYEE_USER_ID));
        assertEquals("clientId is required", ex.getMessage());
    }

    @Test
    void createAppointment_actorIsOtherUser_throwsAccessDeniedException() {
        stubServiceAndEmployee();

        AccessDeniedException ex = assertThrows(
                AccessDeniedException.class,
                () -> appointmentService.createAppointment(validRequest(CLIENT_ID, null, null, null), OTHER_USER_ID));
        assertEquals("You are not allowed to book this appointment", ex.getMessage());
    }

    @Test
    void createAppointment_actorIsOtherUser_savesNothing() {
        stubServiceAndEmployee();

        assertThrows(
                AccessDeniedException.class,
                () -> appointmentService.createAppointment(validRequest(CLIENT_ID, null, null, null), OTHER_USER_ID));

        verify(appointmentRepository, never()).save(any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void createAppointment_actorIsAssignedEmployee_returnsSavedAppointment() {
        stubServiceAndEmployee();
        when(userService.findActiveUserById(CLIENT_ID)).thenReturn(registeredClient);
        stubFreeSlot(LocalDate.of(2026, 12, 1));
        stubSaveWithId(999);

        AppointmentResponseDto response =
                appointmentService.createAppointment(validRequest(CLIENT_ID, null, null, null), EMPLOYEE_USER_ID);

        assertEquals(CLIENT_ID, response.clientId());
    }

    @Test
    void createAppointment_actorIsBusinessOwner_returnsSavedAppointment() {
        stubServiceAndEmployee();
        when(userService.findActiveUserById(CLIENT_ID)).thenReturn(registeredClient);
        stubFreeSlot(LocalDate.of(2026, 12, 1));
        stubSaveWithId(999);

        AppointmentResponseDto response =
                appointmentService.createAppointment(validRequest(CLIENT_ID, null, null, null), OWNER_ID);

        assertEquals(CLIENT_ID, response.clientId());
    }

    @Test
    void createAppointment_startsAfterLocalBusinessTime_throwsInvalidInputException() {
        stubServiceAndEmployee();
        when(userService.findActiveUserById(CLIENT_ID)).thenReturn(registeredClient);
        dateTimeUtilsMock
                .when(() -> DateTimeUtils.requireAppointmentDateAfterLocalBusinessTime(any(), any()))
                .thenThrow(new InvalidInputException("Invalid appointment date. It is after local business time."));

        assertThrows(
                InvalidInputException.class,
                () -> appointmentService.createAppointment(validRequest(CLIENT_ID, null, null, null), CLIENT_ID));
        verify(appointmentRepository, never()).save(any());
    }
    // endregion

    // region createGuestAppointment

    @Test
    void createGuestAppointment_slotFree_returnsSavedAppointment() {
        stubServiceAndEmployee();
        stubFreeSlot(GUEST_DATE);
        stubSaveWithId(500);

        AppointmentResponseDto response =
                appointmentService.createGuestAppointment(guestRequest(LocalTime.of(10, 0)), EMPLOYEE_USER_ID);

        assertNotNull(response);
        assertEquals(500, response.id());
        assertEquals(BUSINESS_ID, response.businessId());
        assertEquals(SERVICE_ID, response.serviceId());
        assertNull(response.clientId());
        assertEquals("Ion Telefon", response.clientName());
        assertEquals("ion@example.com", response.clientEmail());
        assertEquals("+40700000000", response.clientPhone());
        assertEquals(EMPLOYEE_ID, response.employeeId());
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

        appointmentService.createGuestAppointment(guestRequest(LocalTime.of(10, 0)), EMPLOYEE_USER_ID);

        verifyPublished(ActionType.APPOINTMENT_CREATED, EMPLOYEE_USER_ID);
    }

    @Test
    void createGuestAppointment_noWorkScheduleOnDay_throwsInvalidStateException() {
        stubServiceAndEmployee();
        when(employeeService.findWorkScheduleByEmployeeId(eq(EMPLOYEE_ID), any(DayOfWeek.class)))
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

        AppointmentResponseDto response = appointmentService.createGuestAppointment(
                guestRequest(LocalTime.of(17, 15)), EMPLOYEE_USER_ID); // ends 18:00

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

        AppointmentResponseDto response = appointmentService.createGuestAppointment(
                guestRequest(LocalTime.of(11, 15)), EMPLOYEE_USER_ID); // ends 12:00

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
                appointmentService.createGuestAppointment(guestRequest(LocalTime.of(10, 30)), EMPLOYEE_USER_ID);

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
                appointmentService.createGuestAppointment(guestRequest(LocalTime.of(10, 0)), EMPLOYEE_USER_ID);

        assertEquals(LocalTime.of(10, 0), response.startTime());
        verify(appointmentRepository).save(any(Appointment.class));
    }

    @Test
    void createGuestAppointment_startsAfterLocalBusinessTime_throwsInvalidInputException() {
        stubServiceAndEmployee();
        dateTimeUtilsMock
                .when(() -> DateTimeUtils.requireAppointmentDateAfterLocalBusinessTime(any(), any()))
                .thenThrow(new InvalidInputException("Invalid appointment date. It is after local business time."));

        CreateAppointmentGhostClientRequestDto createAppointmentGhostClientRequestDto =
                new CreateAppointmentGhostClientRequestDto(
                        1,
                        10,
                        20,
                        "Ion Telefon",
                        "+40700000000",
                        "ion@example.com",
                        LocalDate.now(ZONE),
                        LocalTime.now(ZONE).minusMinutes(10),
                        PaymentMethod.PHYSICAL,
                        "Called by phone");

        assertThrows(
                InvalidInputException.class,
                () -> appointmentService.createGuestAppointment(
                        createAppointmentGhostClientRequestDto, EMPLOYEE_USER_ID));
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    void createGuestAppointment_serviceNotFound_throwsEntityNotFoundException() {
        when(serviceItemService.findById(SERVICE_ID)).thenThrow(new EntityNotFoundException("Service not found"));

        assertThrows(
                EntityNotFoundException.class,
                () -> appointmentService.createGuestAppointment(guestRequest(LocalTime.of(10, 0)), EMPLOYEE_USER_ID));
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    void createGuestAppointment_employeeNotFound_throwsEntityNotFoundException() {
        when(serviceItemService.findById(SERVICE_ID)).thenReturn(service);
        when(employeeService.findByIdForUpdate(EMPLOYEE_ID))
                .thenThrow(new EntityNotFoundException("Employee not found"));

        EntityNotFoundException ex = assertThrows(
                EntityNotFoundException.class,
                () -> appointmentService.createGuestAppointment(guestRequest(LocalTime.of(10, 0)), EMPLOYEE_USER_ID));
        assertTrue(ex.getMessage().contains("Employee not found"));
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    void createGuestAppointment_employeeFromOtherBusiness_throwsInvalidInputException() {
        employee.setBusiness(createBusiness(2, "Other Studio", ZONE));
        stubServiceAndEmployee();

        InvalidInputException ex = assertThrows(
                InvalidInputException.class,
                () -> appointmentService.createGuestAppointment(guestRequest(LocalTime.of(10, 0)), EMPLOYEE_USER_ID));
        assertTrue(ex.getMessage().contains("Employee does not belong to the business offering this service"));
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    void createGuestAppointment_employeeInactive_throwsInvalidInputException() {
        employee.setActive(false);
        stubServiceAndEmployee();

        ConflictException ex = assertThrows(
                ConflictException.class,
                () -> appointmentService.createGuestAppointment(guestRequest(LocalTime.of(10, 0)), EMPLOYEE_USER_ID));
        assertTrue(ex.getMessage().contains("Employee is not active"));
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    void createGuestAppointment_businessIdDoesNotMatchService_throwsInvalidInputException() {
        stubServiceAndEmployee();
        CreateAppointmentGhostClientRequestDto request = new CreateAppointmentGhostClientRequestDto(
                999,
                SERVICE_ID,
                EMPLOYEE_ID,
                "Ion Telefon",
                "+40700000000",
                "ion@example.com",
                GUEST_DATE,
                LocalTime.of(10, 0),
                PaymentMethod.PHYSICAL,
                null);

        InvalidInputException ex = assertThrows(
                InvalidInputException.class,
                () -> appointmentService.createGuestAppointment(request, EMPLOYEE_USER_ID));
        assertTrue(ex.getMessage().contains("Service does not belong to the specified business"));
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    void createGuestAppointment_actorIsNotStaff_throwsAccessDeniedException() {
        stubServiceAndEmployee();

        AccessDeniedException ex = assertThrows(
                AccessDeniedException.class,
                () -> appointmentService.createGuestAppointment(guestRequest(LocalTime.of(10, 0)), CLIENT_ID));
        assertEquals("You are not allowed to book this appointment", ex.getMessage());
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    void createGuestAppointment_actorIsBusinessOwner_returnsSavedAppointment() {
        stubServiceAndEmployee();
        stubFreeSlot(GUEST_DATE);
        stubSaveWithId(500);

        AppointmentResponseDto response =
                appointmentService.createGuestAppointment(guestRequest(LocalTime.of(10, 0)), OWNER_ID);

        assertEquals(500, response.id());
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

        AppointmentResponseDto response = appointmentService.cancelAppointment(APPOINTMENT_ID, EMPLOYEE_USER_ID);

        assertEquals(AppointmentStatus.CANCELLED, response.status());
    }

    @Test
    void cancelAppointment_activeAppointment_publishesAppointmentCancelledEvent() {
        stubExistingAppointment(AppointmentStatus.CONFIRMED);

        appointmentService.cancelAppointment(APPOINTMENT_ID, EMPLOYEE_USER_ID);

        verifyPublished(ActionType.APPOINTMENT_CANCELLED, EMPLOYEE_USER_ID);
    }

    @Test
    void cancelAppointment_alreadyCancelled_throwsInvalidStateException() {
        stubCancelledAppointment();

        InvalidStateException ex = assertThrows(
                InvalidStateException.class,
                () -> appointmentService.cancelAppointment(APPOINTMENT_ID, EMPLOYEE_USER_ID));

        assertEquals("Appointment is already cancelled", ex.getMessage());
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    void cancelAppointment_alreadyCancelled_publishesNoEvent() {
        stubCancelledAppointment();

        assertThrows(
                InvalidStateException.class,
                () -> appointmentService.cancelAppointment(APPOINTMENT_ID, EMPLOYEE_USER_ID));

        verifyNoInteractions(eventPublisher);
    }

    @Test
    void cancelAppointment_actorIsClient_returnsCancelledAppointment() {
        stubExistingAppointmentOf(registeredClient, AppointmentStatus.CONFIRMED);

        AppointmentResponseDto response = appointmentService.cancelAppointment(APPOINTMENT_ID, CLIENT_ID);

        assertEquals(AppointmentStatus.CANCELLED, response.status());
    }

    @Test
    void cancelAppointment_actorIsBusinessOwner_returnsCancelledAppointment() {
        stubExistingAppointment(AppointmentStatus.CONFIRMED);

        AppointmentResponseDto response = appointmentService.cancelAppointment(APPOINTMENT_ID, OWNER_ID);

        assertEquals(AppointmentStatus.CANCELLED, response.status());
    }

    @Test
    void cancelAppointment_actorIsOtherUser_throwsAccessDeniedException() {
        stubFoundAppointment(AppointmentStatus.CONFIRMED);

        AccessDeniedException ex = assertThrows(
                AccessDeniedException.class, () -> appointmentService.cancelAppointment(APPOINTMENT_ID, OTHER_USER_ID));
        assertEquals("You are not allowed to modify this appointment", ex.getMessage());
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    void cancelAppointment_actorIsOtherUser_publishesNoEvent() {
        stubFoundAppointment(AppointmentStatus.CONFIRMED);

        assertThrows(
                AccessDeniedException.class, () -> appointmentService.cancelAppointment(APPOINTMENT_ID, OTHER_USER_ID));

        verifyNoInteractions(eventPublisher);
    }

    @Test
    void cancelAppointment_otherUserOnCancelledAppointment_throwsAccessDeniedException() {
        stubCancelledAppointment();

        assertThrows(
                AccessDeniedException.class, () -> appointmentService.cancelAppointment(APPOINTMENT_ID, OTHER_USER_ID));
    }

    // endregion

    // region updateAppointment

    @Test
    void updateAppointment_clientNoteOnly_returnsAppointmentWithNewNote() {
        stubExistingAppointment(AppointmentStatus.CONFIRMED);

        AppointmentResponseDto response = appointmentService.updateAppointment(
                APPOINTMENT_ID, new UpdateAppointmentRequestDto(null, null, null, null, "New note"), EMPLOYEE_USER_ID);

        assertEquals("New note", response.clientNote());
        verifyNoInteractions(userService);
    }

    @Test
    void updateAppointment_validRequest_publishesAppointmentUpdatedEvent() {
        stubExistingAppointment(AppointmentStatus.CONFIRMED);

        appointmentService.updateAppointment(
                APPOINTMENT_ID, new UpdateAppointmentRequestDto(null, null, null, null, "New note"), EMPLOYEE_USER_ID);

        verifyPublished(ActionType.APPOINTMENT_UPDATED, EMPLOYEE_USER_ID);
    }

    @Test
    void updateAppointment_actorIsOtherUser_throwsAccessDeniedException() {
        stubFoundAppointment(AppointmentStatus.CONFIRMED);

        AccessDeniedException ex = assertThrows(
                AccessDeniedException.class,
                () -> appointmentService.updateAppointment(
                        APPOINTMENT_ID,
                        new UpdateAppointmentRequestDto(null, null, null, null, "New note"),
                        OTHER_USER_ID));
        assertEquals("You are not allowed to modify this appointment", ex.getMessage());
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    void updateAppointment_actorIsBusinessOwner_returnsUpdatedAppointment() {
        stubExistingAppointment(AppointmentStatus.CONFIRMED);

        AppointmentResponseDto response = appointmentService.updateAppointment(
                APPOINTMENT_ID, new UpdateAppointmentRequestDto(null, null, null, null, "New note"), OWNER_ID);

        assertEquals("New note", response.clientNote());
    }

    // endregion

    // region helpers

    private void stubExistingAppointment(AppointmentStatus status) {
        stubExistingAppointmentOf(null, status);
    }

    private void stubExistingAppointmentOf(User client, AppointmentStatus status) {
        Appointment appointment = existingAppointment(GUEST_DATE, LocalTime.of(10, 0), LocalTime.of(10, 45), status);
        appointment.setClient(client);
        when(appointmentRepository.findById(APPOINTMENT_ID)).thenReturn(Optional.of(appointment));
        when(appointmentRepository.save(appointment)).thenReturn(appointment);
    }

    // found but never saved (the call fails before saving)
    private void stubFoundAppointment(AppointmentStatus status) {
        when(appointmentRepository.findById(APPOINTMENT_ID))
                .thenReturn(Optional.of(
                        existingAppointment(GUEST_DATE, LocalTime.of(10, 0), LocalTime.of(10, 45), status)));
    }

    private void stubCancelledAppointment() {
        Appointment appointment =
                existingAppointment(GUEST_DATE, LocalTime.of(10, 0), LocalTime.of(10, 45), AppointmentStatus.CANCELLED);
        when(appointmentRepository.findById(APPOINTMENT_ID)).thenReturn(Optional.of(appointment));
    }

    private void verifyPublished(ActionType type, int actorId) {
        verify(eventPublisher).publishEvent(argThat((DomainEvent e) -> e.type() == type && e.actorId() == actorId));
    }

    private void assertSlotNotAvailable(CreateAppointmentGhostClientRequestDto request) {
        InvalidStateException ex = assertThrows(
                InvalidStateException.class,
                () -> appointmentService.createGuestAppointment(request, EMPLOYEE_USER_ID));
        assertTrue(ex.getMessage().contains("The selected time slot is not available"));
        verify(appointmentRepository, never()).save(any());
    }

    private void stubServiceAndEmployee() {
        when(serviceItemService.findById(SERVICE_ID)).thenReturn(service);
        when(employeeService.findByIdForUpdate(EMPLOYEE_ID)).thenReturn(employee);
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
        when(employeeService.findWorkScheduleByEmployeeId(eq(EMPLOYEE_ID), any(DayOfWeek.class)))
                .thenReturn(Optional.of(schedule));
    }

    private void stubUnavailableSlots(LocalDate date, List<UnavailableOccurrence> slots) {
        when(employeeService.getUnavailableSlots(EMPLOYEE_ID, date, null, null))
                .thenReturn(new UnavailableSlots(EMPLOYEE_ID, ZONE, date, date, slots));
    }

    private void stubAppointmentsOfDay(List<Appointment> appointments) {
        when(appointmentRepository.findByEmployee_IdOnDate(eq(EMPLOYEE_ID), any(Instant.class), any(Instant.class)))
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
        a.setId(APPOINTMENT_ID);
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
                BUSINESS_ID,
                SERVICE_ID,
                EMPLOYEE_ID,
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
                BUSINESS_ID,
                SERVICE_ID,
                EMPLOYEE_ID,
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
