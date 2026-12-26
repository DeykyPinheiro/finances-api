package com.finances.auth.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record AuthenticationDto(@NotBlank @Email String email, @NotBlank String password) {}
