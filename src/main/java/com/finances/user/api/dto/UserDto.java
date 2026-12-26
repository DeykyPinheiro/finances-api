package com.finances.user.api.dto;

import java.time.LocalDate;

public record UserDto(Long id, String name, String email, LocalDate birthDate) {}
