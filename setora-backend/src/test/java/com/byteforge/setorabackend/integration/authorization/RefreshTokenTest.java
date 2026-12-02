
package com.byteforge.setorabackend.integration.authorization;

import com.byteforge.setorabackend.auth.dtos.RefreshTokenRequestDto;
import com.byteforge.setorabackend.integration.AbstractTest;
import com.byteforge.setorabackend.user.UserRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class RefreshTokenTest extends AbstractTest {

    private static final String REFRESH_URL = "/api/auth/refresh";

    @Test
    void shouldRefreshTokenSuccessfully() throws Exception {
        AuthenticatedUser testUser = registerAndLogin(
                "refresh-test@gmail.com",
                "1234QWErty!",
                UserRole.CLIENT
        );

        String oldRefreshToken = testUser.refreshToken();

        RefreshTokenRequestDto request =
                new RefreshTokenRequestDto(oldRefreshToken);

        String response = mockMvc.perform(post(REFRESH_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresInSeconds").isNumber())
                .andExpect(jsonPath("$.user.id").value(testUser.id()))
                .andReturn()
                .getResponse()
                .getContentAsString();

        var json = objectMapper.readTree(response);

        String newRefreshToken = json.get("refreshToken").asString();

        assertNotEquals(oldRefreshToken, newRefreshToken);
    }

    @Test
    void shouldRefreshAdminTokenSuccessfully() throws Exception {
        RefreshTokenRequestDto request =
                new RefreshTokenRequestDto(admin.refreshToken());

        mockMvc.perform(post(REFRESH_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.user.id").value(admin.id()));
    }

    @Test
    void shouldRejectRandomRefreshToken() throws Exception {
        RefreshTokenRequestDto request =
                new RefreshTokenRequestDto("this-is-not-a-valid-token");

        mockMvc.perform(post(REFRESH_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectMalformedRefreshToken() throws Exception {
        RefreshTokenRequestDto request =
                new RefreshTokenRequestDto(
                        "eyJhbGciOiJIUzI1NiJ9.invalid.signature"
                );

        mockMvc.perform(post(REFRESH_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // Missing refresh token
            """
            {}
            """,

            // Null refresh token
            """
            {
                "refreshToken": null
            }
            """,

            // Empty refresh token
            """
            {
                "refreshToken": ""
            }
            """,

            // Blank refresh token
            """
            {
                "refreshToken": "   "
            }
            """
    })
    void shouldRejectInvalidRefreshTokenRequests(String requestBody)
            throws Exception {

        mockMvc.perform(post(REFRESH_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectAccessTokenAsRefreshToken() throws Exception {
        RefreshTokenRequestDto request =
                new RefreshTokenRequestDto(client.token());

        mockMvc.perform(post(REFRESH_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectPreviouslyUsedRefreshToken() throws Exception {
        AuthenticatedUser testUser = registerAndLogin(
                "refresh-rotation-test@gmail.com",
                "1234QWErty!",
                UserRole.CLIENT
        );

        String oldRefreshToken = testUser.refreshToken();

        RefreshTokenRequestDto request =
                new RefreshTokenRequestDto(oldRefreshToken);

        // First use: succeeds and rotates the token.
        mockMvc.perform(post(REFRESH_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        // Second use of the original token: must fail.
        mockMvc.perform(post(REFRESH_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectMalformedJson() throws Exception {
        mockMvc.perform(post(REFRESH_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "refreshToken":
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectEmptyRequestBody() throws Exception {
        mockMvc.perform(post(REFRESH_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(""))
                .andExpect(status().isBadRequest());
    }
}
