package com.byteforge.setorabackend.integration.serviceItem;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.byteforge.setorabackend.integration.AbstractTest;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ServiceItemRetrievalTest extends AbstractTest {

    private static final String URL = "/api/services";

    private int emptyBusinessId;

    @BeforeAll
    void setUpEmptyBusinessFixture() {
        emptyBusinessId = createBusinessWithoutRelations();
    }

    @Test
    void shouldReturnServicesForBusiness() throws Exception {
        mockMvc.perform(authed(get(URL).param("businessId", String.valueOf(businessId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isNotEmpty())
                .andExpect(jsonPath("$[0].id").value(serviceId))
                .andExpect(jsonPath("$[0].businessId").value(businessId))
                .andExpect(jsonPath("$[0].name").value("Test Service"))
                .andExpect(jsonPath("$[0].description").value("Service used for integration tests"))
                .andExpect(jsonPath("$[0].price").value(25.00))
                .andExpect(jsonPath("$[0].durationMinutes").value(30))
                .andExpect(jsonPath("$[0].active").value(true))
                .andExpect(jsonPath("$[0].paymentMethod").value("PHYSICAL"));
    }

    @Test
    void shouldReturnEmptyListWhenBusinessHasNoServices() throws Exception {
        mockMvc.perform(authed(get(URL).param("businessId", String.valueOf(emptyBusinessId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void shouldReturnEmptyListForNonexistentBusiness() throws Exception {
        mockMvc.perform(authed(get(URL).param("businessId", "999999999")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void shouldRejectRequestWhenBusinessIdIsMalformed() throws Exception {
        String[] invalidBusinessIds = {"abc", "invalid", "1.5", "-1"};

        for (String invalidBusinessId : invalidBusinessIds) {
            mockMvc.perform(authed(get(URL).param("businessId", invalidBusinessId)))
                    .andExpect(status().isBadRequest());
        }
    }
}
