package com.byteforge.setorabackend.integration.appointment;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

class AppointmentModificationTest extends AbstractAppointmentTest {

    private static final String CANCEL_URL = URL + "/%d/cancel";
    private static final String UPDATE_URL = URL + "/%d";

    private int findAppointmentId(String status, LocalTime startTime) throws Exception {

        String response = mockMvc.perform(authed(
                        get(URL).param("businessId", String.valueOf(businessId)).param("status", status)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode appointments = objectMapper.readTree(response);

        for (JsonNode appointment : appointments) {
            if (LocalTime.parse(appointment.get("startTime").asString()).equals(startTime)) {
                return appointment.get("id").asInt();
            }
        }

        throw new AssertionError("Appointment not found with status " + status + " and start time " + startTime);
    }

    private int findConfirmedAppointment() throws Exception {
        return findAppointmentId("CONFIRMED", LocalTime.of(10, 0));
    }

    private int findUnavailableAppointment() throws Exception {
        return findAppointmentId("UNAVAILABLE", LocalTime.of(11, 0));
    }

    private int findCancelledAppointment() throws Exception {
        return findAppointmentId("CANCELLED", LocalTime.of(14, 0));
    }

    @Test
    void shouldCancelAppointment() throws Exception {
        int appointmentId = findAppointmentId("CONFIRMED", LocalTime.of(9, 0));

        mockMvc.perform(authed(patch(String.format(CANCEL_URL, appointmentId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(appointmentId))
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void shouldRejectCancellingAlreadyCancelledAppointment() throws Exception {
        int appointmentId = findCancelledAppointment();

        mockMvc.perform(authed(patch(String.format(CANCEL_URL, appointmentId)))).andExpect(status().isConflict());
    }

    @Test
    void shouldReturnNotFoundWhenCancellingNonexistentAppointment() throws Exception {

        mockMvc.perform(authed(patch(String.format(CANCEL_URL, 999999999)))).andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectWhenCancellingInvalidAppointments() throws Exception {

        mockMvc.perform(authed(patch(String.format(CANCEL_URL, -1)))).andExpect(status().isBadRequest());
    }

    @Test
    void shouldUpdateAppointmentClientNote() throws Exception {
        int appointmentId = findConfirmedAppointment();

        Map<String, Object> request = new LinkedHashMap<>();
        request.put("clientNote", "Updated appointment note");

        mockMvc.perform(authed(patch(String.format(UPDATE_URL, appointmentId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(appointmentId))
                .andExpect(jsonPath("$.clientNote").value("Updated appointment note"))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void shouldRejectUpdatingAppointmentWithoutAnyFields() throws Exception {
        int appointmentId = findConfirmedAppointment();

        mockMvc.perform(authed(patch(String.format(UPDATE_URL, appointmentId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectUpdatingCancelledAppointment() throws Exception {
        int appointmentId = findCancelledAppointment();

        Map<String, Object> request = new LinkedHashMap<>();
        request.put("clientNote", "Trying to update cancelled appointment");

        mockMvc.perform(authed(patch(String.format(UPDATE_URL, appointmentId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldRejectUpdatingUnavailableAppointment() throws Exception {
        int appointmentId = findUnavailableAppointment();

        Map<String, Object> request = new LinkedHashMap<>();
        request.put("clientNote", "Trying to update unavailable appointment");

        mockMvc.perform(authed(patch(String.format(UPDATE_URL, appointmentId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldReturnNotFoundWhenUpdatingNonexistentAppointment() throws Exception {

        Map<String, Object> request = new LinkedHashMap<>();
        request.put("clientNote", "Updated note");

        mockMvc.perform(authed(patch(String.format(UPDATE_URL, 999999999))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectWhenUpdatingInvalidAppointment() throws Exception {

        Map<String, Object> request = new LinkedHashMap<>();
        request.put("clientNote", "Updated note");

        mockMvc.perform(authed(patch(String.format(UPDATE_URL, -1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectInvalidEmail() throws Exception {
        int appointmentId = findUnavailableAppointment();

        Map<String, Object> request = new LinkedHashMap<>();
        request.put("email", "not-an-email");

        mockMvc.perform(authed(patch(String.format(UPDATE_URL, appointmentId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectClientNoteLongerThan1000Characters() throws Exception {
        int appointmentId = findUnavailableAppointment();

        Map<String, Object> request = new LinkedHashMap<>();
        request.put("clientNote", "a".repeat(1001));

        mockMvc.perform(authed(patch(String.format(UPDATE_URL, appointmentId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }
}
