package com.byteforge.setorabackend.integration.user;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.byteforge.setorabackend.integration.AbstractTest;
import com.byteforge.setorabackend.user.dtos.CreateUserRequestDto;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

class UserRetrievalTest extends AbstractTest {

    private static final String URL = "/api/users";

    private int createUser() throws Exception {
        String unique = UUID.randomUUID().toString();

        CreateUserRequestDto request = new CreateUserRequestDto(
                "Retrieval",
                "Test",
                "retrieval" + unique.substring(0, 8),
                "retrieval-" + unique + "@example.com",
                "0712345678",
                "!Password123");

        String response = mockMvc.perform(authed(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(response).path("id").asInt();
    }

    @Test
    void shouldReturnAllActiveUsers() throws Exception {
        int userId = createUser();

        mockMvc.perform(authed(get(URL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[?(@.id == " + userId + ")]").isNotEmpty());
    }

    @Test
    void shouldReturnUserById() throws Exception {
        int userId = createUser();

        mockMvc.perform(authed(get(URL + "/" + userId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId))
                .andExpect(jsonPath("$.firstName").value("Retrieval"))
                .andExpect(jsonPath("$.lastName").value("Test"))
                .andExpect(jsonPath("$.email").exists())
                .andExpect(jsonPath("$.role").value("EMPLOYEE"))
                .andExpect(jsonPath("$.isDeleted").value(false));
    }

    @Test
    void shouldReturnExistingAdminUser() throws Exception {
        mockMvc.perform(authed(get(URL + "/" + admin.id())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(admin.id()))
                .andExpect(jsonPath("$.email").value(ADMIN_EMAIL))
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void shouldRejectRetrievalOfNonexistentUser() throws Exception {
        mockMvc.perform(authed(get(URL + "/999999999"))).andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectRetrievalOfInvalidUserId() throws Exception {
        mockMvc.perform(authed(get(URL + "/-1"))).andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectRetrievalOfDeletedUser() throws Exception {
        int userId = createUser();

        mockMvc.perform(authed(delete(URL + "/" + userId))).andExpect(status().isNoContent());

        mockMvc.perform(authed(get(URL + "/" + userId))).andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectMalformedUserId() throws Exception {
        mockMvc.perform(authed(get(URL + "/abc"))).andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectRetrievalByNonAdmin() throws Exception {
        mockMvc.perform(authed(get(URL), client.token())).andExpect(status().isForbidden());
    }

    @Test
    void shouldNotIncludeDeletedUsersInUserList() throws Exception {
        int userId = createUser();

        mockMvc.perform(authed(delete(URL + "/" + userId))).andExpect(status().isNoContent());

        String response = mockMvc.perform(authed(get(URL)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode users = objectMapper.readTree(response);

        for (JsonNode user : users) {
            org.junit.jupiter.api.Assertions.assertNotEquals(
                    userId, user.path("id").asInt());
        }
    }
}
