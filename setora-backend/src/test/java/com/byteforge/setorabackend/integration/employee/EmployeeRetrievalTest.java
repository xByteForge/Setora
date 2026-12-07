package com.byteforge.setorabackend.integration.employee;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.byteforge.setorabackend.integration.AbstractTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class EmployeeRetrievalTest extends AbstractTest {

    private static final String URL = "/api/employees";

    @Test
    void shouldReturnEmployeesByBusinessId() throws Exception {
        mockMvc.perform(authed(get(URL).param("businessId", String.valueOf(businessId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(employeeId));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "1.5", "-1"})
    void shouldRejectInvalidBusinessId(String id) throws Exception {
        mockMvc.perform(authed(get(URL).param("businessId", id))).andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnEmptyEmployeesForNonexistentBusiness() throws Exception {
        mockMvc.perform(authed(get(URL).param("businessId", "999999999")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void shouldReturnWorkingHours() throws Exception {
        mockMvc.perform(authed(get(URL + "/" + employeeId + "/working-hours")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isMap());
    }

    @ParameterizedTest
    @ValueSource(strings = {"asd", "1.5", "-1"})
    void shouldRejectInvalidEmployeeId(String employeeId) throws Exception {
        mockMvc.perform(authed(get(URL + "/" + employeeId + "/working-hours"))).andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnNotFoundForNonexistentEmployeeWorkingHours() throws Exception {
        mockMvc.perform(authed(get(URL + "/999999999/working-hours"))).andExpect(status().isNotFound());
    }

    @Test
    void shouldReturnUnavailableSlotsForDate() throws Exception {
        mockMvc.perform(authed(
                        get(URL + "/" + employeeId + "/unavailable-slots").param("date", TEST_DATE.toString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isMap());
    }

    @ParameterizedTest
    @ValueSource(strings = {"asd", "1.5", "-1"})
    void shouldRejectInvalidEmployeeIdForUnavailableSlots(String employeeId) throws Exception {
        mockMvc.perform(authed(
                        get(URL + "/" + employeeId + "/unavailable-slots").param("date", TEST_DATE.toString())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnUnavailableSlotsForDateRange() throws Exception {
        mockMvc.perform(authed(get(URL + "/" + employeeId + "/unavailable-slots")
                        .param("from", TEST_DATE.toString())
                        .param("to", TEST_DATE.plusDays(6).toString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isMap());
    }

    @Test
    void shouldReturnNotFoundForNonexistentEmployeeUnavailableSlots() throws Exception {
        mockMvc.perform(authed(get(URL + "/999999999/unavailable-slots").param("date", TEST_DATE.toString())))
                .andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"invalid", "2026/12/02", "02-12-2026", "2026-13-40"})
    void shouldRejectInvalidDate(String date) throws Exception {
        mockMvc.perform(authed(
                        get(URL + "/" + employeeId + "/unavailable-slots").param("date", date)))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"invalid", "2026/12/02", "02-12-2026", "2026-13-40"})
    void shouldRejectInvalidFromDate(String from) throws Exception {
        mockMvc.perform(authed(get(URL + "/" + employeeId + "/unavailable-slots")
                        .param("from", from)
                        .param("to", TEST_DATE.plusDays(6).toString())))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"invalid", "2026/12/02", "02-12-2026", "2026-13-40"})
    void shouldRejectInvalidToDate(String to) throws Exception {
        mockMvc.perform(authed(get(URL + "/" + employeeId + "/unavailable-slots")
                        .param("from", TEST_DATE.toString())
                        .param("to", to)))
                .andExpect(status().isBadRequest());
    }
}
