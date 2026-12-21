package com.byteforge.setorabackend.serviceItem;

import com.byteforge.setorabackend.business.service.CategoryService;
import com.byteforge.setorabackend.error.exceptions.InvalidInputException;
import com.byteforge.setorabackend.serviceItem.dtos.ServiceTypeDto;
import com.byteforge.setorabackend.serviceItem.mapper.ServiceItemMapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ServiceTypeService {

    private final ServiceTypeRepository serviceTypeRepository;

    private final CategoryService categoryService;

    private final ServiceItemMapper serviceItemMapper;

    @Transactional(readOnly = true)
    public List<ServiceTypeDto> getServiceTypes(Integer categoryId) {
        Sort sort = Sort.by(Sort.Direction.ASC, "name");

        if (categoryId == null) {
            return serviceTypeRepository.findAll(sort).stream()
                    .map(serviceItemMapper::toServiceTypeDto)
                    .toList();
        }

        if (categoryId <= 0) {
            throw new InvalidInputException("Category id must be positive");
        }

        categoryService.existsById(categoryId);

        return serviceTypeRepository.findByCategoryId(categoryId, sort).stream()
                .map(serviceItemMapper::toServiceTypeDto)
                .toList();
    }
}
