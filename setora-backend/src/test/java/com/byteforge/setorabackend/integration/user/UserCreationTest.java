package com.byteforge.setorabackend.integration.user;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.byteforge.setorabackend.integration.AbstractTest;
import com.byteforge.setorabackend.user.dtos.CreateUserRequestDto;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;

class UserCreationTest extends AbstractTest {

    private static final String URL = "/api/users";

    private CreateUserRequestDto validRequest() {
        String unique = UUID.randomUUID().toString();

        return new CreateUserRequestDto(
                "Test",
                "Employee",
                "testuser" + unique.substring(0, 8),
                "employee-" + unique + "@example.com",
                "0712345678",
                "!Password123");
    }

    @Test
    void shouldCreateUser() throws Exception {
        CreateUserRequestDto request = validRequest();

        mockMvc.perform(authed(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.firstName").value("Test"))
                .andExpect(jsonPath("$.lastName").value("Employee"))
                .andExpect(jsonPath("$.username").value(request.username()))
                .andExpect(jsonPath("$.email").value(request.email()))
                .andExpect(jsonPath("$.phoneNumber").value("0712345678"))
                .andExpect(jsonPath("$.role").value("EMPLOYEE"))
                .andExpect(jsonPath("$.isDeleted").value(false));
    }

    @Test
    void shouldUseFirstNameWhenUsernameIsMissing() throws Exception {
        CreateUserRequestDto request = new CreateUserRequestDto(
                "Default", "Username", null, "default-" + UUID.randomUUID() + "@example.com", null, "!Password123");

        mockMvc.perform(authed(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("Default"));
    }

    @Test
    void shouldNormalizeEmail() throws Exception {
        String email = "  TEST-" + UUID.randomUUID() + "@EXAMPLE.COM  ";

        CreateUserRequestDto request =
                new CreateUserRequestDto("Email", "Normalization", null, email, null, "!Password123");

        mockMvc.perform(authed(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email.trim().toLowerCase()));
    }

    @Test
    void shouldTrimUserFields() throws Exception {
        CreateUserRequestDto request = new CreateUserRequestDto(
                "  First  ",
                "  Last  ",
                "  username  ",
                "trim-" + UUID.randomUUID() + "@example.com",
                "  0712345678  ",
                "!Password123");

        mockMvc.perform(authed(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.firstName").value("First"))
                .andExpect(jsonPath("$.lastName").value("Last"))
                .andExpect(jsonPath("$.username").value("username"))
                .andExpect(jsonPath("$.phoneNumber").value("0712345678"));
    }

    @Test
    void shouldRejectDuplicateEmail() throws Exception {
        CreateUserRequestDto request =
                new CreateUserRequestDto("Duplicate", "Email", null, ADMIN_EMAIL, null, "!Password123");

        mockMvc.perform(authed(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldRejectInvalidPassword() throws Exception {
        CreateUserRequestDto request = new CreateUserRequestDto(
                "Invalid",
                "Password",
                null,
                "invalid-password-" + UUID.randomUUID() + "@example.com",
                null,
                "weakpass");

        mockMvc.perform(authed(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "   "})
    void shouldRejectBlankFirstName(String firstName) throws Exception {
        CreateUserRequestDto request = new CreateUserRequestDto(
                firstName, "Employee", null, "blank-first-" + UUID.randomUUID() + "@example.com", null, "!Password123");

        mockMvc.perform(authed(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "invalid-email"})
    void shouldRejectInvalidEmail(String email) throws Exception {
        CreateUserRequestDto request = new CreateUserRequestDto("Test", "Employee", null, email, null, "!Password123");

        mockMvc.perform(authed(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"short", "lowercase123!", "UPPERCASE123!", "NoSpecial123"})
    void shouldRejectPasswordsNotMeetingRequirements(String password) throws Exception {
        CreateUserRequestDto request = new CreateUserRequestDto(
                "Test", "Employee", null, "invalid-password-" + UUID.randomUUID() + "@example.com", null, password);

        mockMvc.perform(authed(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectMissingRequestBody() throws Exception {
        mockMvc.perform(authed(post(URL))).andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectMalformedJson() throws Exception {
        mockMvc.perform(authed(post(URL).contentType(MediaType.APPLICATION_JSON).content("{invalid-json")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectCreationByNonAdmin() throws Exception {
        CreateUserRequestDto request = validRequest();

        mockMvc.perform(authed(
                        post(URL)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request)),
                        client.token()))
                .andExpect(status().isForbidden());
    }
}
