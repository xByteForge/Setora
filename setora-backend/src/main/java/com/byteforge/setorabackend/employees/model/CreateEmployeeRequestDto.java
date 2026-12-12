package com.byteforge.setorabackend.employees.model;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CreateEmployeeRequestDto(@NotNull @Positive Integer userId, String employmentRole) {}
