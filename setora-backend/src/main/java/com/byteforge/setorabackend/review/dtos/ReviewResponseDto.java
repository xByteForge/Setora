package com.byteforge.setorabackend.review.dtos;

import java.time.Instant;
import java.time.LocalDate;

public record ReviewResponseDto(
        int id,
        int appointmentId,
        LocalDate appointmentDate,
        int rating,
        String content,
        Instant publishedAt,
        int userId,
        String userName,
        int serviceId,
        String serviceName,
        int employeeId,
        String employeeName) {}
