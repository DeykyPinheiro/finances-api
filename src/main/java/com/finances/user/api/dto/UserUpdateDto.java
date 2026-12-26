package com.finances.user.api.dto;

import java.time.LocalDate;

public record UserUpdateDto(String name, String email, LocalDate birthDate) {}
