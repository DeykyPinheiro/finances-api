package com.finances.auth.domain.model;

import java.time.Instant;
import java.util.Objects;

public record IssuedToken(String accessToken, String tokenType, Instant expiresIn) {

  public IssuedToken {
    if (accessToken == null || accessToken.isBlank()) {
      throw new IllegalArgumentException("Token de acesso é obrigatório.");
    }
    if (tokenType == null || tokenType.isBlank()) {
      throw new IllegalArgumentException("Tipo de token é obrigatório.");
    }
    Objects.requireNonNull(expiresIn, "Data de expiração do token é obrigatória.");
  }
}
