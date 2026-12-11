package com.byteforge.setorabackend.serviceItem;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.byteforge.setorabackend.business.model.Category;
import com.byteforge.setorabackend.business.service.CategoryService;
import com.byteforge.setorabackend.serviceItem.dtos.ServiceTypeDto;
import com.byteforge.setorabackend.serviceItem.mapper.ServiceItemMapper;
import jakarta.persistence.EntityNotFoundException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class ServiceTypeServiceTest {

    @Mock
    private ServiceTypeRepository serviceTypeRepository;

    @Mock
    private CategoryService categoryService;

    @Mock
    private ServiceItemMapper serviceItemMapper;

    @InjectMocks
    private ServiceTypeService serviceTypeService;

    @Test
    void returnsAllServiceTypesWhenCategoryIdIsNull() {
        ServiceType type1 = createServiceType(1, "Beard Trim", 10);
        ServiceType type2 = createServiceType(2, "Haircut", 10);

        ServiceTypeDto dto1 = new ServiceTypeDto(1, "Beard Trim", 10);
        ServiceTypeDto dto2 = new ServiceTypeDto(2, "Haircut", 10);

        when(serviceTypeRepository.findAll(any(Sort.class))).thenReturn(List.of(type1, type2));
        when(serviceItemMapper.toServiceTypeDto(type1)).thenReturn(dto1);
        when(serviceItemMapper.toServiceTypeDto(type2)).thenReturn(dto2);

        List<ServiceTypeDto> result = serviceTypeService.getServiceTypes(null);

        assertEquals(2, result.size());
        assertEquals(dto1, result.get(0));
        assertEquals(dto2, result.get(1));
        verifyNoInteractions(categoryService);
        verify(serviceTypeRepository).findAll(Sort.by(Sort.Direction.ASC, "name"));
        verify(serviceTypeRepository, never()).findByCategoryId(anyInt(), any(Sort.class));
    }

    @Test
    void returnsFilteredServiceTypesWhenCategoryIdIsProvided() {
        int categoryId = 10;
        ServiceType type = createServiceType(1, "Haircut", categoryId);
        ServiceTypeDto dto = new ServiceTypeDto(1, "Haircut", categoryId);

        when(serviceTypeRepository.findByCategoryId(eq(categoryId), any(Sort.class)))
                .thenReturn(List.of(type));
        when(serviceItemMapper.toServiceTypeDto(type)).thenReturn(dto);

        List<ServiceTypeDto> result = serviceTypeService.getServiceTypes(categoryId);

        assertEquals(1, result.size());
        assertEquals(dto, result.get(0));
        verify(categoryService).existsById(categoryId);
        verify(serviceTypeRepository).findByCategoryId(categoryId, Sort.by(Sort.Direction.ASC, "name"));
        verify(serviceTypeRepository, never()).findAll(any(Sort.class));
    }

    @Test
    void throwsNotFoundWhenCategoryDoesNotExist() {
        int categoryId = 999;
        doThrow(new EntityNotFoundException("Category not found"))
                .when(categoryService)
                .existsById(categoryId);

        EntityNotFoundException ex =
                assertThrows(EntityNotFoundException.class, () -> serviceTypeService.getServiceTypes(categoryId));

        assertEquals("Category not found", ex.getMessage());
        verifyNoInteractions(serviceTypeRepository);
        verifyNoInteractions(serviceItemMapper);
    }

    private ServiceType createServiceType(int id, String name, int categoryId) {
        Category category = new Category();
        category.setId(categoryId);

        ServiceType type = new ServiceType();
        type.setId(id);
        type.setName(name);
        type.setCategory(category);
        return type;
    }
}
