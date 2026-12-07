package com.byteforge.setorabackend.employees.model;

import com.byteforge.setorabackend.user.dtos.CreateUserRequestDto;
import jakarta.validation.Valid;

public record CreateEmployeeRequestDto(
        @Valid CreateUserRequestDto user,
        String employmentRole) {}