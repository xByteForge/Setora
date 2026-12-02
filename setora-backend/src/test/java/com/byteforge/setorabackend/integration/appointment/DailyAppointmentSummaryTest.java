
package com.byteforge.setorabackend.integration.appointment;


import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.http.MediaType;


import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DailyAppointmentSummaryTest extends AbstractAppointmentTest{

    protected static final String SUMMARY_URL = URL + "/summary";


    @Test
    void shouldReturnDailySummary() throws Exception {

        mockMvc.perform(authed(get(SUMMARY_URL)
                        .param("businessId", String.valueOf(businessId))
                        .param("date", TEST_DATE.toString())))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.number").value(6))
                .andExpect(jsonPath("$.confirmed").value(2))
                .andExpect(jsonPath("$.pending").value(3))
                .andExpect(jsonPath("$.cancelled").value(1));
    }

    @Test
    void shouldReturnZeroCountsWhenThereAreNoAppointments()
            throws Exception {

        mockMvc.perform(authed(get(SUMMARY_URL)
                        .param("businessId", String.valueOf(businessId))
                        .param("date", "2099-01-01")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.confirmed").value(0))
                .andExpect(jsonPath("$.pending").value(0))
                .andExpect(jsonPath("$.cancelled").value(0));
    }

    @Test
    void shouldRequireBusinessId() throws Exception {

        mockMvc.perform(authed(get(SUMMARY_URL)
                        .param("date", TEST_DATE.toString())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRequireDate() throws Exception {

        mockMvc.perform(authed(get(SUMMARY_URL)
                        .param("businessId", String.valueOf(businessId))))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "invalid",
            "02-12-2026",
            "2026/12/02",
            "2026-13-01"
    })
    void shouldRejectInvalidDate(String date) throws Exception {

        mockMvc.perform(authed(get(SUMMARY_URL)
                        .param("businessId", String.valueOf(businessId))
                        .param("date", date)))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "abc",
            "1.5",
            "invalid"
    })
    void shouldRejectInvalidBusinessId(String id) throws Exception {

        mockMvc.perform(authed(get(SUMMARY_URL)
                        .param("businessId", id)
                        .param("date", TEST_DATE.toString())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnNotFoundForNonexistentBusiness()
            throws Exception {

        mockMvc.perform(authed(get(SUMMARY_URL)
                        .param("businessId", "2147483647")
                        .param("date", TEST_DATE.toString())))
                .andExpect(status().isNotFound());
    }
}
