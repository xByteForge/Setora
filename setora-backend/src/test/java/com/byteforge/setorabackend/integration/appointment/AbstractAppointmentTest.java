package com.byteforge.setorabackend.integration.appointment;

import com.byteforge.setorabackend.appointment.Appointment;
import com.byteforge.setorabackend.appointment.AppointmentStatus;
import com.byteforge.setorabackend.appointment.PaymentMethod;
import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.common.DateTimeInterval;
import com.byteforge.setorabackend.employees.model.Employee;
import com.byteforge.setorabackend.integration.AbstractTest;
import com.byteforge.setorabackend.serviceItem.ServiceItem;
import com.byteforge.setorabackend.user.User;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeAll;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Objects;
import java.util.UUID;

public abstract class AbstractAppointmentTest extends AbstractTest {

    protected static final String URL = "/api/appointments";

    protected static final LocalDate TEST_DATE =
            LocalDate.of(2026, 12, 2);

    protected static final ZoneId BUSINESS_TIMEZONE =
            ZoneId.of("Europe/Bucharest");

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private PlatformTransactionManager transactionManager;

    protected int businessId;
    protected int serviceId;
    protected int employeeId;

    @BeforeAll
    void setUpSummaryFixtures() {

        TransactionTemplate transaction =
                new TransactionTemplate(transactionManager);

        businessId = Objects.requireNonNull(
                transaction.execute(status -> {

                    User owner = entityManager.find(User.class, admin.id());

                    // Create business
                    String uniqueId = UUID.randomUUID().toString();

                    Business business = new Business();
                    business.setOwner(owner);
                    business.setName("Summary Test Business");
                    business.setSlug("summary-test-" + uniqueId);
                    business.setEmail("summary-" + uniqueId + "@example.com");
                    business.setTimezone(BUSINESS_TIMEZONE);

                    entityManager.persist(business);
                    entityManager.flush();

                    // Create service
                    ServiceItem service = new ServiceItem();
                    service.setBusiness(business);
                    service.setName("Summary Test Service");
                    service.setDescription(
                            "Service used for summary integration tests");
                    service.setPrice(new BigDecimal("25.00"));
                    service.setDurationMinutes(30);
                    service.setActive(true);
                    service.setPaymentMethod(PaymentMethod.PHYSICAL);

                    entityManager.persist(service);
                    entityManager.flush();

                    serviceId = service.getId();

                    // Create employee
                    Employee employee = new Employee();
                    employee.setBusiness(business);
                    employee.setUser(owner);
                    employee.setActive(true);
                    employee.setEmploymentRole("TEST EMPLOYEE");

                    entityManager.persist(employee);
                    entityManager.flush();

                    employeeId = employee.getId();

                    // Create appointments with the expected statuses
                    createAppointment(
                            employee, service, AppointmentStatus.CONFIRMED, 9);
                    createAppointment(
                            employee, service, AppointmentStatus.CONFIRMED, 10);

                    createAppointment(
                            employee, service, AppointmentStatus.UNAVAILABLE, 11);
                    createAppointment(
                            employee, service, AppointmentStatus.UNAVAILABLE, 12);
                    createAppointment(
                            employee, service, AppointmentStatus.UNAVAILABLE, 13);

                    createAppointment(
                            employee, service, AppointmentStatus.CANCELLED, 14);

                    // Appointment immediately before the requested date
                    createAppointment(
                            employee,
                            service,
                            AppointmentStatus.CONFIRMED,
                            TEST_DATE.minusDays(1),
                            LocalTime.of(23, 30)
                    );

                    // Appointment at the start of the following date
                    createAppointment(
                            employee,
                            service,
                            AppointmentStatus.CONFIRMED,
                            TEST_DATE.plusDays(1),
                            LocalTime.MIDNIGHT
                    );

                    entityManager.flush();

                    return business.getId();
                }),
                "Failed to create summary test business"
        );
    }


    private void createAppointment(
            Employee employee,
            ServiceItem service,
            AppointmentStatus status,
            int hour
    ) {
        createAppointment(
                employee,
                service,
                status,
                TEST_DATE,
                LocalTime.of(hour, 0)
        );
    }

    private void createAppointment(
            Employee employee,
            ServiceItem service,
            AppointmentStatus status,
            LocalDate date,
            LocalTime time
    ) {
        Instant start = date.atTime(time)
                .atZone(BUSINESS_TIMEZONE)
                .toInstant();

        Instant end = start.plusSeconds(30 * 60L);

        Appointment appointment = new Appointment();

        appointment.setEmployee(employee);
        appointment.setServiceItem(service);
        appointment.setClient(
                entityManager.find(User.class, client.id()));
        appointment.setInterval(new DateTimeInterval(start, end));
        appointment.setPriceAtAppointment(new BigDecimal("25.00"));
        appointment.setStatus(status);
        appointment.setPaymentMethod(PaymentMethod.PHYSICAL);

        entityManager.persist(appointment);
    }
}