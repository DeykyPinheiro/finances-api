package com.finances.auth.infrastructure.security;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTCreationException;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.finances.auth.api.TokenValidator;
import com.finances.auth.domain.model.IssuedToken;
import com.finances.auth.domain.port.TokenIssuer;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenAdapter implements TokenIssuer, TokenValidator {

  private static final String ISSUER = "finances-api";
  private static final Duration TOKEN_TTL = Duration.ofMinutes(1440);

  private final JwtKeyStoreAdapter keyStoreAdapter;

  public JwtTokenAdapter(JwtKeyStoreAdapter keyStoreAdapter) {
    this.keyStoreAdapter = keyStoreAdapter;
  }

  @Override
  public IssuedToken issue(String subject) {
    try {
      Algorithm algorithm =
          Algorithm.RSA256(keyStoreAdapter.getPublicKey(), keyStoreAdapter.getPrivateKey());
      Instant expiresAt = Instant.now().plus(TOKEN_TTL);
      String jwt =
          JWT.create()
              .withSubject(subject)
              .withIssuer(ISSUER)
              .withExpiresAt(expiresAt)
              .sign(algorithm);
      return new IssuedToken(jwt, "Bearer", expiresAt);
    } catch (JWTCreationException exception) {
      throw new IllegalStateException("Erro ao gerar token JWT.", exception);
    }
  }

  @Override
  public String validateToken(String token) {
    try {
      Algorithm algorithm =
          Algorithm.RSA256(keyStoreAdapter.getPublicKey(), keyStoreAdapter.getPrivateKey());
      return JWT.require(algorithm).withIssuer(ISSUER).build().verify(token).getSubject();
    } catch (JWTVerificationException exception) {
      throw new IllegalArgumentException("Token JWT inválido ou expirado.", exception);
    }
  }
}
