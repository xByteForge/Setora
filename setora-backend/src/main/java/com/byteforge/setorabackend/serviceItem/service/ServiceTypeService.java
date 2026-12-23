package com.byteforge.setorabackend.serviceItem.service;

import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.business.model.Category;
import com.byteforge.setorabackend.business.service.CategoryService;
import com.byteforge.setorabackend.error.exceptions.DataConflictException;
import com.byteforge.setorabackend.error.exceptions.InvalidInputException;
import com.byteforge.setorabackend.serviceItem.dtos.ServiceTypeDto;
import com.byteforge.setorabackend.serviceItem.mapper.ServiceItemMapper;
import com.byteforge.setorabackend.serviceItem.model.ServiceType;
import com.byteforge.setorabackend.serviceItem.repository.ServiceTypeRepository;
import jakarta.persistence.EntityNotFoundException;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ServiceTypeService {

    private static final int MIN_NAME_LENGTH = 2;
    private static final int MAX_NAME_LENGTH = 100;

    private final ServiceTypeRepository serviceTypeRepository;

    private final CategoryService categoryService;

    private final ServiceItemMapper serviceItemMapper;

    @Transactional(readOnly = true)
    public List<ServiceTypeDto> getServiceTypes(Integer categoryId, boolean onlyUsed) {
        if (categoryId != null) {
            if (categoryId <= 0) {
                throw new InvalidInputException("Category id must be positive");
            }
            categoryService.existsById(categoryId);
        }

        Sort sort = Sort.by(Sort.Order.asc("name").ignoreCase());
        List<ServiceType> types;
        if (onlyUsed) {
            types = (categoryId != null)
                    ? serviceTypeRepository.findUsedServiceTypesByCategoryId(categoryId, sort)
                    : serviceTypeRepository.findUsedServiceTypes(sort);
        } else {
            types = (categoryId != null)
                    ? serviceTypeRepository.findByCategoryId(categoryId, sort)
                    : serviceTypeRepository.findAll(sort);
        }

        return types.stream().map(serviceItemMapper::toServiceTypeDto).toList();
    }

    @Transactional
    public ServiceType resolveOrCreateForBusiness(Business business, Integer serviceTypeId, String serviceTypeName) {
        boolean hasId = serviceTypeId != null;
        boolean hasName = serviceTypeName != null && !serviceTypeName.isBlank();

        if (hasId && hasName) {
            throw new IllegalArgumentException("Provide either serviceTypeId or serviceTypeName, not both");
        }
        if (!hasId && !hasName) {
            throw new IllegalArgumentException("Service type is required");
        }

        Category businessCategory = business.getCategory();

        if (hasId) {
            ServiceType type = serviceTypeRepository
                    .findById(serviceTypeId)
                    .orElseThrow(() -> new EntityNotFoundException("Service type not found"));
            validateCategoryMatch(type, businessCategory);
            return type;
        }

        String normalizedName = normalizeName(serviceTypeName);
        if (normalizedName.length() < MIN_NAME_LENGTH || normalizedName.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException(
                    "Service type name must be between " + MIN_NAME_LENGTH + " and " + MAX_NAME_LENGTH + " characters");
        }

        Optional<ServiceType> existing = serviceTypeRepository.findByNameIgnoreCase(normalizedName);
        if (existing.isPresent()) {
            ServiceType existingType = existing.get();
            if (isDifferentCategory(existingType.getCategory(), businessCategory)) {
                throw new DataConflictException("A service type with this name already exists in another category");
            }
            return existingType;
        }

        ServiceType created = new ServiceType();
        created.setName(normalizedName);
        created.setCategory(businessCategory);

        try {
            return serviceTypeRepository.saveAndFlush(created);
        } catch (DataIntegrityViolationException ex) {
            throw new DataConflictException("A service type with this name already exists", ex);
        }
    }

    private void validateCategoryMatch(ServiceType type, Category businessCategory) {
        if (isDifferentCategory(type.getCategory(), businessCategory)) {
            throw new IllegalArgumentException("Service type does not belong to this business's category");
        }
    }

    private boolean isDifferentCategory(Category typeCategory, Category businessCategory) {
        return businessCategory != null && typeCategory != null && typeCategory.getId() != businessCategory.getId();
    }

    private String normalizeName(String raw) {
        return raw.trim().replaceAll("\\s+", " ");
    }
}
