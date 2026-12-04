package com.byteforge.setorabackend.integration.schedule;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.byteforge.setorabackend.integration.AbstractTest;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ScheduleRetrievalTest extends AbstractTest {

    private static final String URL = "/api/businesses";

    private int emptyBusinessId;

    @BeforeAll
    void setUpEmptyBusinessFixture() {
        emptyBusinessId = createBusinessWithoutRelations();
    }

    @Test
    void shouldReturnBusinessSchedules() throws Exception {
        mockMvc.perform(authed(get(URL + "/" + businessId + "/schedules")
                        .param("startDate", "2026-12-02T00:00:00Z")
                        .param("endDate", "2026-12-04T00:00:00Z")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void shouldReturnEmptyListWhenBusinessHasNoWorkSchedules() throws Exception {
        mockMvc.perform(authed(get(URL + "/" + emptyBusinessId + "/schedules")
                        .param("startDate", "2026-12-02T00:00:00Z")
                        .param("endDate", "2026-12-04T00:00:00Z")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void shouldRejectSchedulesForNonexistentBusiness() throws Exception {
        mockMvc.perform(authed(get(URL + "/999999999/schedules")
                        .param("startDate", "2026-12-02T00:00:00Z")
                        .param("endDate", "2026-12-04T00:00:00Z")))
                .andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "1.5", "-1"})
    void shouldRejectSchedulesForInvalidBusinessId(String businessId) throws Exception {
        mockMvc.perform(authed(get(URL + "/" + businessId + "/schedules")
                        .param("startDate", "2026-12-02T00:00:00Z")
                        .param("endDate", "2026-12-04T00:00:00Z")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectRequestWhenStartDateIsMissing() throws Exception {
        mockMvc.perform(authed(get(URL + "/" + businessId + "/schedules").param("endDate", "2026-12-04T00:00:00Z")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectRequestWhenEndDateIsMissing() throws Exception {
        mockMvc.perform(authed(get(URL + "/" + businessId + "/schedules").param("startDate", "2026-12-02T00:00:00Z")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectRequestWhenBothDatesAreMissing() throws Exception {
        mockMvc.perform(authed(get(URL + "/" + businessId + "/schedules"))).andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectRequestWhenStartDateIsMalformed() throws Exception {
        mockMvc.perform(authed(get(URL + "/" + businessId + "/schedules")
                        .param("startDate", "not-a-date")
                        .param("endDate", "2026-12-04T00:00:00Z")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectRequestWhenEndDateIsMalformed() throws Exception {
        mockMvc.perform(authed(get(URL + "/" + businessId + "/schedules")
                        .param("startDate", "2026-12-02T00:00:00Z")
                        .param("endDate", "not-a-date")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectRequestWhenStartDateIsAfterEndDate() throws Exception {
        mockMvc.perform(authed(get(URL + "/" + businessId + "/schedules")
                        .param("startDate", "2026-12-04T00:00:00Z")
                        .param("endDate", "2026-12-02T00:00:00Z")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectRequestWhenStartDateEqualsEndDate() throws Exception {
        mockMvc.perform(authed(get(URL + "/" + businessId + "/schedules")
                        .param("startDate", "2026-12-02T00:00:00Z")
                        .param("endDate", "2026-12-02T00:00:00Z")))
                .andExpect(status().isBadRequest());
    }
}
