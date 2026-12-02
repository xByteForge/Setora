
package com.byteforge.setorabackend.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.byteforge.setorabackend.auth.User;
import com.byteforge.setorabackend.auth.UserRepository;
import com.byteforge.setorabackend.auth.UserRole;
import com.byteforge.setorabackend.auth.dtos.CreateUserRequestDto;
import com.byteforge.setorabackend.auth.dtos.LoginRequestDto;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class AbstractTest {
    /**
     * postgres container setup
     */
    private static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:17")
                    .withDatabaseName("testdb")
                    .withUsername("test")
                    .withPassword("test");

    static {
        postgres.start();
    }

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    protected static final String ADMIN_EMAIL = "admin@example.com";
    protected static final String DEFAULT_PASSWORD = "!Password123";

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected UserRepository userRepository;

    protected int adminUserId;
    protected String adminToken;
    protected String adminRefreshToken;

    protected record AuthenticatedUser(
            int id,
            String token,
            String refreshToken
    ) {}


    protected AuthenticatedUser registerAndLogin(
            String email,
            String password,
            UserRole role
    ) throws Exception {

        int id = register(email, password);
        assignRole(id, role);

        AuthenticatedUser authenticated = login(email, password);

        return new AuthenticatedUser(
                id,
                authenticated.token(),
                authenticated.refreshToken()
        );
    }

    private int register(String email, String password) throws Exception {
        CreateUserRequestDto request =
                new CreateUserRequestDto(
                        "Test",
                        "User",
                        email,
                        "0123456789",
                        password
                );

        String response = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(response).get("id").asInt();
    }

    private void assignRole(int userId, UserRole role) {
        User user = userRepository.findById(userId).orElseThrow();
        user.setRole(role);
        userRepository.save(user);
    }

    private AuthenticatedUser login(String email, String password) throws Exception {
        String request = objectMapper.writeValueAsString(
                new LoginRequestDto(email, password)
        );

        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        var json = objectMapper.readTree(response);

        String accessToken = json.get("accessToken").asString();
        String refreshToken = json.get("refreshToken").asString();

        return new AuthenticatedUser(
                0,
                accessToken,
                refreshToken
        );
    }

    protected MockHttpServletRequestBuilder authed(
            MockHttpServletRequestBuilder request
    ) {
        return authed(request, adminToken);
    }

    protected MockHttpServletRequestBuilder authed(
            MockHttpServletRequestBuilder request,
            String token
    ) {
        return request.header("Authorization", "Bearer " + token);
    }
}
