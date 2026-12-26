package com.finances.auth.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.finances.auth.api.dto.AuthenticationDto;
import com.finances.auth.api.dto.TokenDto;
import com.finances.auth.domain.model.IssuedToken;
import com.finances.auth.domain.port.AuthenticationGateway;
import com.finances.auth.domain.port.TokenIssuer;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AuthApplicationServiceTest {

  @Mock private AuthenticationGateway authenticationGateway;
  @Mock private TokenIssuer tokenIssuer;

  private AuthApplicationService service;

  @BeforeEach
  void setUp() {
    service = new AuthApplicationService(authenticationGateway, tokenIssuer);
  }

  @Test
  void shouldReturnTokenDtoWhenCredentialsAreValid() {
    Instant expiresAt = Instant.parse("2027-01-01T00:00:00Z");
    when(authenticationGateway.authenticate("user@test.com", "secret")).thenReturn("user@test.com");
    when(tokenIssuer.issue("user@test.com"))
        .thenReturn(new IssuedToken("jwt", "Bearer", expiresAt));

    TokenDto result = service.login(new AuthenticationDto("user@test.com", "secret"));

    assertEquals("jwt", result.accessToken());
    assertEquals("Bearer", result.tokenType());
    assertEquals(expiresAt, result.expiresIn());
  }

  @Test
  void shouldRejectInvalidIssuedTokenFields() {
    Instant now = Instant.now();
    assertThrows(IllegalArgumentException.class, () -> new IssuedToken("", "Bearer", now));
    assertThrows(IllegalArgumentException.class, () -> new IssuedToken("abc", " ", now));
    assertThrows(NullPointerException.class, () -> new IssuedToken("abc", "Bearer", null));
  }
}
