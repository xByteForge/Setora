package com.byteforge.setorabackend.serviceItem;

import com.byteforge.setorabackend.appointment.AppointmentRepository;
import com.byteforge.setorabackend.business.Business;
import com.byteforge.setorabackend.business.BusinessRepository;
import com.byteforge.setorabackend.common.PaginationParams;
import com.byteforge.setorabackend.employees.repository.EmployeeRepository;
import com.byteforge.setorabackend.serviceItem.dtos.SaveServiceRequestDto;
import com.byteforge.setorabackend.serviceItem.dtos.ServiceResponseDto;
import jakarta.persistence.EntityNotFoundException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Slf4j
public class ServiceItemService {
    private final ServiceItemRepository serviceItemRepository;
    private final BusinessRepository businessRepository;
    private final AppointmentRepository appointmentRepository;
    private final EmployeeRepository employeeRepository;

    public ServiceItem findById(int serviceId) {
        return serviceItemRepository
                .findById(serviceId)
                .orElseThrow(() -> new EntityNotFoundException("Service not found"));
    }

    @Transactional(readOnly = true)
    public List<ServiceResponseDto> getServicesByBusinessId(int businessId) {
        return serviceItemRepository.findByBusinessId(businessId).stream()
                .map(ServiceResponseDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<ServiceResponseDto> getServiceByBusinessIdPaginated(int businessId, PaginationParams pageParams) {
        if (!businessRepository.existsById(businessId))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Business not found");

        PageRequest pageable = PageRequest.of(
                pageParams.page(),
                pageParams.size(),
                Sort.by(Sort.Direction.ASC, "id")
        );

        return serviceItemRepository.findByBusinessId(businessId, pageable).map(ServiceResponseDto::from);
    }

    private Business findOwnedBusiness(int businessId, int currentUserId) {
        Business business = businessRepository.findById(businessId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Business not found"));

        if (business.getOwner().getId() != currentUserId) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot manage this business");
        }

        return business;
    }

    private ServiceItem findServiceForBusiness(int businessId, int serviceId) {
        return serviceItemRepository.findByIdAndBusinessId(serviceId, businessId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Service not found"));
    }

    private void applyChanges(ServiceItem service, SaveServiceRequestDto request) {
        service.setName(request.name().trim());
        service.setDescription(
                request.description() == null ? null : request.description().trim());
        service.setPrice(request.price());
        service.setDurationMinutes(request.durationMinutes());
        service.setActive(request.active());
        service.setPaymentMethod(request.paymentMethod());
    }

    @Transactional(readOnly = true)
    public ServiceResponseDto getServiceByBusinessId(int businessId, int serviceId) {
        return ServiceResponseDto.from(findServiceForBusiness(businessId, serviceId));
    }

    @Transactional
    public ServiceResponseDto createService(
            int businessId,
            int currentUserId,
            SaveServiceRequestDto request
    ) {
        Business business = findOwnedBusiness(businessId, currentUserId);

        ServiceItem service = new ServiceItem();
        service.setBusiness(business);
        applyChanges(service, request);

        ServiceItem saved = serviceItemRepository.saveAndFlush(service);

        log.info("Service created: serviceId={}, businessId={}", saved.getId(), businessId);

        return ServiceResponseDto.from(saved);
    }

    @Transactional
    public ServiceResponseDto updateService(
            int businessId,
            int serviceId,
            int currentUserId,
            SaveServiceRequestDto request
    ) {
        findOwnedBusiness(businessId, currentUserId);

        ServiceItem service = findServiceForBusiness(businessId, serviceId);
        applyChanges(service, request);

        ServiceItem saved = serviceItemRepository.saveAndFlush(service);

        log.info("Service updated: serviceId={}, businessId={}", serviceId, businessId);

        return ServiceResponseDto.from(saved);
    }

    @Transactional
    public void deleteService(int businessId, int serviceId, int currentUserId) {
        findOwnedBusiness(businessId, currentUserId);

        ServiceItem service = findServiceForBusiness(businessId, serviceId);

        if (appointmentRepository.existsByServiceItem_Id(serviceId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot delete a service with appointment history");
        }

        if (employeeRepository.existsByServiceItems_Id(serviceId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot delete a service assigned to employees");
        }

        try {
            serviceItemRepository.delete(service);
            serviceItemRepository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Service is still referenced by other records", e);
        }

        log.info("Service deleted: serviceId={}, businessId={}", serviceId, businessId);
    }

}
