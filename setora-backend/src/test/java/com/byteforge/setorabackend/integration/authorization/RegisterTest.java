
package com.byteforge.setorabackend.integration.authorization;

import com.byteforge.setorabackend.integration.AbstractTest;
import com.byteforge.setorabackend.user.dtos.CreateUserRequestDto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class RegisterTest extends AbstractTest {

    private static final String REGISTER_URL = "/api/auth/register";

    @Test
    void shouldRegisterSuccessfully() throws Exception {
        CreateUserRequestDto request = new CreateUserRequestDto(
                "John",
                "Doe",
                "johndoe",
                "john.doe@gmail.com",
                "0712345678",
                "Password123!"
        );

        mockMvc.perform(post(REGISTER_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.firstName").value("John"))
                .andExpect(jsonPath("$.lastName").value("Doe"))
                .andExpect(jsonPath("$.email").value("john.doe@gmail.com"));
    }

    @Test
    void shouldRegisterSuccessfullyWithoutOptionalFields() throws Exception {
        CreateUserRequestDto request = new CreateUserRequestDto(
                "Jane",
                "Doe",
                null,
                "jane.doe@gmail.com",
                null,
                "Password123!"
        );

        mockMvc.perform(post(REGISTER_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.firstName").value("Jane"))
                .andExpect(jsonPath("$.email").value("jane.doe@gmail.com"));
    }

    @Test
    void shouldNormalizeEmail() throws Exception {
        CreateUserRequestDto request = new CreateUserRequestDto(
                "John",
                "Doe",
                "johndoe",
                "  JOHN.DOE.NORMALIZE@GMAIL.COM  ",
                null,
                "Password123!"
        );

        mockMvc.perform(post(REGISTER_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email")
                        .value("john.doe.normalize@gmail.com"));
    }

    @Test
    void shouldRejectAlreadyRegisteredEmail() throws Exception {
        // This email is registered by AbstractTest.
        CreateUserRequestDto request = new CreateUserRequestDto(
                "Another",
                "User",
                "anotheruser",
                "user@gmail.com",
                null,
                "Password123!"
        );

        mockMvc.perform(post(REGISTER_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // Missing first name
            """
            {
                "lastName": "Doe",
                "email": "validation1@gmail.com",
                "password": "Password123!"
            }
            """,

            // Missing last name
            """
            {
                "firstName": "John",
                "email": "validation2@gmail.com",
                "password": "Password123!"
            }
            """,

            // Missing email
            """
            {
                "firstName": "John",
                "lastName": "Doe",
                "password": "Password123!"
            }
            """,

            // Missing password
            """
            {
                "firstName": "John",
                "lastName": "Doe",
                "email": "validation3@gmail.com"
            }
            """,

            // Blank first name
            """
            {
                "firstName": " ",
                "lastName": "Doe",
                "email": "validation4@gmail.com",
                "password": "Password123!"
            }
            """,

            // Blank password
            """
            {
                "firstName": "John",
                "lastName": "Doe",
                "email": "validation5@gmail.com",
                "password": "   "
            }
            """,

            // Invalid email
            """
            {
                "firstName": "John",
                "lastName": "Doe",
                "email": "not-an-email",
                "password": "Password123!"
            }
            """,

            // Password too short
            """
            {
                "firstName": "John",
                "lastName": "Doe",
                "email": "validation6@gmail.com",
                "password": "Pass123"
            }
            """,

            // Password too long (65 characters)
            """
            {
                "firstName": "John",
                "lastName": "Doe",
                "email": "validation7@gmail.com",
                "password": "12345678901234567890123456789012345678901234567890123456789012345"
            }
            """,

            // First name exceeds 100 characters
            """
            {
                "firstName": "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
                "lastName": "Doe",
                "email": "validation8@gmail.com",
                "password": "Password123!"
            }
            """,

            // Last name exceeds 100 characters
            """
            {
                "firstName": "John",
                "lastName": "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
                "email": "validation9@gmail.com",
                "password": "Password123!"
            }
            """,

            // Username exceeds 100 characters
            """
            {
                "firstName": "John",
                "lastName": "Doe",
                "username": "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
                "email": "validation10@gmail.com",
                "password": "Password123!"
            }
            """,

            // Phone number exceeds 30 characters
            """
            {
                "firstName": "John",
                "lastName": "Doe",
                "phoneNumber": "1234567890123456789012345678901",
                "email": "validation11@gmail.com",
                "password": "Password123!"
            }
            """
    })
    void shouldRejectInvalidRegistrationRequests(String requestBody)
            throws Exception {

        mockMvc.perform(post(REGISTER_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectEmptyRequestBody() throws Exception {
        mockMvc.perform(post(REGISTER_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectMalformedJson() throws Exception {
        mockMvc.perform(post(REGISTER_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "firstName": "John",
                                    "lastName":
                                """))
                .andExpect(status().isBadRequest());
    }
}
