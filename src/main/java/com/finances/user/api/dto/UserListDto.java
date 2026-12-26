package com.finances.user.api.dto;

import java.time.LocalDate;

public record UserListDto(Long id, String name, String email, LocalDate birthDate) {}
