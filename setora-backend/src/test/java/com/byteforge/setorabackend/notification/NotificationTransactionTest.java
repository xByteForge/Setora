package com.byteforge.setorabackend.notification;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.byteforge.setorabackend.appointment.Appointment;
import com.byteforge.setorabackend.appointment.AppointmentStatus;
import com.byteforge.setorabackend.appointment.events.AppointmentSnapshot;
import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.common.event.ActionType;
import com.byteforge.setorabackend.common.event.DomainEvent;
import com.byteforge.setorabackend.common.event.NoOpTransactionManager;
import com.byteforge.setorabackend.employees.model.Employee;
import com.byteforge.setorabackend.notification.delivery.DeliveryChannel;
import com.byteforge.setorabackend.notification.preference.NotificationPreferenceService;
import com.byteforge.setorabackend.serviceItem.model.ServiceItem;
import com.byteforge.setorabackend.user.User;
import com.byteforge.setorabackend.user.UserService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

/** Checks that notifications are sent only after the action's transaction commits. Runs without a database. */
@SpringJUnitConfig(NotificationTransactionTest.Config.class)
class NotificationTransactionTest {

    private static final int APPOINTMENT_ID = 77;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private NotificationSender notificationSender;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationPreferenceService preferenceService;

    @BeforeEach
    void setUp() {
        reset(notificationSender, notificationRepository, preferenceService);
        when(notificationRepository.findAppointmentWithParties(APPOINTMENT_ID)).thenReturn(Optional.of(appointment()));
        when(preferenceService.enabledDeliveries(any(), any(NotificationKind.class)))
                .thenReturn(EnumSet.of(DeliveryChannel.EMAIL));
    }

    // region onDomainEvent

    @Test
    void onDomainEvent_transactionCommits_sendsNotification() {
        transactionTemplate.executeWithoutResult(status -> eventPublisher.publishEvent(event()));

        verify(notificationSender, atLeastOnce()).send(any(NotificationMessage.class));
    }

    @Test
    void onDomainEvent_transactionMarkedRollbackOnly_sendsNothing() {
        transactionTemplate.executeWithoutResult(status -> {
            eventPublisher.publishEvent(event());
            status.setRollbackOnly();
        });

        verify(notificationSender, never()).send(any());
    }

    // endregion

    // region helpers

    private DomainEvent event() {
        return DomainEvent.of(
                ActionType.APPOINTMENT_CREATED,
                100,
                new AppointmentSnapshot(
                        APPOINTMENT_ID,
                        "Studio Test",
                        "Haircut",
                        "George Ionescu",
                        "Maria Popescu",
                        LocalDate.of(2026, 12, 1),
                        LocalTime.of(10, 0),
                        LocalTime.of(10, 45),
                        AppointmentStatus.CONFIRMED,
                        BigDecimal.valueOf(60)));
    }

    private Appointment appointment() {
        Business business = new Business();
        business.setOwner(user(30));

        ServiceItem service = new ServiceItem();
        service.setBusiness(business);

        Employee employee = new Employee();
        employee.setUser(user(50));
        employee.setBusiness(business);

        Appointment appointment = new Appointment();
        appointment.setId(APPOINTMENT_ID);
        appointment.setClient(user(100));
        appointment.setEmployee(employee);
        appointment.setServiceItem(service);
        return appointment;
    }

    private User user(int id) {
        User user = new User();
        user.setId(id);
        user.setEmail("user" + id + "@example.com");
        return user;
    }

    @Configuration
    @EnableTransactionManagement
    static class Config {

        @Bean
        NotificationSender notificationSender() {
            return mock(NotificationSender.class);
        }

        @Bean
        NotificationRepository notificationRepository() {
            return mock(NotificationRepository.class);
        }

        @Bean
        UserService userService() {
            return mock(UserService.class);
        }

        @Bean
        NotificationPreferenceService preferenceService() {
            return mock(NotificationPreferenceService.class);
        }

        @Bean
        NotificationListener notificationListener(
                NotificationRepository notificationRepository,
                UserService userService,
                NotificationPreferenceService preferenceService,
                NotificationSender notificationSender) {
            return new NotificationListener(
                    notificationRepository,
                    userService,
                    preferenceService,
                    new NotificationMessageFactory(),
                    notificationSender);
        }

        @Bean
        PlatformTransactionManager transactionManager() {
            return new NoOpTransactionManager();
        }

        @Bean
        TransactionTemplate transactionTemplate(PlatformTransactionManager transactionManager) {
            return new TransactionTemplate(transactionManager);
        }
    }

    // endregion
}
