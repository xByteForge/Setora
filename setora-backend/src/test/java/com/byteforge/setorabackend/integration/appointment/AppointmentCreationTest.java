package com.byteforge.setorabackend.integration.appointment;

import com.byteforge.setorabackend.appointment.PaymentMethod;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AppointmentCreationTest extends AbstractAppointmentTest {

    private static final String URL = "/api/appointments";
    private static final String CREATE_GHOST_URL = URL+"/ghost";

    private static final LocalDate APPOINTMENT_DATE =
            LocalDate.of(2030, 1, 15);

    private static final String START_TIME = "16:00:00";


    @Test
    void shouldCreateAppointmentForRegisteredClient() throws Exception {

        Map<String, Object> request = validNormalRequest();

        mockMvc.perform(authed(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.businessId").value(businessId))
                .andExpect(jsonPath("$.serviceId").value(serviceId))
                .andExpect(jsonPath("$.employeeId").value(employeeId))
                .andExpect(jsonPath("$.clientId").value(client.id()))
                .andExpect(jsonPath("$.date").value(APPOINTMENT_DATE.toString()))
                .andExpect(jsonPath("$.startTime").value(START_TIME))
                .andExpect(jsonPath("$.endTime").exists())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentMethod").value("PHYSICAL"))
                .andExpect(jsonPath("$.clientNote").value("Integration test appointment"));
    }

    @Test
    void shouldUseDefaultStatusAndPaymentMethod() throws Exception {

        Map<String, Object> request = validNormalRequest();

        request.remove("status");
        request.remove("paymentMethod");

        mockMvc.perform(authed(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentMethod").value("PHYSICAL"));
    }

    @Test
    void shouldCreateAppointmentForGuestClientUsingNormalEndpoint() throws Exception {

        Map<String, Object> request = validNormalRequest();

        request.remove("clientId");
        request.put("clientName", "Guest Client");
        request.put("clientEmail", "guest@example.com");
        request.put("clientPhone", "+40123456789");

        mockMvc.perform(authed(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.clientId").doesNotExist())
                .andExpect(jsonPath("$.clientName").value("Guest Client"))
                .andExpect(jsonPath("$.clientEmail").value("guest@example.com"))
                .andExpect(jsonPath("$.clientPhone").value("+40123456789"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "serviceId",
            "employeeId",
            "date",
            "startTime"
    })
    void shouldRejectNormalAppointmentWhenRequiredFieldIsMissing(String field)
            throws Exception {

        Map<String, Object> request = validNormalRequest();
        request.remove(field);

        mockMvc.perform(authed(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectNormalAppointmentWithoutClientInformation() throws Exception {

        Map<String, Object> request = validNormalRequest();

        request.remove("clientId");
        request.remove("clientName");
        request.remove("clientEmail");
        request.remove("clientPhone");

        mockMvc.perform(authed(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectNormalAppointmentWithoutClientContactInformation()
            throws Exception {

        Map<String, Object> request = validNormalRequest();

        request.remove("clientId");
        request.put("clientName", "Guest Client");

        mockMvc.perform(authed(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectNormalAppointmentForNonexistentService() throws Exception {

        Map<String, Object> request = validNormalRequest();
        request.put("serviceId", Integer.MAX_VALUE);

        mockMvc.perform(authed(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectNormalAppointmentForNonexistentEmployee() throws Exception {

        Map<String, Object> request = validNormalRequest();
        request.put("employeeId", Integer.MAX_VALUE);

        mockMvc.perform(authed(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectNormalAppointmentForNonexistentClient() throws Exception {

        Map<String, Object> request = validNormalRequest();
        request.put("clientId", Integer.MAX_VALUE);

        mockMvc.perform(authed(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectNormalAppointmentWhenBusinessDoesNotMatchService()
            throws Exception {

        Map<String, Object> request = validNormalRequest();
        request.put("businessId", Integer.MAX_VALUE);

        mockMvc.perform(authed(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }


    @Test
    void shouldCreateGuestAppointment() throws Exception {

        Map<String, Object> request = validGuestRequest();

        mockMvc.perform(authed(post(CREATE_GHOST_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.businessId").value(businessId))
                .andExpect(jsonPath("$.serviceId").value(serviceId))
                .andExpect(jsonPath("$.employeeId").value(employeeId))
                .andExpect(jsonPath("$.clientId").doesNotExist())
                .andExpect(jsonPath("$.clientName").value("Guest Client"))
                .andExpect(jsonPath("$.clientPhone").value("+40123456789"))
                .andExpect(jsonPath("$.clientEmail").value("guest@example.com"))
                .andExpect(jsonPath("$.date").value(APPOINTMENT_DATE.toString()))
                .andExpect(jsonPath("$.startTime").value(START_TIME))
                .andExpect(jsonPath("$.paymentMethod").value("PHYSICAL"))
                .andExpect(jsonPath("$.clientNote").value("Guest appointment test"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "clientName",
            "clientPhone",
            "clientEmail",
            "date",
            "startTime",
            "paymentMethod"
    })
    void shouldRejectGuestAppointmentWhenRequiredFieldIsMissing(String field)
            throws Exception {

        Map<String, Object> request = validGuestRequest();
        request.remove(field);

        mockMvc.perform(authed(post(CREATE_GHOST_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectGuestAppointmentWithBlankClientName() throws Exception {

        Map<String, Object> request = validGuestRequest();
        request.put("clientName", " ");

        mockMvc.perform(authed(post(CREATE_GHOST_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectGuestAppointmentWithBlankClientPhone() throws Exception {

        Map<String, Object> request = validGuestRequest();
        request.put("clientPhone", " ");

        mockMvc.perform(authed(post(CREATE_GHOST_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "invalid",
            "not-an-email",
            "guest@"
    })
    void shouldRejectGuestAppointmentWithInvalidEmail(String email)
            throws Exception {

        Map<String, Object> request = validGuestRequest();
        request.put("clientEmail", email);

        mockMvc.perform(authed(post(CREATE_GHOST_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectGuestAppointmentWithClientNoteLongerThan1000Characters()
            throws Exception {

        Map<String, Object> request = validGuestRequest();
        request.put("clientNote", "a".repeat(1001));

        mockMvc.perform(authed(post(CREATE_GHOST_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectGuestAppointmentForNonexistentService() throws Exception {

        Map<String, Object> request = validGuestRequest();
        request.put("serviceId", Integer.MAX_VALUE);

        mockMvc.perform(authed(post(CREATE_GHOST_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectGuestAppointmentForNonexistentEmployee() throws Exception {

        Map<String, Object> request = validGuestRequest();
        request.put("employeeId", Integer.MAX_VALUE);

        mockMvc.perform(authed(post(CREATE_GHOST_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isNotFound());
    }

    private Map<String, Object> validNormalRequest() {

        Map<String, Object> request = new LinkedHashMap<>();

        request.put("businessId", businessId);
        request.put("serviceId", serviceId);
        request.put("employeeId", employeeId);
        request.put("clientId", client.id());
        request.put("date", APPOINTMENT_DATE.toString());
        request.put("startTime", START_TIME);
        request.put("paymentMethod", PaymentMethod.PHYSICAL.name());
        request.put("status", "CONFIRMED");
        request.put("clientNote", "Integration test appointment");

        return request;
    }

    private Map<String, Object> validGuestRequest() {

        Map<String, Object> request = new LinkedHashMap<>();

        request.put("businessId", businessId);
        request.put("serviceId", serviceId);
        request.put("employeeId", employeeId);
        request.put("clientName", "Guest Client");
        request.put("clientPhone", "+40123456789");
        request.put("clientEmail", "guest@example.com");
        request.put("date", APPOINTMENT_DATE.toString());
        request.put("startTime", START_TIME);
        request.put("paymentMethod", PaymentMethod.PHYSICAL.name());
        request.put("clientNote", "Guest appointment test");

        return request;
    }
}