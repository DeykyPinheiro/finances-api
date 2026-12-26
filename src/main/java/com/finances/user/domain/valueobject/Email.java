package com.finances.user.domain.valueobject;

import java.util.Objects;
import java.util.regex.Pattern;

public record Email(String value) {

  private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

  public Email {
    Objects.requireNonNull(value, "E-mail é obrigatório.");
    String normalized = value.trim().toLowerCase(java.util.Locale.ROOT);
    if (normalized.isEmpty() || !EMAIL_PATTERN.matcher(normalized).matches()) {
      throw new IllegalArgumentException("Formato de e-mail inválido.");
    }
    value = normalized;
  }
}
