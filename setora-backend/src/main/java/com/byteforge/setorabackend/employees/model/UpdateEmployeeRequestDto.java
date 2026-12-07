package com.byteforge.setorabackend.employees.model;

import com.byteforge.setorabackend.user.dtos.UpdateUserRequestDto;
import jakarta.validation.Valid;

public record UpdateEmployeeRequestDto(
        @Valid UpdateUserRequestDto user,
        String employmentRole,
        Boolean active) {}
