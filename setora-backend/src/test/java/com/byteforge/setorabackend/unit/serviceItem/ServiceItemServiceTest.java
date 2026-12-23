package com.byteforge.setorabackend.unit.serviceItem;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.byteforge.setorabackend.appointment.PaymentMethod;
import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.business.repository.BusinessRepository;
import com.byteforge.setorabackend.serviceItem.dtos.SaveServiceRequestDto;
import com.byteforge.setorabackend.serviceItem.dtos.ServiceResponseDto;
import com.byteforge.setorabackend.serviceItem.dtos.ServiceTypeDto;
import com.byteforge.setorabackend.serviceItem.mapper.ServiceItemMapper;
import com.byteforge.setorabackend.serviceItem.model.ServiceItem;
import com.byteforge.setorabackend.serviceItem.model.ServiceType;
import com.byteforge.setorabackend.serviceItem.repository.ServiceItemRepository;
import com.byteforge.setorabackend.serviceItem.service.ServiceItemService;
import com.byteforge.setorabackend.serviceItem.service.ServiceTypeService;
import com.byteforge.setorabackend.user.User;
import jakarta.persistence.EntityNotFoundException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ServiceItemServiceTest {

    @Mock
    private ServiceItemRepository serviceItemRepository;

    @Mock
    private BusinessRepository businessRepository;

    @Mock
    private ServiceTypeService serviceTypeService;

    @Mock
    private ServiceItemMapper serviceItemMapper;

    @InjectMocks
    private ServiceItemService serviceItemService;

    @Test
    void returnsServiceWhenExists() {
        ServiceItem item = createService(1, 10, "Haircut", 30, BigDecimal.valueOf(50.0));
        when(serviceItemRepository.findById(1)).thenReturn(Optional.of(item));

        ServiceItem result = serviceItemService.findById(1);

        assertNotNull(result);
        assertEquals(1, result.getId());
        assertEquals("Haircut", result.getName());
        verify(serviceItemRepository).findById(1);
    }

    @Test
    void throwsNotFoundWhenServiceMissing() {
        when(serviceItemRepository.findById(99)).thenReturn(Optional.empty());

        EntityNotFoundException ex = assertThrows(EntityNotFoundException.class, () -> serviceItemService.findById(99));
        assertEquals("Service not found", ex.getMessage());
        verify(serviceItemRepository).findById(99);
    }

    @Test
    void returnsServicesForBusiness() {
        int businessId = 10;
        ServiceItem item1 = createService(101, businessId, "Haircut", 30, BigDecimal.valueOf(50.0));
        ServiceItem item2 = createService(102, businessId, "Beard Trim", 20, BigDecimal.valueOf(30.0));

        ServiceResponseDto dto1 = new ServiceResponseDto(
                101, businessId, "Haircut", "Desc", null, BigDecimal.valueOf(50.0), 30, true, PaymentMethod.PHYSICAL);
        ServiceResponseDto dto2 = new ServiceResponseDto(
                102,
                businessId,
                "Beard Trim",
                "Desc",
                null,
                BigDecimal.valueOf(30.0),
                20,
                true,
                PaymentMethod.PHYSICAL);

        when(serviceItemRepository.findByBusinessId(businessId)).thenReturn(List.of(item1, item2));
        when(serviceItemMapper.toResponseDto(item1)).thenReturn(dto1);
        when(serviceItemMapper.toResponseDto(item2)).thenReturn(dto2);

        List<ServiceResponseDto> result = serviceItemService.getServicesByBusinessId(businessId);

        assertEquals(2, result.size());
        assertEquals(dto1, result.get(0));
        assertEquals(dto2, result.get(1));
        verify(serviceItemRepository).findByBusinessId(businessId);
        verify(serviceItemMapper).toResponseDto(item1);
        verify(serviceItemMapper).toResponseDto(item2);
    }

    @Test
    void returnsEmptyListWhenNoServicesForBusiness() {
        int businessId = 99;
        when(serviceItemRepository.findByBusinessId(businessId)).thenReturn(List.of());

        List<ServiceResponseDto> result = serviceItemService.getServicesByBusinessId(businessId);

        assertTrue(result.isEmpty());
        verify(serviceItemRepository).findByBusinessId(businessId);
        verifyNoInteractions(serviceItemMapper);
    }

    @Test
    void createsServiceWithResolvedServiceType() {
        User owner = new User();
        owner.setId(7);

        Business business = new Business();
        business.setId(10);
        business.setOwner(owner);

        ServiceType resolvedType = new ServiceType();
        resolvedType.setId(5);
        resolvedType.setName("Haircut");

        SaveServiceRequestDto request = new SaveServiceRequestDto(
                "Classic Haircut", "Wash and cut", BigDecimal.valueOf(80), 45, true, PaymentMethod.PHYSICAL, 5, null);

        ServiceResponseDto expectedDto = new ServiceResponseDto(
                100,
                10,
                "Classic Haircut",
                "Wash and cut",
                new ServiceTypeDto(5, "Haircut", 1),
                BigDecimal.valueOf(80),
                45,
                true,
                PaymentMethod.PHYSICAL);

        when(businessRepository.findById(10)).thenReturn(Optional.of(business));
        when(serviceTypeService.resolveOrCreateForBusiness(business, 5, null)).thenReturn(resolvedType);
        when(serviceItemRepository.saveAndFlush(any(ServiceItem.class))).thenAnswer(inv -> {
            ServiceItem item = inv.getArgument(0);
            item.setId(100);
            return item;
        });
        when(serviceItemMapper.toResponseDto(any(ServiceItem.class))).thenReturn(expectedDto);

        ServiceResponseDto result = serviceItemService.createService(10, 7, request);

        assertEquals(expectedDto, result);
        ArgumentCaptor<ServiceItem> captor = ArgumentCaptor.forClass(ServiceItem.class);
        verify(serviceItemRepository).saveAndFlush(captor.capture());
        assertEquals(resolvedType, captor.getValue().getServiceType());
    }

    @Test
    void updatesServiceWithNewServiceTypeName() {
        User owner = new User();
        owner.setId(7);

        Business business = new Business();
        business.setId(10);
        business.setOwner(owner);

        ServiceItem existing = createService(101, 10, "Old Name", 30, BigDecimal.valueOf(50));

        ServiceType newType = new ServiceType();
        newType.setId(9);
        newType.setName("Skin Fade");

        SaveServiceRequestDto request = new SaveServiceRequestDto(
                "Skin Fade",
                "Precision fade",
                BigDecimal.valueOf(90),
                40,
                true,
                PaymentMethod.ONLINE,
                null,
                "Skin Fade");

        ServiceResponseDto expectedDto = new ServiceResponseDto(
                101,
                10,
                "Skin Fade",
                "Precision fade",
                new ServiceTypeDto(9, "Skin Fade", 1),
                BigDecimal.valueOf(90),
                40,
                true,
                PaymentMethod.ONLINE);

        when(businessRepository.findById(10)).thenReturn(Optional.of(business));
        when(serviceItemRepository.findByIdAndBusinessId(101, 10)).thenReturn(Optional.of(existing));
        when(serviceTypeService.resolveOrCreateForBusiness(business, null, "Skin Fade"))
                .thenReturn(newType);
        when(serviceItemRepository.saveAndFlush(existing)).thenReturn(existing);
        when(serviceItemMapper.toResponseDto(existing)).thenReturn(expectedDto);

        ServiceResponseDto result = serviceItemService.updateService(10, 101, 7, request);

        assertEquals(expectedDto, result);
        assertEquals(newType, existing.getServiceType());
        assertEquals("Skin Fade", existing.getName());
    }

    private ServiceItem createService(int id, int businessId, String name, int duration, BigDecimal price) {
        Business business = new Business();
        business.setId(businessId);

        ServiceItem item = new ServiceItem();
        item.setId(id);
        item.setBusiness(business);
        item.setName(name);
        item.setDurationMinutes(duration);
        item.setPrice(price);
        return item;
    }
}
