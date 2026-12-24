package com.finances.domain.dto.user;

import com.finances.domain.model.User;
import java.util.Date;
import org.springframework.format.annotation.DateTimeFormat;

public record UserDto(Long id, String name, String email, @DateTimeFormat Date birthDate) {

  public UserDto(User user) {
    this(user.getId(), user.getName(), user.getEmail(), user.getBirthDate());
  }
}
