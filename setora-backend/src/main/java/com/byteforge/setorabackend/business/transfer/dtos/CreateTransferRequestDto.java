package com.byteforge.setorabackend.business.transfer.dtos;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** @param email the email of the user who should become the new owner */
public record CreateTransferRequestDto(@NotBlank @Email String email) {}
