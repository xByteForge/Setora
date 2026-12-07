package com.byteforge.setorabackend.serviceItem;

import com.byteforge.setorabackend.business.BusinessRepository;
import com.byteforge.setorabackend.common.PaginationParams;
import com.byteforge.setorabackend.serviceItem.dtos.ServiceResponseDto;
import jakarta.persistence.EntityNotFoundException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ServiceItemService {
    private final ServiceItemRepository serviceItemRepository;
    private final BusinessRepository businessRepository;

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
}
