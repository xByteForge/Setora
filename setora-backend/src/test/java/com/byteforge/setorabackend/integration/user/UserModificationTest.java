package com.byteforge.setorabackend.integration.user;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.byteforge.setorabackend.integration.AbstractTest;
import com.byteforge.setorabackend.user.dtos.CreateUserRequestDto;
import com.byteforge.setorabackend.user.dtos.UpdateUserRequestDto;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;

class UserModificationTest extends AbstractTest {

    private static final String URL = "/api/users";

    private int createUser() throws Exception {
        String unique = UUID.randomUUID().toString();

        CreateUserRequestDto request = new CreateUserRequestDto(
                "Original",
                "Name",
                "original" + unique.substring(0, 8),
                "original-" + unique + "@example.com",
                "0711111111",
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

    private UpdateUserRequestDto validUpdate() {
        String unique = UUID.randomUUID().toString();

        return new UpdateUserRequestDto(
                "Updated",
                "Employee",
                "updated" + unique.substring(0, 8),
                "updated-" + unique + "@example.com",
                "0722222222");
    }

    @Test
    void shouldUpdateUser() throws Exception {
        int userId = createUser();
        UpdateUserRequestDto request = validUpdate();

        mockMvc.perform(authed(put(URL + "/" + userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId))
                .andExpect(jsonPath("$.firstName").value("Updated"))
                .andExpect(jsonPath("$.lastName").value("Employee"))
                .andExpect(jsonPath("$.username").value(request.username()))
                .andExpect(jsonPath("$.email").value(request.email()))
                .andExpect(jsonPath("$.phoneNumber").value("0722222222"))
                .andExpect(jsonPath("$.role").value("EMPLOYEE"))
                .andExpect(jsonPath("$.isDeleted").value(false));
    }

    @Test
    void shouldTrimUpdatedFieldsAndNormalizeEmail() throws Exception {
        int userId = createUser();

        UpdateUserRequestDto request = new UpdateUserRequestDto(
                "  Updated  ",
                "  Employee  ",
                "  updateduser  ",
                "  UPDATED-" + UUID.randomUUID() + "@EXAMPLE.COM  ",
                "  0722222222  ");

        mockMvc.perform(authed(put(URL + "/" + userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Updated"))
                .andExpect(jsonPath("$.lastName").value("Employee"))
                .andExpect(jsonPath("$.username").value("updateduser"))
                .andExpect(jsonPath("$.email").value(request.email().trim().toLowerCase()))
                .andExpect(jsonPath("$.phoneNumber").value("0722222222"));
    }

    @Test
    void shouldAllowNullPhoneNumber() throws Exception {
        int userId = createUser();

        UpdateUserRequestDto request = new UpdateUserRequestDto(
                "Updated", "Employee", "updateduser", "updated-" + UUID.randomUUID() + "@example.com", null);

        mockMvc.perform(authed(put(URL + "/" + userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phoneNumber").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void shouldAcceptMaximumLengthFields() throws Exception {
        int userId = createUser();

        UpdateUserRequestDto request = new UpdateUserRequestDto(
                "A".repeat(100), "B".repeat(100), "c".repeat(100), "a".repeat(243) + "@example.com", "1".repeat(30));

        mockMvc.perform(authed(put(URL + "/" + userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isOk());
    }

    @Test
    void shouldRejectUpdateForNonexistentUser() throws Exception {
        UpdateUserRequestDto request = validUpdate();

        mockMvc.perform(authed(put(URL + "/999999999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectUpdateForInvalidUserId() throws Exception {
        UpdateUserRequestDto request = validUpdate();

        mockMvc.perform(authed(put(URL + "/-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectUpdateForDeletedUser() throws Exception {
        int userId = createUser();

        mockMvc.perform(authed(delete(URL + "/" + userId))).andExpect(status().isNoContent());

        UpdateUserRequestDto request = validUpdate();

        mockMvc.perform(authed(put(URL + "/" + userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectUpdateWithDuplicateEmail() throws Exception {
        int userId = createUser();

        UpdateUserRequestDto request =
                new UpdateUserRequestDto("Updated", "Employee", "updateduser", ADMIN_EMAIL, null);

        mockMvc.perform(authed(put(URL + "/" + userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isConflict());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "   "})
    void shouldRejectBlankFirstName(String firstName) throws Exception {
        int userId = createUser();

        UpdateUserRequestDto request = new UpdateUserRequestDto(
                firstName, "Employee", "updateduser", "updated-" + UUID.randomUUID() + "@example.com", null);

        mockMvc.perform(authed(put(URL + "/" + userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectTooLongFirstName() throws Exception {
        int userId = createUser();

        UpdateUserRequestDto request = new UpdateUserRequestDto(
                "A".repeat(101), "Employee", "updateduser", "updated-" + UUID.randomUUID() + "@example.com", null);

        mockMvc.perform(authed(put(URL + "/" + userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "   "})
    void shouldRejectBlankLastName(String lastName) throws Exception {
        int userId = createUser();

        UpdateUserRequestDto request = new UpdateUserRequestDto(
                "Updated", lastName, "updateduser", "updated-" + UUID.randomUUID() + "@example.com", null);

        mockMvc.perform(authed(put(URL + "/" + userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectTooLongLastName() throws Exception {
        int userId = createUser();

        UpdateUserRequestDto request = new UpdateUserRequestDto(
                "Updated", "A".repeat(101), "updateduser", "updated-" + UUID.randomUUID() + "@example.com", null);

        mockMvc.perform(authed(put(URL + "/" + userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "   "})
    void shouldRejectBlankUsername(String username) throws Exception {
        int userId = createUser();

        UpdateUserRequestDto request = new UpdateUserRequestDto(
                "Updated", "Employee", username, "updated-" + UUID.randomUUID() + "@example.com", null);

        mockMvc.perform(authed(put(URL + "/" + userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectTooLongUsername() throws Exception {
        int userId = createUser();

        UpdateUserRequestDto request = new UpdateUserRequestDto(
                "Updated", "Employee", "a".repeat(101), "updated-" + UUID.randomUUID() + "@example.com", null);

        mockMvc.perform(authed(put(URL + "/" + userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "invalid-email", "missing@", "@example.com", "user@.com"})
    void shouldRejectInvalidEmail(String email) throws Exception {
        int userId = createUser();

        UpdateUserRequestDto request = new UpdateUserRequestDto("Updated", "Employee", "updateduser", email, null);

        mockMvc.perform(authed(put(URL + "/" + userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectTooLongEmail() throws Exception {
        int userId = createUser();

        UpdateUserRequestDto request =
                new UpdateUserRequestDto("Updated", "Employee", "updateduser", "a".repeat(244) + "@example.com", null);

        mockMvc.perform(authed(put(URL + "/" + userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectTooLongPhoneNumber() throws Exception {
        int userId = createUser();

        UpdateUserRequestDto request = new UpdateUserRequestDto(
                "Updated", "Employee", "updateduser", "updated-" + UUID.randomUUID() + "@example.com", "1".repeat(31));

        mockMvc.perform(authed(put(URL + "/" + userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectUpdateWithMissingRequestBody() throws Exception {
        int userId = createUser();

        mockMvc.perform(authed(put(URL + "/" + userId))).andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectMalformedUserId() throws Exception {
        UpdateUserRequestDto request = validUpdate();

        mockMvc.perform(authed(put(URL + "/abc")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectUpdateByNonAdmin() throws Exception {
        int userId = createUser();
        UpdateUserRequestDto request = validUpdate();

        mockMvc.perform(authed(
                        put(URL + "/" + userId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request)),
                        client.token()))
                .andExpect(status().isForbidden());
    }
}
