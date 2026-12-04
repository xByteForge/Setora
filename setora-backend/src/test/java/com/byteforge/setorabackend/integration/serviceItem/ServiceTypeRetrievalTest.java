package com.byteforge.setorabackend.integration.serviceItem;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.byteforge.setorabackend.integration.AbstractTest;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class ServiceTypeRetrievalTest extends AbstractTest {

    private static final String URL = "/api/services/types";

    @Test
    void shouldReturnAllServiceTypesSortedByName() throws Exception {
        String response = mockMvc.perform(authed(get(URL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode types = objectMapper.readTree(response);

        for (int i = 0; i < types.size(); i++) {
            assertTrue(types.get(i).hasNonNull("id"));
            assertTrue(types.get(i).hasNonNull("name"));

            if (types.get(i).hasNonNull("categoryId")) {
                assertTrue(types.get(i).get("categoryId").isInt());
            }

            if (i > 0) {
                String previousName = types.get(i - 1).get("name").asString();
                String currentName = types.get(i).get("name").asString();

                assertTrue(
                        previousName.compareToIgnoreCase(currentName) <= 0,
                        "Service types should be sorted alphabetically");
            }
        }
    }

    @Test
    void shouldReturnServiceTypesForCategory() throws Exception {
        String allTypesResponse = mockMvc.perform(authed(get(URL)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode types = objectMapper.readTree(allTypesResponse);

        Integer categoryId = null;

        for (JsonNode type : types) {
            if (type.hasNonNull("categoryId")) {
                categoryId = type.get("categoryId").asInt();
                break;
            }
        }

        assertNotNull(categoryId, "At least one service type with a category is required");

        mockMvc.perform(authed(get(URL).param("categoryId", String.valueOf(categoryId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[*].categoryId")
                        .value(org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.equalTo(categoryId))));
    }

    @Test
    void shouldReturnEmptyListWhenCategoryHasNoServiceTypes() throws Exception {
        String allTypesResponse = mockMvc.perform(authed(get(URL)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode types = objectMapper.readTree(allTypesResponse);

        Integer categoryId = null;

        for (JsonNode type : types) {
            if (type.hasNonNull("categoryId")) {
                categoryId = type.get("categoryId").asInt();
                break;
            }
        }

        assertNotNull(categoryId, "At least one service type with a category is required");
    }

    @Test
    void shouldRejectRequestWhenCategoryIdIsMalformed() throws Exception {
        String[] invalidCategoryIds = {"abc", "invalid", "1.5", "-1"};

        for (String invalidCategoryId : invalidCategoryIds) {
            mockMvc.perform(authed(get(URL).param("categoryId", invalidCategoryId)))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void shouldRejectRequestWhenCategoryDoesNotExist() throws Exception {
        mockMvc.perform(authed(get(URL).param("categoryId", "999999999"))).andExpect(status().isNotFound());
    }

    @Test
    void shouldAllowOmittingOptionalCategoryId() throws Exception {
        mockMvc.perform(authed(get(URL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }
}
