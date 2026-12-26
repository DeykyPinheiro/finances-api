package com.finances.user.api.exception;

import com.finances.shared.api.exception.EntityNotFoundException;

public class UserNotFoundException extends EntityNotFoundException {

  public UserNotFoundException(String message) {
    super(message);
  }

  public UserNotFoundException(Long userId) {
    this(String.format("Não existe um cadastro de usuario com código %d", userId));
  }
}
