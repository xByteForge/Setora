package com.byteforge.setorabackend.review.dtos;

import com.byteforge.setorabackend.review.Review;

public final class ReviewMapper {

    private ReviewMapper() {}

    public static ReviewResponseDto toResponseDto(Review review) {
        var appointment = review.getAppointment();
        var service = appointment.getServiceItem();
        var employee = appointment.getEmployee();
        var user = review.getUser();
        var appointmentDate = appointment
                .getInterval()
                .getStart()
                .atZone(service.getBusiness().getTimezone())
                .toLocalDate();

        return new ReviewResponseDto(
                review.getId(),
                appointment.getId(),
                appointmentDate,
                review.getRating(),
                review.getContent(),
                review.getPublishedAt(),
                user.getId(),
                user.getName(),
                service.getId(),
                service.getName(),
                employee.getId(),
                employee.getUser().getName());
    }
}
