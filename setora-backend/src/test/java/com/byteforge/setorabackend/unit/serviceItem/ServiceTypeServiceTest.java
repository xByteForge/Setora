package com.byteforge.setorabackend.serviceItem;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.business.model.Category;
import com.byteforge.setorabackend.business.service.CategoryService;
import com.byteforge.setorabackend.error.exceptions.DataConflictException;
import com.byteforge.setorabackend.serviceItem.dtos.ServiceTypeDto;
import com.byteforge.setorabackend.serviceItem.mapper.ServiceItemMapper;
import com.byteforge.setorabackend.serviceItem.model.ServiceType;
import com.byteforge.setorabackend.serviceItem.repository.ServiceTypeRepository;
import com.byteforge.setorabackend.serviceItem.service.ServiceTypeService;
import jakarta.persistence.EntityNotFoundException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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

        List<ServiceTypeDto> result = serviceTypeService.getServiceTypes(null, false);

        assertEquals(2, result.size());
        assertEquals(dto1, result.get(0));
        assertEquals(dto2, result.get(1));
        verifyNoInteractions(categoryService);
        verify(serviceTypeRepository).findAll(Sort.by(Sort.Order.asc("name").ignoreCase()));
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

        List<ServiceTypeDto> result = serviceTypeService.getServiceTypes(categoryId, false);

        assertEquals(1, result.size());
        assertEquals(dto, result.getFirst());
        verify(categoryService).existsById(categoryId);
        verify(serviceTypeRepository)
                .findByCategoryId(categoryId, Sort.by(Sort.Order.asc("name").ignoreCase()));
        verify(serviceTypeRepository, never()).findAll(any(Sort.class));
    }

    @Test
    void returnsOnlyUsedServiceTypesWhenOnlyUsedIsTrue() {
        ServiceType type = createServiceType(1, "Haircut", 10);
        ServiceTypeDto dto = new ServiceTypeDto(1, "Haircut", 10);

        when(serviceTypeRepository.findUsedServiceTypes(any(Sort.class))).thenReturn(List.of(type));
        when(serviceItemMapper.toServiceTypeDto(type)).thenReturn(dto);

        List<ServiceTypeDto> result = serviceTypeService.getServiceTypes(null, true);

        assertEquals(1, result.size());
        assertEquals(dto, result.getFirst());
        verify(serviceTypeRepository)
                .findUsedServiceTypes(Sort.by(Sort.Order.asc("name").ignoreCase()));
    }

    @Test
    void returnsOnlyUsedServiceTypesByCategoryWhenBothProvided() {
        int categoryId = 10;
        ServiceType type = createServiceType(1, "Haircut", categoryId);
        ServiceTypeDto dto = new ServiceTypeDto(1, "Haircut", categoryId);

        when(serviceTypeRepository.findUsedServiceTypesByCategoryId(eq(categoryId), any(Sort.class)))
                .thenReturn(List.of(type));
        when(serviceItemMapper.toServiceTypeDto(type)).thenReturn(dto);

        List<ServiceTypeDto> result = serviceTypeService.getServiceTypes(categoryId, true);

        assertEquals(1, result.size());
        verify(categoryService).existsById(categoryId);
        verify(serviceTypeRepository)
                .findUsedServiceTypesByCategoryId(
                        categoryId, Sort.by(Sort.Order.asc("name").ignoreCase()));
    }

    @Test
    void throwsNotFoundWhenCategoryDoesNotExist() {
        int categoryId = 999;
        doThrow(new EntityNotFoundException("Category not found"))
                .when(categoryService)
                .existsById(categoryId);

        EntityNotFoundException ex = assertThrows(
                EntityNotFoundException.class, () -> serviceTypeService.getServiceTypes(categoryId, false));

        assertEquals("Category not found", ex.getMessage());
        verifyNoInteractions(serviceTypeRepository);
        verifyNoInteractions(serviceItemMapper);
    }

    @Test
    void resolvesExistingServiceTypeById() {
        Business business = createBusinessWithCategory(10);
        ServiceType type = createServiceType(3, "Haircut", 10);
        when(serviceTypeRepository.findById(3)).thenReturn(Optional.of(type));

        ServiceType resolved = serviceTypeService.resolveOrCreateForBusiness(business, 3, null);

        assertEquals(type, resolved);
    }

    @Test
    void rejectsServiceTypeFromDifferentCategory() {
        Business business = createBusinessWithCategory(10);
        ServiceType type = createServiceType(3, "Oil Change", 20);
        when(serviceTypeRepository.findById(3)).thenReturn(Optional.of(type));

        assertThrows(
                IllegalArgumentException.class, () -> serviceTypeService.resolveOrCreateForBusiness(business, 3, null));
    }

    @Test
    void reusesExistingServiceTypeByNameIgnoreCaseInSameCategory() {
        Business business = createBusinessWithCategory(10);
        ServiceType existing = createServiceType(4, "Deep Tissue Massage", 10);
        when(serviceTypeRepository.findByNameIgnoreCase("deep tissue massage")).thenReturn(Optional.of(existing));

        ServiceType resolved =
                serviceTypeService.resolveOrCreateForBusiness(business, null, "  deep   tissue massage ");

        assertEquals(existing, resolved);
        verify(serviceTypeRepository, never()).saveAndFlush(any());
    }

    @Test
    void throwsConflictWhenServiceTypeNameExistsInAnotherCategory() {
        Business business = createBusinessWithCategory(10);
        ServiceType existing = createServiceType(4, "Consultation", 99);
        when(serviceTypeRepository.findByNameIgnoreCase("Consultation")).thenReturn(Optional.of(existing));

        assertThrows(
                DataConflictException.class,
                () -> serviceTypeService.resolveOrCreateForBusiness(business, null, "Consultation"));
    }

    @Test
    void createsNewServiceTypeWhenNameNotFound() {
        Business business = createBusinessWithCategory(10);
        when(serviceTypeRepository.findByNameIgnoreCase("Keratin Treatment")).thenReturn(Optional.empty());
        when(serviceTypeRepository.saveAndFlush(any(ServiceType.class))).thenAnswer(inv -> {
            ServiceType st = inv.getArgument(0);
            st.setId(42);
            return st;
        });

        ServiceType resolved = serviceTypeService.resolveOrCreateForBusiness(business, null, "  Keratin   Treatment ");

        assertEquals(42, resolved.getId());
        assertEquals("Keratin Treatment", resolved.getName());
        assertEquals(10, resolved.getCategory().getId());

        ArgumentCaptor<ServiceType> captor = ArgumentCaptor.forClass(ServiceType.class);
        verify(serviceTypeRepository).saveAndFlush(captor.capture());
        assertEquals("Keratin Treatment", captor.getValue().getName());
    }

    @Test
    void rejectsWhenNeitherOrBothServiceTypeFieldsProvided() {
        Business business = createBusinessWithCategory(10);

        assertThrows(
                IllegalArgumentException.class,
                () -> serviceTypeService.resolveOrCreateForBusiness(business, null, "   "));
        assertThrows(
                IllegalArgumentException.class,
                () -> serviceTypeService.resolveOrCreateForBusiness(business, 1, "Haircut"));
    }

    private Business createBusinessWithCategory(int categoryId) {
        Category category = new Category();
        category.setId(categoryId);

        Business business = new Business();
        business.setId(1);
        business.setCategory(category);
        return business;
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
