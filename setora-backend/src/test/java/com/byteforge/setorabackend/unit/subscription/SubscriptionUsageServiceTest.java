package com.byteforge.setorabackend.unit.subscription;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.byteforge.setorabackend.appointment.AppointmentRepository;
import com.byteforge.setorabackend.appointment.AppointmentStatus;
import com.byteforge.setorabackend.business.repository.BusinessRepository;
import com.byteforge.setorabackend.employees.repository.EmployeeRepository;
import com.byteforge.setorabackend.serviceItem.repository.ServiceItemRepository;
import com.byteforge.setorabackend.subscription.SubscriptionUsageService;
import com.byteforge.setorabackend.subscription.dtos.PlanLimitsDto;
import com.byteforge.setorabackend.subscription.dtos.ResourceUsageDto;
import com.byteforge.setorabackend.subscription.dtos.SubscriptionUsageResponseDto;
import com.byteforge.setorabackend.subscription.model.Subscription;
import com.byteforge.setorabackend.subscription.model.SubscriptionPlan;
import com.byteforge.setorabackend.subscription.repository.SubscriptionRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class SubscriptionUsageServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-04-15T10:30:00Z");
    private static final Instant EXPECTED_MONTH_START = Instant.parse("2026-04-01T00:00:00Z");
    private static final Instant EXPECTED_NEXT_MONTH_START = Instant.parse("2026-05-01T00:00:00Z");

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private BusinessRepository businessRepository;

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private ServiceItemRepository serviceItemRepository;

    @Mock
    private AppointmentRepository appointmentRepository;

    private SubscriptionUsageService service;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        service = new SubscriptionUsageService(
                subscriptionRepository,
                businessRepository,
                employeeRepository,
                serviceItemRepository,
                appointmentRepository,
                fixedClock);
    }

    @Test
    void getMyUsage_returnsResolvedPlanUsageAndLimits() {
        Subscription subscription = new Subscription();
        subscription.setUserId(7);
        subscription.setPlan("pro");

        when(subscriptionRepository.findById(7)).thenReturn(Optional.of(subscription));
        stubUsage(7, 12, 30, 450, 2);

        SubscriptionUsageResponseDto response = service.getMyUsage(7);

        assertThat(response.plan()).isEqualTo(SubscriptionPlan.PRO);
        assertThat(response.usage()).isEqualTo(new ResourceUsageDto(12, 30, 450, 2));
        assertThat(response.limits()).isEqualTo(PlanLimitsDto.from(SubscriptionPlan.PRO));
        verify(appointmentRepository)
                .countByOwnerIdAndPeriodAndStatus(
                        7, EXPECTED_MONTH_START, EXPECTED_NEXT_MONTH_START, AppointmentStatus.CONFIRMED);
    }

    @Test
    void getMyUsage_whenSubscriptionMissing_throwsIllegalStateException() {
        when(subscriptionRepository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getMyUsage(99))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Subscription not found");

        verifyNoInteractions(businessRepository, employeeRepository, serviceItemRepository, appointmentRepository);
    }

    @Test
    void validatePlanDowngrade_whenUpgradeOrSamePlan_doesNotQueryUsage() {
        assertThatCode(() -> service.validatePlanDowngrade(7, SubscriptionPlan.BASIC, SubscriptionPlan.PRO))
                .doesNotThrowAnyException();
        assertThatCode(() -> service.validatePlanDowngrade(7, SubscriptionPlan.PRO, SubscriptionPlan.PRO))
                .doesNotThrowAnyException();

        verifyNoInteractions(businessRepository, employeeRepository, serviceItemRepository, appointmentRepository);
    }

    @Test
    void validatePlanDowngrade_whenDowngradeWithinLimits_succeeds() {
        stubUsage(7, 10, 20, 500, 2);

        assertThatCode(() -> service.validatePlanDowngrade(7, SubscriptionPlan.PRO, SubscriptionPlan.BASIC))
                .doesNotThrowAnyException();
    }

    @Test
    void validatePlanDowngrade_whenDowngradeExceedsLimits_throwsConflict() {
        stubUsage(7, 11, 20, 500, 2);

        assertThatThrownBy(() -> service.validatePlanDowngrade(7, SubscriptionPlan.PRO, SubscriptionPlan.BASIC))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> {
                    ResponseStatusException rse = (ResponseStatusException) ex;
                    assertThat(rse.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(rse.getReason()).contains("basic");
                });
    }

    private void stubUsage(int userId, long employees, long services, long bookings, long businesses) {
        when(employeeRepository.countByBusiness_Owner_IdAndActiveTrue(userId)).thenReturn(employees);
        when(serviceItemRepository.countByBusiness_Owner_IdAndActiveTrue(userId))
                .thenReturn(services);
        when(appointmentRepository.countByOwnerIdAndPeriodAndStatus(
                        userId, EXPECTED_MONTH_START, EXPECTED_NEXT_MONTH_START, AppointmentStatus.CONFIRMED))
                .thenReturn(bookings);
        when(businessRepository.countByOwner_Id(userId)).thenReturn(businesses);
    }
}
