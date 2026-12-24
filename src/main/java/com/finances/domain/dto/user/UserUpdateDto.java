package com.finances.domain.dto.user;

import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

public record UserUpdateDto(
    String name,
    String email,
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate birthDate) {}
