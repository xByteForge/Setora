package com.byteforge.setorabackend.integration.employee;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.byteforge.setorabackend.employees.model.AvailabilityDtos.UnavailableSlotRequest;
import com.byteforge.setorabackend.employees.model.UnavailableType;
import com.byteforge.setorabackend.integration.AbstractTest;
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;

class UnavailableSlotDeletionTest extends AbstractTest {

    private static final String URL = "/api/employees";

    private int createSlot() throws Exception {
        UnavailableSlotRequest request = new UnavailableSlotRequest(
                UnavailableType.BLOCKED,
                "Deletion test",
                LocalDate.now(BUSINESS_TIMEZONE)
                        .plusDays(30
                                + java.util.concurrent.ThreadLocalRandom.current()
                                        .nextInt(10_000)),
                null,
                LocalTime.of(14, 0),
                LocalTime.of(15, 0));

        String response = mockMvc.perform(authed(post(URL + "/" + employeeId + "/unavailable-slots")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(response).path("slot").path("id").asInt();
    }

    @Test
    void shouldDeleteUnavailableSlot() throws Exception {
        int slotId = createSlot();

        mockMvc.perform(authed(delete(URL + "/" + employeeId + "/unavailable-slots/" + slotId)))
                .andExpect(status().isNoContent());
    }

    @Test
    void shouldRejectDeletionForNonexistentEmployee() throws Exception {
        int slotId = createSlot();

        mockMvc.perform(authed(delete(URL + "/999999999/unavailable-slots/" + slotId)))
                .andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "1.5", "-1"})
    void shouldRejectDeletionForInvalidEmployeeId(String employeeId) throws Exception {
        int slotId = createSlot();

        mockMvc.perform(authed(delete(URL + "/" + employeeId + "/unavailable-slots/" + slotId)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectDeletionForNonexistentSlot() throws Exception {
        mockMvc.perform(authed(delete(URL + "/" + employeeId + "/unavailable-slots/999999999")))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectDeletingSameSlotTwice() throws Exception {
        int slotId = createSlot();

        mockMvc.perform(authed(delete(URL + "/" + employeeId + "/unavailable-slots/" + slotId)))
                .andExpect(status().isNoContent());

        mockMvc.perform(authed(delete(URL + "/" + employeeId + "/unavailable-slots/" + slotId)))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectDeletingSlotBelongingToAnotherEmployee() throws Exception {
        int slotId = createSlot();

        mockMvc.perform(authed(delete(URL + "/" + (employeeId + 1) + "/unavailable-slots/" + slotId)))
                .andExpect(status().isNotFound());
    }
}
