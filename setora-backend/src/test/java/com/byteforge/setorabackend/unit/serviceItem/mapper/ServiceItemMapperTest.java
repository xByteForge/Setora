package com.byteforge.setorabackend.serviceItem.mapper;

import static org.junit.jupiter.api.Assertions.*;

import com.byteforge.setorabackend.appointment.PaymentMethod;
import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.business.model.Category;
import com.byteforge.setorabackend.serviceItem.dtos.ServiceResponseDto;
import com.byteforge.setorabackend.serviceItem.dtos.ServiceTypeDto;
import com.byteforge.setorabackend.serviceItem.model.ServiceItem;
import com.byteforge.setorabackend.serviceItem.model.ServiceType;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class ServiceItemMapperTest {

    private final ServiceItemMapper mapper = new ServiceItemMapper();

    @Test
    void mapsServiceItemToResponseDto() {
        Business business = new Business();
        business.setId(10);

        Category category = new Category();
        category.setId(3);

        ServiceType type = new ServiceType();
        type.setId(7);
        type.setName("Hair");
        type.setCategory(category);

        ServiceItem item = createServiceItem(1, business, type, "Haircut");

        ServiceResponseDto dto = mapper.toResponseDto(item);

        assertNotNull(dto);
        assertEquals(1, dto.id());
        assertEquals(10, dto.businessId());
        assertEquals("Haircut", dto.name());
        assertEquals("Classic haircut", dto.description());
        assertEquals(new BigDecimal("50.00"), dto.price());
        assertEquals(30, dto.durationMinutes());
        assertTrue(dto.active());
        assertEquals(PaymentMethod.PHYSICAL, dto.paymentMethod());
        assertNotNull(dto.type());
        assertEquals(7, dto.type().id());
        assertEquals("Hair", dto.type().name());
        assertEquals(3, dto.type().categoryId());
    }

    @Test
    void mapsServiceItemWithoutType() {
        Business business = new Business();
        business.setId(10);
        ServiceItem item = createServiceItem(2, business, null, "Beard");

        ServiceResponseDto dto = mapper.toResponseDto(item);

        assertNotNull(dto);
        assertNull(dto.type());
    }

    @Test
    void mapsListAndHandlesNullList() {
        assertTrue(mapper.toResponseDtoList(null).isEmpty());

        Business business = new Business();
        business.setId(10);
        ServiceItem item = createServiceItem(1, business, null, "Haircut");

        List<ServiceResponseDto> result = mapper.toResponseDtoList(List.of(item));

        assertEquals(1, result.size());
        assertEquals("Haircut", result.getFirst().name());
    }

    @Test
    void returnsNullForNullServiceType() {
        ServiceTypeDto dto = mapper.toServiceTypeDto(null);
        assertNull(dto);
    }

    private ServiceItem createServiceItem(int id, Business business, ServiceType type, String name) {
        ServiceItem item = new ServiceItem();
        item.setId(id);
        item.setBusiness(business);
        item.setServiceType(type);
        item.setName(name);
        item.setDescription("Classic haircut");
        item.setPrice(new BigDecimal("50.00"));
        item.setDurationMinutes(30);
        item.setActive(true);
        item.setPaymentMethod(PaymentMethod.PHYSICAL);
        return item;
    }
}
