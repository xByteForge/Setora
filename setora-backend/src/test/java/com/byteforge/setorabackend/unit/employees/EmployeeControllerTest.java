package com.byteforge.setorabackend.unit.employees;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.byteforge.setorabackend.appointment.PaymentMethod;
import com.byteforge.setorabackend.employees.controller.EmployeeController;
import com.byteforge.setorabackend.employees.model.AvailabilityDtos.*;
import com.byteforge.setorabackend.employees.model.EmployeeResponseDto;
import com.byteforge.setorabackend.employees.model.UnavailableType;
import com.byteforge.setorabackend.employees.service.EmployeeService;
import com.byteforge.setorabackend.serviceItem.dtos.ServiceResponseDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class EmployeeControllerTest {

    @Mock
    private EmployeeService employeeService;

    @InjectMocks
    private EmployeeController employeeController;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mockMvc = MockMvcBuilders.standaloneSetup(employeeController)
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();

        Jwt jwt =
                Jwt.withTokenValue("token").header("alg", "none").subject("100").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void returnsEmployeesForBusiness() throws Exception {
        int businessId = 1;
        EmployeeResponseDto dto = new EmployeeResponseDto(
                10, businessId, 100, "Alex Smith", "alex@example.com", "+40711223344", "Stylist", true, List.of(1, 2));

        when(employeeService.getEmployeesByBusinessId(businessId)).thenReturn(List.of(dto));

        mockMvc.perform(get("/api/employees")
                        .param("businessId", String.valueOf(businessId))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].businessId").value(businessId))
                .andExpect(jsonPath("$[0].userId").value(100))
                .andExpect(jsonPath("$[0].name").value("Alex Smith"))
                .andExpect(jsonPath("$[0].email").value("alex@example.com"))
                .andExpect(jsonPath("$[0].phoneNumber").value("+40711223344"))
                .andExpect(jsonPath("$[0].employmentRole").value("Stylist"))
                .andExpect(jsonPath("$[0].active").value(true))
                .andExpect(jsonPath("$[0].serviceIds.length()").value(2));

        verify(employeeService).getEmployeesByBusinessId(businessId);
    }

    @Test
    void returnsEmptyListWhenNoEmployees() throws Exception {
        int businessId = 99;
        when(employeeService.getEmployeesByBusinessId(businessId)).thenReturn(Collections.emptyList());

        mockMvc.perform(get("/api/employees")
                        .param("businessId", String.valueOf(businessId))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());

        verify(employeeService).getEmployeesByBusinessId(businessId);
    }

    @Test
    void rejectsMissingBusinessId() throws Exception {
        mockMvc.perform(get("/api/employees").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsEmployeeServices() throws Exception {
        int employeeId = 10;
        ServiceResponseDto serviceDto = new ServiceResponseDto(
                5, 1, "Haircut", "Classic haircut", null, new BigDecimal("50.00"), 30, true, PaymentMethod.PHYSICAL);

        when(employeeService.getServicesByEmployeeId(employeeId)).thenReturn(List.of(serviceDto));

        mockMvc.perform(get("/api/employees/{employeeId}/services", employeeId).contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(5))
                .andExpect(jsonPath("$[0].name").value("Haircut"))
                .andExpect(jsonPath("$[0].durationMinutes").value(30));

        verify(employeeService).getServicesByEmployeeId(employeeId);
    }

    @Test
    void returnsWorkingHours() throws Exception {
        int employeeId = 10;
        WorkingHours workingHours = new WorkingHours(
                employeeId,
                ZoneOffset.UTC,
                List.of(new WorkingDay(DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(17, 0))));

        when(employeeService.getWorkingHours(employeeId)).thenReturn(workingHours);

        mockMvc.perform(get("/api/employees/{employeeId}/working-hours", employeeId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employeeId").value(employeeId))
                .andExpect(jsonPath("$.days.length()").value(1))
                .andExpect(jsonPath("$.days[0].dayOfWeek").value("MONDAY"));

        verify(employeeService).getWorkingHours(employeeId);
    }

    @Test
    void createsUnavailableSlot() throws Exception {
        int employeeId = 10;
        LocalDate date = LocalDate.of(2026, 12, 10);
        UnavailableSlotRequest request = new UnavailableSlotRequest(
                UnavailableType.BREAK, "Lunch", date, null, LocalTime.of(12, 0), LocalTime.of(13, 0));
        UnavailableSlotResponse slotResponse = new UnavailableSlotResponse(
                100,
                employeeId,
                UnavailableType.BREAK,
                "Lunch",
                false,
                date,
                null,
                LocalTime.of(12, 0),
                LocalTime.of(13, 0));
        CreateSlotResponse response = new CreateSlotResponse(slotResponse, List.of());

        when(employeeService.createUnavailableSlot(eq(employeeId), any(UnavailableSlotRequest.class), eq(100)))
                .thenReturn(response);

        mockMvc.perform(post("/api/employees/{employeeId}/unavailable-slots", employeeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slot.id").value(100))
                .andExpect(jsonPath("$.slot.employeeId").value(employeeId))
                .andExpect(jsonPath("$.cancelledAppointmentIds").isEmpty());

        verify(employeeService).createUnavailableSlot(eq(employeeId), any(UnavailableSlotRequest.class), eq(100));
    }

    @Test
    void deletesUnavailableSlot() throws Exception {
        int employeeId = 10;
        int slotId = 100;

        mockMvc.perform(delete("/api/employees/{employeeId}/unavailable-slots/{slotId}", employeeId, slotId))
                .andExpect(status().isNoContent());

        verify(employeeService).deleteUnavailableSlot(employeeId, slotId);
    }
}
