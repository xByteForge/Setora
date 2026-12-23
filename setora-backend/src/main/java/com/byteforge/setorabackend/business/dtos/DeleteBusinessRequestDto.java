package com.byteforge.setorabackend.business.dtos;

import jakarta.validation.constraints.NotBlank;

public record DeleteBusinessRequestDto(
        @NotBlank(message = "Current password is required") String currentPassword) {}
