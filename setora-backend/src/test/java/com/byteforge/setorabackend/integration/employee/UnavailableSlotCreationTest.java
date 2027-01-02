package com.byteforge.setorabackend.integration.employee;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.byteforge.setorabackend.employees.model.AvailabilityDtos.UnavailableSlotRequest;
import com.byteforge.setorabackend.employees.model.UnavailableType;
import com.byteforge.setorabackend.integration.AbstractTest;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class UnavailableSlotCreationTest extends AbstractTest {

    private static final String URL = "/api/employees";

    private String requestBody(
            UnavailableType type, String reason, String date, String dayOfWeek, String start, String end)
            throws Exception {
        return objectMapper.writeValueAsString(new UnavailableSlotRequest(
                type,
                reason,
                date == null ? null : LocalDate.parse(date),
                dayOfWeek == null ? null : DayOfWeek.valueOf(dayOfWeek),
                start == null ? null : LocalTime.parse(start),
                end == null ? null : LocalTime.parse(end)));
    }

    @Test
    void shouldCreateOneOffUnavailableSlot() throws Exception {
        String futureDate = LocalDate.now(BUSINESS_TIMEZONE).plusDays(3).toString();

        mockMvc.perform(authed(post(URL + "/" + employeeId + "/unavailable-slots")
                        .contentType(APPLICATION_JSON)
                        .content(
                                requestBody(UnavailableType.BREAK, "Lunch break", futureDate, null, "12:00", "13:00"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slot.id").isNumber())
                .andExpect(jsonPath("$.slot.employeeId").value(employeeId))
                .andExpect(jsonPath("$.slot.type").value("BREAK"))
                .andExpect(jsonPath("$.slot.reason").value("Lunch break"))
                .andExpect(jsonPath("$.slot.recurring").value(false))
                .andExpect(jsonPath("$.slot.date").value(futureDate))
                .andExpect(jsonPath("$.slot.dayOfWeek").doesNotExist())
                .andExpect(jsonPath("$.slot.start").value("12:00:00"))
                .andExpect(jsonPath("$.slot.end").value("13:00:00"))
                .andExpect(jsonPath("$.cancelledAppointmentIds").isArray());
    }

    @Test
    void shouldCreateRecurringUnavailableSlot() throws Exception {
        mockMvc.perform(authed(post(URL + "/" + employeeId + "/unavailable-slots")
                        .contentType(APPLICATION_JSON)
                        .content(requestBody(
                                UnavailableType.TIME_OFF, "Weekly time off", null, "MONDAY", "09:00", "10:00"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slot.id").isNumber())
                .andExpect(jsonPath("$.slot.employeeId").value(employeeId))
                .andExpect(jsonPath("$.slot.type").value("TIME_OFF"))
                .andExpect(jsonPath("$.slot.reason").value("Weekly time off"))
                .andExpect(jsonPath("$.slot.recurring").value(true))
                .andExpect(jsonPath("$.slot.date").doesNotExist())
                .andExpect(jsonPath("$.slot.dayOfWeek").value("MONDAY"))
                .andExpect(jsonPath("$.slot.start").value("09:00:00"))
                .andExpect(jsonPath("$.slot.end").value("10:00:00"))
                .andExpect(jsonPath("$.cancelledAppointmentIds").isArray());
    }

    @Test
    void shouldRejectCreationForNonexistentEmployee() throws Exception {
        mockMvc.perform(authed(post(URL + "/999999999/unavailable-slots")
                        .contentType(APPLICATION_JSON)
                        .content(requestBody(
                                UnavailableType.BREAK, "Lunch break", "2026-12-10", null, "12:00", "13:00"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectEmptyRequestBody() throws Exception {
        mockMvc.perform(authed(post(URL + "/" + employeeId + "/unavailable-slots")
                        .contentType(APPLICATION_JSON)
                        .content("{}")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectMissingRequestBody() throws Exception {
        mockMvc.perform(authed(
                        post(URL + "/" + employeeId + "/unavailable-slots").contentType(APPLICATION_JSON)))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"INVALID", "break", "123"})
    void shouldRejectInvalidUnavailableType(String type) throws Exception {
        String body = """
                {
                    "type": "%s",
                    "reason": "Test",
                    "date": "2026-12-10",
                    "start": "12:00",
                    "end": "13:00"
                }
                """.formatted(type);

        mockMvc.perform(authed(post(URL + "/" + employeeId + "/unavailable-slots")
                        .contentType(APPLICATION_JSON)
                        .content(body)))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"invalid", "2026/12/10", "10-12-2026", "2026-13-40"})
    void shouldRejectInvalidDate(String date) throws Exception {
        String body = """
                {
                    "type": "BREAK",
                    "reason": "Test",
                    "date": "%s",
                    "start": "12:00",
                    "end": "13:00"
                }
                """.formatted(date);

        mockMvc.perform(authed(post(URL + "/" + employeeId + "/unavailable-slots")
                        .contentType(APPLICATION_JSON)
                        .content(body)))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"invalid", "25:00", "12-30"})
    void shouldRejectInvalidStartTime(String start) throws Exception {
        String body = """
                {
                    "type": "BREAK",
                    "reason": "Test",
                    "date": "2026-12-10",
                    "start": "%s",
                    "end": "13:00"
                }
                """.formatted(start);

        mockMvc.perform(authed(post(URL + "/" + employeeId + "/unavailable-slots")
                        .contentType(APPLICATION_JSON)
                        .content(body)))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"invalid", "25:00", "12-30"})
    void shouldRejectInvalidEndTime(String end) throws Exception {
        String body = """
                {
                    "type": "BREAK",
                    "reason": "Test",
                    "date": "2026-12-10",
                    "start": "12:00",
                    "end": "%s"
                }
                """.formatted(end);

        mockMvc.perform(authed(post(URL + "/" + employeeId + "/unavailable-slots")
                        .contentType(APPLICATION_JSON)
                        .content(body)))
                .andExpect(status().isBadRequest());
    }
}
