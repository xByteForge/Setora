
package com.byteforge.setorabackend.integration.authorization;

import com.byteforge.setorabackend.integration.AbstractTest;
import com.byteforge.setorabackend.user.UserRole;
import com.byteforge.setorabackend.user.dtos.UpdateUserRequestDto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CurrentUserTest extends AbstractTest {

    private static final String ME_URL = "/api/auth/me";

    @Test
    void shouldGetCurrentUserSuccessfully() throws Exception {
        mockMvc.perform(get(ME_URL)
                        .header("Authorization", "Bearer " + client.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(client.id()))
                .andExpect(jsonPath("$.email").value("user@gmail.com"));
    }

    @Test
    void shouldGetCurrentAdminSuccessfully() throws Exception {
        mockMvc.perform(get(ME_URL)
                        .header("Authorization", "Bearer " + admin.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(admin.id()))
                .andExpect(jsonPath("$.email").value("admin@example.com"));
    }

    @Test
    void shouldRejectGetCurrentUserWithoutAuthentication() throws Exception {
        mockMvc.perform(get(ME_URL))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldUpdateCurrentUserSuccessfully() throws Exception {
        AuthenticatedUser testUser = registerAndLogin(
                "update-success@gmail.com",
                "1234QWErty!",
                UserRole.CLIENT
        );

        UpdateUserRequestDto request = new UpdateUserRequestDto(
                "UpdatedFirstName",
                "UpdatedLastName",
                "updatedUsername",
                "updated-client@gmail.com",
                "0712345678"
        );

        mockMvc.perform(put(ME_URL)
                        .header("Authorization", "Bearer " + testUser.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(testUser.id()))
                .andExpect(jsonPath("$.firstName").value("UpdatedFirstName"))
                .andExpect(jsonPath("$.lastName").value("UpdatedLastName"))
                .andExpect(jsonPath("$.username").value("updatedUsername"))
                .andExpect(jsonPath("$.email").value("updated-client@gmail.com"))
                .andExpect(jsonPath("$.phoneNumber").value("0712345678"));
    }

    @Test
    void shouldUpdateCurrentUserWithoutPhoneNumber() throws Exception {
        AuthenticatedUser testUser = registerAndLogin(
                "update-no-phone@gmail.com",
                "1234QWErty!",
                UserRole.CLIENT
        );

        UpdateUserRequestDto request = new UpdateUserRequestDto(
                "UpdatedFirstName",
                "UpdatedLastName",
                "updatedUsername",
                "updated-no-phone@gmail.com",
                null
        );

        mockMvc.perform(put(ME_URL)
                        .header("Authorization", "Bearer " + testUser.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(testUser.id()))
                .andExpect(jsonPath("$.phoneNumber").doesNotExist());
    }

    @Test
    void shouldNormalizeEmailWhenUpdatingUser() throws Exception {
        AuthenticatedUser testUser = registerAndLogin(
                "update-normalize@gmail.com",
                "1234QWErty!",
                UserRole.CLIENT
        );

        UpdateUserRequestDto request = new UpdateUserRequestDto(
                "UpdatedFirstName",
                "UpdatedLastName",
                "updatedUsername",
                "  UPDATED-NORMALIZE@GMAIL.COM  ",
                null
        );

        mockMvc.perform(put(ME_URL)
                        .header("Authorization", "Bearer " + testUser.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(testUser.id()))
                .andExpect(jsonPath("$.email").value("updated-normalize@gmail.com"));
    }

    @Test
    void shouldRejectUpdatingCurrentUserWithoutAuthentication() throws Exception {
        UpdateUserRequestDto request = new UpdateUserRequestDto(
                "UpdatedFirstName",
                "UpdatedLastName",
                "updatedUsername",
                "updated-client@gmail.com",
                null
        );

        mockMvc.perform(put(ME_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectUpdatingUserWithAnotherUsersEmail() throws Exception {
        AuthenticatedUser testUser = registerAndLogin(
                "update-duplicate-email@gmail.com",
                "1234QWErty!",
                UserRole.CLIENT
        );

        UpdateUserRequestDto request = new UpdateUserRequestDto(
                "UpdatedFirstName",
                "UpdatedLastName",
                "updatedUsername",
                "admin@example.com",
                null
        );

        mockMvc.perform(put(ME_URL)
                        .header("Authorization", "Bearer " + testUser.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            """
            {"lastName":"Last","username":"user","email":"user@gmail.com"}
            """,
            """
            {"firstName":"First","username":"user","email":"user@gmail.com"}
            """,
            """
            {"firstName":"First","lastName":"Last","email":"user@gmail.com"}
            """,
            """
            {"firstName":"First","lastName":"Last","username":"user"}
            """,
            """
            {"firstName":"","lastName":"Last","username":"user","email":"user@gmail.com"}
            """,
            """
            {"firstName":"First","lastName":" ","username":"user","email":"user@gmail.com"}
            """,
            """
            {"firstName":"First","lastName":"Last","username":"","email":"user@gmail.com"}
            """,
            """
            {"firstName":"First","lastName":"Last","username":"user","email":""}
            """,
            """
            {"firstName":"First","lastName":"Last","username":"user","email":"invalid-email"}
            """,
            """
            {"firstName":"First","lastName":"Last","username":"user","email":"user@gmail.com","phoneNumber":"1234567890123456789012345678901"}
            """,
            """
            {"firstName":"AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA","lastName":"Last","username":"user","email":"user@gmail.com"}
            """,
            """
            {"firstName":"First","lastName":"BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB","username":"user","email":"user@gmail.com"}
            """,
            """
            {"firstName":"First","lastName":"Last","username":"CCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCC","email":"user@gmail.com"}
            """
    })
    void shouldRejectInvalidUpdateRequests(String requestBody) throws Exception {
        AuthenticatedUser testUser = registerAndLogin(
                "update-invalid-" + java.util.UUID.randomUUID() + "@gmail.com",
                "1234QWErty!",
                UserRole.CLIENT
        );

        mockMvc.perform(put(ME_URL)
                        .header("Authorization", "Bearer " + testUser.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectUpdatingUserWithMalformedJson() throws Exception {
        AuthenticatedUser testUser = registerAndLogin(
                "update-malformed@gmail.com",
                "1234QWErty!",
                UserRole.CLIENT
        );

        mockMvc.perform(put(ME_URL)
                        .header("Authorization", "Bearer " + testUser.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid json}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectUpdatingUserWithEmptyBody() throws Exception {
        AuthenticatedUser testUser = registerAndLogin(
                "update-empty@gmail.com",
                "1234QWErty!",
                UserRole.CLIENT
        );

        mockMvc.perform(put(ME_URL)
                        .header("Authorization", "Bearer " + testUser.token())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }
}
