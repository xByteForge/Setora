
package com.byteforge.setorabackend.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.byteforge.setorabackend.user.User;
import com.byteforge.setorabackend.user.UserRepository;
import com.byteforge.setorabackend.user.UserRole;
import com.byteforge.setorabackend.user.dtos.CreateUserRequestDto;
import com.byteforge.setorabackend.auth.dtos.LoginRequestDto;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import org.testcontainers.containers.PostgreSQLContainer;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class AbstractTest {

    /*
     * PostgreSQL container setup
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

    protected AuthenticatedUser client;
    protected AuthenticatedUser admin;

    /*
     * Test users are registered once per test class.
     */
    @BeforeAll
    void setUp() throws Exception {

        client = registerAndLogin(
                "user@gmail.com",
                "1234QWErty!",
                UserRole.CLIENT
        );

        admin = registerAndLogin(
                ADMIN_EMAIL,
                DEFAULT_PASSWORD,
                UserRole.ADMIN
        );
    }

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
                        "testuser",
                        email,
                        "0123456789",
                        password
                );

        String response = mockMvc.perform(
                        post("/api/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request))
                )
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

    private AuthenticatedUser login(
            String email,
            String password
    ) throws Exception {

        String request = objectMapper.writeValueAsString(
                new LoginRequestDto(email, password)
        );

        String response = mockMvc.perform(
                        post("/api/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(request)
                )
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
        return authed(request, admin.token());
    }

    protected MockHttpServletRequestBuilder authed(
            MockHttpServletRequestBuilder request,
            String token
    ) {
        return request.header("Authorization", "Bearer " + token);
    }
}
