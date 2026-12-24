package com.finances.domain.dto.user;

import java.util.Date;
import org.springframework.format.annotation.DateTimeFormat;

public record UserUpdateDto(String name, String email, @DateTimeFormat Date birthDate) {}
