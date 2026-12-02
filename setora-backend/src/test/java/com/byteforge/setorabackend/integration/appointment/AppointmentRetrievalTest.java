package com.byteforge.setorabackend.integration.appointment;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AppointmentRetrievalTest extends AbstractAppointmentTest {

    private int findAppointmentId() throws Exception {
        String response = mockMvc.perform(authed(get(URL)
                        .param("businessId", String.valueOf(businessId))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(response)
                .get(0)
                .get("id")
                .asInt();
    }

    @Test
    void shouldReturnAppointmentById() throws Exception {
        int appointmentId = findAppointmentId();

        mockMvc.perform(authed(get(URL + "/" + appointmentId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(appointmentId))
                .andExpect(jsonPath("$.businessId").value(businessId))
                .andExpect(jsonPath("$.serviceId").value(serviceId))
                .andExpect(jsonPath("$.employeeId").value(employeeId));
    }

    @Test
    void shouldReturnNotFoundWhenAppointmentDoesNotExist() throws Exception {
        mockMvc.perform(authed(get(URL + "/999999999")))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturnAppointments() throws Exception {
        mockMvc.perform(authed(get(URL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$", hasSize(1108)));
    }

    @Test
    void shouldFilterAppointmentsByBusinessId() throws Exception {
        mockMvc.perform(authed(get(URL)
                        .param("businessId", String.valueOf(businessId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(8)))
                .andExpect(jsonPath("$[0].businessId").value(businessId));
    }

    @Test
    void shouldFilterAppointmentsByClientId() throws Exception {
        mockMvc.perform(authed(get(URL)
                        .param("clientId", String.valueOf(client.id()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(8)))
                .andExpect(jsonPath("$[0].clientId").value(client.id()));
    }

    @Test
    void shouldFilterAppointmentsByServiceId() throws Exception {
        mockMvc.perform(authed(get(URL)
                        .param("serviceId", String.valueOf(serviceId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(8)))
                .andExpect(jsonPath("$[0].serviceId").value(serviceId));
    }

    @Test
    void shouldFilterAppointmentsByStatus() throws Exception {
        mockMvc.perform(authed(get(URL)
                        .param("status", "CONFIRMED")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(804)))
                .andExpect(jsonPath("$[0].status").value("CONFIRMED"));
    }

    @Test
    void shouldAcceptStatusIgnoringCaseAndWhitespace() throws Exception {
        mockMvc.perform(authed(get(URL)
                        .param("status", " confirmed ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(804)))
                .andExpect(jsonPath("$[0].status").value("CONFIRMED"));
    }

    @Test
    void shouldFilterAppointmentsByDateRange() throws Exception {
        mockMvc.perform(authed(get(URL)
                        .param("businessId", String.valueOf(businessId))
                        .param("startDate", TEST_DATE.toString())
                        .param("endDate", TEST_DATE.toString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(6)));
    }

    @Test
    void shouldCombineMultipleFilters() throws Exception {
        mockMvc.perform(authed(get(URL)
                        .param("businessId", String.valueOf(businessId))
                        .param("clientId", String.valueOf(client.id()))
                        .param("serviceId", String.valueOf(serviceId))
                        .param("status", "CONFIRMED")
                        .param("startDate", TEST_DATE.toString())
                        .param("endDate", TEST_DATE.toString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].status").value("CONFIRMED"));
    }

    @Test
    void shouldReturnEmptyListWhenNoAppointmentsMatch() throws Exception {
        mockMvc.perform(authed(get(URL)
                        .param("businessId", String.valueOf(businessId))
                        .param("startDate", "2040-01-01")
                        .param("endDate", "2040-01-02")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void shouldRejectWhenStartDateIsAfterEndDate() throws Exception {
        mockMvc.perform(authed(get(URL)
                        .param("startDate", TEST_DATE.plusDays(1).toString())
                        .param("endDate", TEST_DATE.toString())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectWhenOnlyStartDateIsProvided() throws Exception {
        mockMvc.perform(authed(get(URL)
                        .param("startDate", TEST_DATE.toString())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectWhenOnlyEndDateIsProvided() throws Exception {
        mockMvc.perform(authed(get(URL)
                        .param("endDate", TEST_DATE.toString())))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "INVALID",
            "confirmed_invalid",
            "123",
            " "
    })
    void shouldRejectInvalidStatus(String status) throws Exception {
        mockMvc.perform(authed(get(URL)
                        .param("status", status)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectInvalidDateFormat() throws Exception {
        mockMvc.perform(authed(get(URL)
                        .param("startDate", "02-12-2026")
                        .param("endDate", "03-12-2026")))
                .andExpect(status().isBadRequest());
    }
}