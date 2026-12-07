package com.byteforge.setorabackend.employees.model;

import com.byteforge.setorabackend.auth.dtos.CreateUserRequestDto;
import jakarta.validation.Valid;

public record CreateEmployeeRequestDto(
        @Valid CreateUserRequestDto user,
        String employmentRole) {}