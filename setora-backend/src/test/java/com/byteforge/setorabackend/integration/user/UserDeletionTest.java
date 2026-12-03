package com.byteforge.setorabackend.integration.user;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.byteforge.setorabackend.integration.AbstractTest;
import com.byteforge.setorabackend.user.dtos.CreateUserRequestDto;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class UserDeletionTest extends AbstractTest {

    private static final String URL = "/api/users";

    private int createUser() throws Exception {
        String unique = UUID.randomUUID().toString();

        CreateUserRequestDto request = new CreateUserRequestDto(
                "Deletion",
                "Test",
                "deletion" + unique.substring(0, 8),
                "deletion-" + unique + "@example.com",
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
    void shouldDeleteUser() throws Exception {
        int userId = createUser();

        mockMvc.perform(authed(delete(URL + "/" + userId))).andExpect(status().isNoContent());

        mockMvc.perform(authed(get(URL + "/" + userId))).andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectDeletionOfNonexistentUser() throws Exception {
        mockMvc.perform(authed(delete(URL + "/999999999"))).andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectDeletionOfInvalidUserId() throws Exception {
        mockMvc.perform(authed(delete(URL + "/-1"))).andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectDeletionOfAlreadyDeletedUser() throws Exception {
        int userId = createUser();

        mockMvc.perform(authed(delete(URL + "/" + userId))).andExpect(status().isNoContent());

        mockMvc.perform(authed(delete(URL + "/" + userId))).andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectDeletionOfMalformedUserId() throws Exception {
        mockMvc.perform(authed(delete(URL + "/abc"))).andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectDeletionByNonAdmin() throws Exception {
        int userId = createUser();

        mockMvc.perform(authed(delete(URL + "/" + userId), client.token())).andExpect(status().isForbidden());

        mockMvc.perform(authed(get(URL + "/" + userId))).andExpect(status().isOk());
    }
}
