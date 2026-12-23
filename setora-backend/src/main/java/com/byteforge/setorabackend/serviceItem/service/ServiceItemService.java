package com.byteforge.setorabackend.serviceItem.service;

import com.byteforge.setorabackend.appointment.AppointmentRepository;
import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.business.repository.BusinessRepository;
import com.byteforge.setorabackend.common.PaginationParams;
import com.byteforge.setorabackend.employees.repository.EmployeeRepository;
import com.byteforge.setorabackend.error.exceptions.ConflictException;
import com.byteforge.setorabackend.error.exceptions.InvalidInputException;
import com.byteforge.setorabackend.serviceItem.dtos.SaveServiceRequestDto;
import com.byteforge.setorabackend.serviceItem.dtos.ServiceResponseDto;
import com.byteforge.setorabackend.serviceItem.mapper.ServiceItemMapper;
import com.byteforge.setorabackend.serviceItem.model.ServiceItem;
import com.byteforge.setorabackend.serviceItem.model.ServiceType;
import com.byteforge.setorabackend.serviceItem.repository.ServiceItemRepository;
import jakarta.persistence.EntityNotFoundException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class ServiceItemService {
    private final ServiceItemRepository serviceItemRepository;
    private final BusinessRepository businessRepository;
    private final AppointmentRepository appointmentRepository;
    private final EmployeeRepository employeeRepository;
    private final ServiceTypeService serviceTypeService;

    private final ServiceItemMapper serviceItemMapper;

    public ServiceItem findById(int serviceId) {
        if (serviceId <= 0) {
            throw new InvalidInputException("Service id must be positive");
        }
        return serviceItemRepository
                .findById(serviceId)
                .orElseThrow(() -> new EntityNotFoundException("Service not found"));
    }

    @Transactional(readOnly = true)
    public List<ServiceResponseDto> getServicesByBusinessId(int businessId) {
        if (businessId <= 0) {
            throw new InvalidInputException("Business id must be positive");
        }
        return serviceItemRepository.findByBusinessId(businessId).stream()
                .map(serviceItemMapper::toResponseDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<ServiceResponseDto> getServiceByBusinessIdPaginated(int businessId, PaginationParams pageParams) {
        if (!businessRepository.existsById(businessId)) throw new EntityNotFoundException("Business not found");

        PageRequest pageable = PageRequest.of(pageParams.page(), pageParams.size(), Sort.by(Sort.Direction.ASC, "id"));

        return serviceItemRepository.findByBusinessId(businessId, pageable).map(serviceItemMapper::toResponseDto);
    }

    private Business findOwnedBusiness(int businessId, int currentUserId) {
        Business business = businessRepository
                .findById(businessId)
                .orElseThrow(() -> new EntityNotFoundException("Business not found"));

        if (business.getOwner().getId() != currentUserId) {
            throw new AccessDeniedException("You cannot manage this business");
        }

        return business;
    }

    private ServiceItem findServiceForBusiness(int businessId, int serviceId) {
        return serviceItemRepository
                .findByIdAndBusinessId(serviceId, businessId)
                .orElseThrow(() -> new EntityNotFoundException("Service not found"));
    }

    private void applyChanges(ServiceItem service, Business business, SaveServiceRequestDto request) {
        if (request.name() == null || request.name().isBlank())
            throw new IllegalArgumentException("Service name is required");

        if (request.price() == null || request.price().signum() < 0)
            throw new IllegalArgumentException("Price must be non-negative");

        if (request.durationMinutes() <= 0) throw new IllegalArgumentException("Duration must be positive");

        if (request.active() == null) throw new IllegalArgumentException("Active status is required");

        if (request.paymentMethod() == null) throw new IllegalArgumentException("Payment method is required");

        ServiceType serviceType = serviceTypeService.resolveOrCreateForBusiness(
                business, request.serviceTypeId(), request.serviceTypeName());

        service.setName(request.name().trim());
        service.setDescription(
                request.description() == null ? null : request.description().trim());
        service.setPrice(request.price());
        service.setDurationMinutes(request.durationMinutes());
        service.setActive(request.active());
        service.setPaymentMethod(request.paymentMethod());
        service.setServiceType(serviceType);
    }

    @Transactional(readOnly = true)
    public ServiceResponseDto getServiceByBusinessId(int businessId, int serviceId) {
        return serviceItemMapper.toResponseDto(findServiceForBusiness(businessId, serviceId));
    }

    @Transactional
    public ServiceResponseDto createService(int businessId, int currentUserId, SaveServiceRequestDto request) {
        Business business = findOwnedBusiness(businessId, currentUserId);

        ServiceItem service = new ServiceItem();
        service.setBusiness(business);
        applyChanges(service, business, request);

        ServiceItem saved = serviceItemRepository.saveAndFlush(service);

        log.info("Service created: serviceId={}, businessId={}", saved.getId(), businessId);
        return serviceItemMapper.toResponseDto(saved);
    }

    @Transactional
    public ServiceResponseDto updateService(
            int businessId, int serviceId, int currentUserId, SaveServiceRequestDto request) {
        Business business = findOwnedBusiness(businessId, currentUserId);

        ServiceItem service = findServiceForBusiness(businessId, serviceId);
        applyChanges(service, business, request);

        ServiceItem saved = serviceItemRepository.saveAndFlush(service);

        log.info("Service updated: serviceId={}, businessId={}", serviceId, businessId);
        return serviceItemMapper.toResponseDto(saved);
    }

    @Transactional
    public void deleteService(int businessId, int serviceId, int currentUserId) {
        findOwnedBusiness(businessId, currentUserId);

        ServiceItem service = findServiceForBusiness(businessId, serviceId);

        if (appointmentRepository.existsByServiceItem_Id(serviceId))
            throw new ConflictException("Cannot delete a service with appointment history");

        if (employeeRepository.existsByServiceItemsId(serviceId))
            throw new ConflictException("Cannot delete a service assigned to employees");

        try {
            serviceItemRepository.delete(service);
            serviceItemRepository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("Service is still referenced by other records", e);
        }

        log.info("Service deleted: serviceId={}, businessId={}", serviceId, businessId);
    }
}
