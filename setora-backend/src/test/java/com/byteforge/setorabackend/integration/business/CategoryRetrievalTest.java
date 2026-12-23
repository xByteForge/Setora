package com.byteforge.setorabackend.integration.business;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.byteforge.setorabackend.integration.AbstractTest;
import org.junit.jupiter.api.Test;

class CategoryRetrievalTest extends AbstractTest {

    private static final String URL = "/api/businesses/categories";

    @Test
    void shouldReturnAllCategories() throws Exception {
        mockMvc.perform(authed(get(URL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }
}
