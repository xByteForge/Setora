
package com.byteforge.setorabackend.integration.authorization;

import com.byteforge.setorabackend.auth.dtos.RefreshTokenRequestDto;
import com.byteforge.setorabackend.integration.AbstractTest;
import com.byteforge.setorabackend.user.UserRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LogoutTest extends AbstractTest {

    private static final String LOGOUT_URL = "/api/auth/logout";

    @Test
    void shouldLogoutSuccessfully() throws Exception {
        AuthenticatedUser testUser = registerAndLogin(
                "logout-test@gmail.com",
                "1234QWErty!",
                UserRole.CLIENT
        );

        String requestBody = objectMapper.writeValueAsString(
                new RefreshTokenRequestDto(testUser.refreshToken())
        );

        mockMvc.perform(post(LOGOUT_URL)
                        .header("Authorization", "Bearer " + testUser.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isNoContent());

        // The same refresh token should no longer be usable.
        String refreshRequestBody = objectMapper.writeValueAsString(
                new RefreshTokenRequestDto(testUser.refreshToken())
        );

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshRequestBody))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldLogoutAdminSuccessfully() throws Exception {
        String requestBody = objectMapper.writeValueAsString(
                new RefreshTokenRequestDto(admin.refreshToken())
        );

        mockMvc.perform(post(LOGOUT_URL)
                        .header("Authorization", "Bearer " + admin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isNoContent());
    }

    @Test
    void shouldRejectLogoutWithInvalidRefreshToken() throws Exception {
        String requestBody = objectMapper.writeValueAsString(
                new RefreshTokenRequestDto("invalid-refresh-token")
        );

        mockMvc.perform(post(LOGOUT_URL)
                        .header("Authorization", "Bearer " + client.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectLogoutWithAnotherUsersRefreshToken() throws Exception {
        AuthenticatedUser anotherUser = registerAndLogin(
                "logout-another-user@gmail.com",
                "1234QWErty!",
                UserRole.CLIENT
        );

        String requestBody = objectMapper.writeValueAsString(
                new RefreshTokenRequestDto(anotherUser.refreshToken())
        );

        mockMvc.perform(post(LOGOUT_URL)
                        .header("Authorization", "Bearer " + client.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            """
            {}
            """,
            """
            {"refreshToken": null}
            """,
            """
            {"refreshToken": ""}
            """,
            """
            {"refreshToken": " "}
            """
    })
    void shouldRejectInvalidLogoutRequests(String requestBody) throws Exception {
        mockMvc.perform(post(LOGOUT_URL)
                        .header("Authorization", "Bearer " + client.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectLogoutWithMalformedJson() throws Exception {
        mockMvc.perform(post(LOGOUT_URL)
                        .header("Authorization", "Bearer " + client.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid json}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectLogoutWithEmptyBody() throws Exception {
        mockMvc.perform(post(LOGOUT_URL)
                        .header("Authorization", "Bearer " + client.token())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectLogoutWithoutAuthentication() throws Exception {
        String requestBody = objectMapper.writeValueAsString(
                new RefreshTokenRequestDto(client.refreshToken())
        );

        mockMvc.perform(post(LOGOUT_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isUnauthorized());
    }
}
