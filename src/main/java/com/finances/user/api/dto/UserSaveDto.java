package com.finances.user.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record UserSaveDto(
    @NotBlank String name,
    @NotBlank String password,
    @Email @NotBlank String email,
    @NotNull LocalDate birthDate) {}
