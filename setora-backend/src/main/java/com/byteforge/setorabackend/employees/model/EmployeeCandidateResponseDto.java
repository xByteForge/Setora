package com.byteforge.setorabackend.employees.model;

public record EmployeeCandidateResponseDto(
        int userId,
        String name,
        String emailHint
) {
}
