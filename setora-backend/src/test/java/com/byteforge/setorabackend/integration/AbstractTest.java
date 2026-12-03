package com.byteforge.setorabackend.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.byteforge.setorabackend.appointment.Appointment;
import com.byteforge.setorabackend.appointment.AppointmentStatus;
import com.byteforge.setorabackend.appointment.PaymentMethod;
import com.byteforge.setorabackend.auth.dtos.LoginRequestDto;
import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.common.DateTimeInterval;
import com.byteforge.setorabackend.employees.model.Employee;
import com.byteforge.setorabackend.serviceItem.ServiceItem;
import com.byteforge.setorabackend.user.User;
import com.byteforge.setorabackend.user.UserRepository;
import com.byteforge.setorabackend.user.UserRole;
import com.byteforge.setorabackend.user.dtos.CreateUserRequestDto;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Objects;
import java.util.UUID;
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
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class AbstractTest {

    private static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17")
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

    protected static final LocalDate TEST_DATE = LocalDate.of(2026, 12, 2);

    protected static final ZoneId BUSINESS_TIMEZONE = ZoneId.of("Europe/Bucharest");

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected UserRepository userRepository;

    @PersistenceContext
    protected EntityManager entityManager;

    @Autowired
    protected PlatformTransactionManager transactionManager;

    protected AuthenticatedUser client;
    protected AuthenticatedUser admin;

    protected int businessId;
    protected int serviceId;
    protected int employeeId;

    @BeforeAll
    void setUp() throws Exception {

        client = registerAndLogin("user@gmail.com", "1234QWErty!", UserRole.CLIENT);

        admin = registerAndLogin(ADMIN_EMAIL, DEFAULT_PASSWORD, UserRole.ADMIN);

        setUpBusinessFixtures();
    }

    protected void setUpBusinessFixtures() {

        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        Objects.requireNonNull(
                transaction.execute(status -> {
                    User owner = entityManager.find(User.class, admin.id());

                    String uniqueId = UUID.randomUUID().toString();

                    Business business = new Business();
                    business.setOwner(owner);
                    business.setName("Test Business");
                    business.setSlug("test-business-" + uniqueId);
                    business.setEmail("business-" + uniqueId + "@example.com");
                    business.setTimezone(BUSINESS_TIMEZONE);

                    entityManager.persist(business);
                    entityManager.flush();

                    businessId = business.getId();

                    ServiceItem service = new ServiceItem();
                    service.setBusiness(business);
                    service.setName("Test Service");
                    service.setDescription("Service used for integration tests");
                    service.setPrice(new BigDecimal("25.00"));
                    service.setDurationMinutes(30);
                    service.setActive(true);
                    service.setPaymentMethod(PaymentMethod.PHYSICAL);

                    entityManager.persist(service);
                    entityManager.flush();

                    serviceId = service.getId();

                    Employee employee = new Employee();
                    employee.setBusiness(business);
                    employee.setUser(owner);
                    employee.setActive(true);
                    employee.setEmploymentRole("TEST EMPLOYEE");

                    entityManager.persist(employee);
                    entityManager.flush();

                    employeeId = employee.getId();

                    return business.getId();
                }),
                "Failed to create shared integration test fixtures");
    }

    protected void createAppointment(AppointmentStatus status, LocalDate date, LocalTime time) {

        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        transaction.executeWithoutResult(transactionStatus -> {
            Employee employee = entityManager.find(Employee.class, employeeId);
            ServiceItem service = entityManager.find(ServiceItem.class, serviceId);
            User appointmentClient = entityManager.find(User.class, client.id());

            Instant start = date.atTime(time).atZone(BUSINESS_TIMEZONE).toInstant();

            Instant end = start.plusSeconds(30 * 60L);

            Appointment appointment = new Appointment();

            appointment.setEmployee(employee);
            appointment.setServiceItem(service);
            appointment.setClient(appointmentClient);
            appointment.setInterval(new DateTimeInterval(start, end));
            appointment.setPriceAtAppointment(new BigDecimal("25.00"));
            appointment.setStatus(status);
            appointment.setPaymentMethod(PaymentMethod.PHYSICAL);

            entityManager.persist(appointment);
        });
    }

    protected int createBusinessWithoutRelations() {
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        return Objects.requireNonNull(transaction.execute(status -> {
            User owner = entityManager.find(User.class, admin.id());
            String uniqueId = UUID.randomUUID().toString();

            Business business = new Business();
            business.setOwner(owner);
            business.setName("Empty Test Business");
            business.setSlug("empty-test-" + uniqueId);
            business.setEmail("empty-test-" + uniqueId + "@example.com");
            business.setTimezone(ZoneId.of("Europe/Bucharest"));

            entityManager.persist(business);
            entityManager.flush();

            return business.getId();
        }));
    }

    protected record AuthenticatedUser(int id, String token, String refreshToken) {}

    protected AuthenticatedUser registerAndLogin(String email, String password, UserRole role) throws Exception {

        int id = register(email, password);
        assignRole(id, role);

        AuthenticatedUser authenticated = login(email, password);

        return new AuthenticatedUser(id, authenticated.token(), authenticated.refreshToken());
    }

    private int register(String email, String password) throws Exception {

        CreateUserRequestDto request =
                new CreateUserRequestDto("Test", "User", "testuser", email, "0123456789", password);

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

        String request = objectMapper.writeValueAsString(new LoginRequestDto(email, password));

        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        var json = objectMapper.readTree(response);

        return new AuthenticatedUser(
                0, json.get("accessToken").asString(), json.get("refreshToken").asString());
    }

    protected MockHttpServletRequestBuilder authed(MockHttpServletRequestBuilder request) {
        return authed(request, admin.token());
    }

    protected MockMultipartHttpServletRequestBuilder authedMultipart(MockMultipartHttpServletRequestBuilder request) {
        return (MockMultipartHttpServletRequestBuilder) request.header("Authorization", "Bearer " + admin.token());
    }

    protected MockHttpServletRequestBuilder authed(MockHttpServletRequestBuilder request, String token) {
        return request.header("Authorization", "Bearer " + token);
    }
}
