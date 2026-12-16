package com.byteforge.setorabackend.notification;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.byteforge.setorabackend.appointment.AppointmentService;
import com.byteforge.setorabackend.appointment.AppointmentStatus;
import com.byteforge.setorabackend.appointment.PaymentMethod;
import com.byteforge.setorabackend.appointment.dtos.AppointmentResponseDto;
import com.byteforge.setorabackend.appointment.events.AppointmentSnapshot;
import com.byteforge.setorabackend.common.event.ActionType;
import com.byteforge.setorabackend.common.event.DomainEvent;
import com.byteforge.setorabackend.common.event.NoOpTransactionManager;
import com.byteforge.setorabackend.notification.delivery.DeliveryChannel;
import com.byteforge.setorabackend.notification.preference.NotificationPreferenceService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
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
    private AppointmentService appointmentService;

    @Autowired
    private NotificationPreferenceService preferenceService;

    @BeforeEach
    void setUp() {
        reset(notificationSender, appointmentService, preferenceService);
        when(appointmentService.getAppointmentById(APPOINTMENT_ID)).thenReturn(contact());
        when(preferenceService.enabledDeliveries(100, NotificationKind.BOOKING_CONFIRMED))
                .thenReturn(EnumSet.of(DeliveryChannel.EMAIL));
    }

    // region onDomainEvent

    @Test
    void onDomainEvent_transactionCommits_sendsNotification() {
        transactionTemplate.executeWithoutResult(status -> eventPublisher.publishEvent(event()));

        verify(notificationSender, times(1)).send(any(NotificationMessage.class));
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

    private AppointmentResponseDto contact() {
        return new AppointmentResponseDto(
                APPOINTMENT_ID,
                1,
                10,
                "Haircut",
                45,
                100,
                "Maria Popescu",
                "+40722334455",
                "maria@example.com",
                20,
                "George Ionescu",
                LocalDate.of(2026, 12, 1),
                LocalTime.of(10, 0),
                LocalTime.of(10, 45),
                AppointmentStatus.CONFIRMED,
                BigDecimal.valueOf(60),
                PaymentMethod.PHYSICAL,
                null);
    }

    @Configuration
    @EnableTransactionManagement
    static class Config {

        @Bean
        NotificationSender notificationSender() {
            return mock(NotificationSender.class);
        }

        @Bean
        AppointmentService appointmentService() {
            return mock(AppointmentService.class);
        }

        @Bean
        NotificationPreferenceService preferenceService() {
            return mock(NotificationPreferenceService.class);
        }

        @Bean
        NotificationListener notificationListener(
                AppointmentService appointmentService,
                NotificationPreferenceService preferenceService,
                NotificationSender notificationSender) {
            return new NotificationListener(
                    appointmentService, preferenceService, new NotificationMessageFactory(), notificationSender);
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
