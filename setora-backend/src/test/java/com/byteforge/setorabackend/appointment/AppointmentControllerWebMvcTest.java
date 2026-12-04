package com.byteforge.setorabackend.appointment;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.byteforge.setorabackend.appointment.dtos.AppointmentsTodaySummaryDto;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AppointmentController.class)
@AutoConfigureMockMvc(addFilters = false)
class AppointmentControllerWebMvcTest {

    private static final String BASE_PATH = "/api/appointments";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AppointmentService appointmentService;

    @Test
    void getDailyAppointmentSummary_validParams_returnsOkWithSummaryJson() throws Exception {
        int businessId = 42;
        LocalDate date = LocalDate.of(2026, 11, 23);
        AppointmentsTodaySummaryDto dto = new AppointmentsTodaySummaryDto(10, 6, 3, 1);

        when(appointmentService.getDailySummary(businessId, date)).thenReturn(dto);

        mockMvc.perform(get(BASE_PATH + "/summary").param("businessId", "42").param("date", "2026-11-23"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.number").value(10))
                .andExpect(jsonPath("$.confirmed").value(6))
                .andExpect(jsonPath("$.pending").value(3))
                .andExpect(jsonPath("$.cancelled").value(1));

        verify(appointmentService).getDailySummary(businessId, date);
    }

    @Test
    void getDailyAppointmentSummary_invalidDateFormat_returnsBadRequest() throws Exception {
        mockMvc.perform(get(BASE_PATH + "/summary").param("businessId", "42").param("date", "23-11-2026"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(appointmentService);
    }

    @Test
    void getDailyAppointmentSummary_missingBusinessId_returnsBadRequest() throws Exception {
        mockMvc.perform(get(BASE_PATH + "/summary").param("date", "2026-11-23")).andExpect(status().isBadRequest());

        verifyNoInteractions(appointmentService);
    }
}
