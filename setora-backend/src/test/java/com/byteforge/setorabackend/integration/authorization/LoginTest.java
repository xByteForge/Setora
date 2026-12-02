
package com.byteforge.setorabackend.integration.authorization;

import com.byteforge.setorabackend.auth.dtos.LoginRequestDto;
import com.byteforge.setorabackend.integration.AbstractTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class LoginTest extends AbstractTest {

    private static final String LOGIN_URL = "/api/auth/login";

    @Test
    void shouldLoginSuccessfully() throws Exception {
        LoginRequestDto request = new LoginRequestDto(
                "user@gmail.com",
                "1234QWErty!"
        );

        mockMvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresInSeconds").isNumber())
                .andExpect(jsonPath("$.user.id").value(client.id()));
    }

    @Test
    void shouldLoginAdminSuccessfully() throws Exception {
        LoginRequestDto request = new LoginRequestDto(
                ADMIN_EMAIL,
                DEFAULT_PASSWORD
        );

        mockMvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.user.id").value(admin.id()));
    }

    @Test
    void shouldRejectIncorrectPassword() throws Exception {
        LoginRequestDto request = new LoginRequestDto(
                "user@gmail.com",
                "WrongPassword123!"
        );

        mockMvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectUnknownEmail() throws Exception {
        LoginRequestDto request = new LoginRequestDto(
                "unknown@gmail.com",
                "1234QWErty!"
        );

        mockMvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // Missing email
            """
            {
                "password": "1234QWErty!"
            }
            """,

            // Missing password
            """
            {
                "email": "user@gmail.com"
            }
            """,

            // Empty email
            """
            {
                "email": "",
                "password": "1234QWErty!"
            }
            """,

            // Blank email
            """
            {
                "email": "   ",
                "password": "1234QWErty!"
            }
            """,

            // Invalid email format
            """
            {
                "email": "not-an-email",
                "password": "1234QWErty!"
            }
            """,

            // Empty password
            """
            {
                "email": "user@gmail.com",
                "password": ""
            }
            """,

            // Blank password
            """
            {
                "email": "user@gmail.com",
                "password": "   "
            }
            """
    })
    void shouldRejectInvalidLoginRequests(String requestBody)
            throws Exception {

        mockMvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectMalformedJson() throws Exception {
        mockMvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "email": "user@gmail.com",
                                    "password":
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectEmptyRequestBody() throws Exception {
        mockMvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(""))
                .andExpect(status().isBadRequest());
    }
}
