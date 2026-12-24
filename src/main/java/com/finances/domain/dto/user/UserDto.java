package com.finances.domain.dto.user;

import com.finances.domain.model.User;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

public record UserDto(
    Long id,
    String name,
    String email,
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate birthDate) {

  public UserDto(User user) {
    this(user.getId(), user.getName(), user.getEmail(), user.getBirthDate());
  }
}
