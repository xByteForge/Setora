package com.byteforge.setorabackend.subscription;

import com.byteforge.setorabackend.appointment.AppointmentRepository;
import com.byteforge.setorabackend.appointment.AppointmentStatus;
import com.byteforge.setorabackend.business.repository.BusinessRepository;
import com.byteforge.setorabackend.employees.repository.EmployeeRepository;
import com.byteforge.setorabackend.serviceItem.repository.ServiceItemRepository;
import com.byteforge.setorabackend.subscription.dtos.PlanLimitsDto;
import com.byteforge.setorabackend.subscription.dtos.ResourceUsageDto;
import com.byteforge.setorabackend.subscription.dtos.SubscriptionUsageResponseDto;
import com.byteforge.setorabackend.subscription.model.Subscription;
import com.byteforge.setorabackend.subscription.model.SubscriptionPlan;
import com.byteforge.setorabackend.subscription.repository.SubscriptionRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SubscriptionUsageService {

    private final SubscriptionRepository subscriptionRepository;
    private final BusinessRepository businessRepository;
    private final EmployeeRepository employeeRepository;
    private final ServiceItemRepository serviceItemRepository;
    private final AppointmentRepository appointmentRepository;
    private final Clock clock;

    @Autowired
    public SubscriptionUsageService(
            SubscriptionRepository subscriptionRepository,
            BusinessRepository businessRepository,
            EmployeeRepository employeeRepository,
            ServiceItemRepository serviceItemRepository,
            AppointmentRepository appointmentRepository) {
        this(
                subscriptionRepository,
                businessRepository,
                employeeRepository,
                serviceItemRepository,
                appointmentRepository,
                Clock.systemUTC());
    }

    public SubscriptionUsageService(
            SubscriptionRepository subscriptionRepository,
            BusinessRepository businessRepository,
            EmployeeRepository employeeRepository,
            ServiceItemRepository serviceItemRepository,
            AppointmentRepository appointmentRepository,
            Clock clock) {
        this.subscriptionRepository = subscriptionRepository;
        this.businessRepository = businessRepository;
        this.employeeRepository = employeeRepository;
        this.serviceItemRepository = serviceItemRepository;
        this.appointmentRepository = appointmentRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public SubscriptionUsageResponseDto getMyUsage(Integer userId) {
        Subscription subscription = subscriptionRepository
                .findById(userId)
                .orElseThrow(() -> new IllegalStateException("Subscription not found"));

        SubscriptionPlan plan = SubscriptionPlan.fromString(subscription.getPlan());
        ResourceUsageDto usage = getResourceUsage(userId);

        return new SubscriptionUsageResponseDto(plan, usage, PlanLimitsDto.from(plan));
    }

    @Transactional(readOnly = true)
    public ResourceUsageDto getResourceUsage(Integer userId) {
        YearMonth currentMonth = YearMonth.now(clock);
        Instant monthStart = currentMonth.atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant nextMonthStart =
                currentMonth.plusMonths(1).atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();

        long employees = employeeRepository.countByBusiness_Owner_IdAndActiveTrue(userId);
        long activeServices = serviceItemRepository.countByBusiness_Owner_IdAndActiveTrue(userId);
        long monthlyBookings = appointmentRepository.countByOwnerIdAndPeriodAndStatus(
                userId, monthStart, nextMonthStart, AppointmentStatus.CONFIRMED);
        long businesses = businessRepository.countByOwner_Id(userId);

        return new ResourceUsageDto(employees, activeServices, monthlyBookings, businesses);
    }

    @Transactional(readOnly = true)
    public void validatePlanDowngrade(Integer userId, SubscriptionPlan currentPlan, SubscriptionPlan targetPlan) {
        if (!currentPlan.isDowngradeTo(targetPlan)) {
            return;
        }

        ResourceUsageDto usage = getResourceUsage(userId);

        if (usage.exceeds(targetPlan)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Current usage exceeds the limits of the " + targetPlan.getId() + " plan");
        }
    }
}
