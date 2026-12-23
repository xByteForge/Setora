package com.byteforge.setorabackend.serviceItem.dtos;

import com.byteforge.setorabackend.appointment.PaymentMethod;
import java.math.BigDecimal;

public record SaveServiceRequestDto(
        String name,
        String description,
        BigDecimal price,
        int durationMinutes,
        Boolean active,
        PaymentMethod paymentMethod,
        Integer serviceTypeId,
        String serviceTypeName) {}
