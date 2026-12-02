package com.byteforge.setorabackend.integration;

import com.byteforge.setorabackend.auth.UserRole;
import com.byteforge.setorabackend.auth.dtos.RefreshTokenRequestDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class AuthorizationTest extends AbstractTest{

    private AuthenticatedUser client;
    private AuthenticatedUser admin;

    @BeforeEach
    void setUp() throws Exception {
        client = registerAndLogin("user@gmail.com","12345678", UserRole.CLIENT);
        admin = registerAndLogin(ADMIN_EMAIL, DEFAULT_PASSWORD, UserRole.ADMIN);
    }

    /**
     * testing public methods that everyone has access to
     * currently they are not implemented just test the access to them and if they return 501
     * register and login are tested already in setup
     */
    @Test
    public void shouldReturn501MethodNotImplemented() throws Exception {

        mockMvc.perform(post("/api/auth/forgot-password")).andExpect(status().isNotImplemented());
        mockMvc.perform(post("/api/auth/reset-password")).andExpect(status().isNotImplemented());

    }

    @Test
    public void testRefreshToken() throws Exception {

        String oldRefreshToken = client.refreshToken();

        RefreshTokenRequestDto request =
                new RefreshTokenRequestDto(oldRefreshToken);

        String response = mockMvc.perform(
                        post("/api/auth/refresh")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresInSeconds").isNumber())
                .andExpect(jsonPath("$.user.id").value(client.id()))
                .andReturn()
                .getResponse()
                .getContentAsString();

        // Extract the new tokens
        var json = objectMapper.readTree(response);

        String newAccessToken = json.get("accessToken").asString();
        String newRefreshToken = json.get("refreshToken").asString();

        // Verify token rotation
        assertNotEquals(oldRefreshToken, newRefreshToken);
    }



}
