package com.finances.shared.api.exception;

public class EntityNotFoundException extends BusinessException {

  public EntityNotFoundException(String message) {
    super(message);
  }
}
