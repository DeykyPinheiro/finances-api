package com.finances.auth.application;

import com.finances.auth.api.dto.AuthenticationDto;
import com.finances.auth.api.dto.TokenDto;
import com.finances.auth.domain.model.IssuedToken;
import com.finances.auth.domain.port.AuthenticationGateway;
import com.finances.auth.domain.port.TokenIssuer;

public class AuthApplicationService {

  private final AuthenticationGateway authenticationGateway;
  private final TokenIssuer tokenIssuer;

  public AuthApplicationService(
      AuthenticationGateway authenticationGateway, TokenIssuer tokenIssuer) {
    this.authenticationGateway = authenticationGateway;
    this.tokenIssuer = tokenIssuer;
  }

  public TokenDto login(AuthenticationDto authenticationDto) {
    String subject =
        authenticationGateway.authenticate(authenticationDto.email(), authenticationDto.password());
    IssuedToken token = tokenIssuer.issue(subject);
    return new TokenDto(token.accessToken(), token.tokenType(), token.expiresIn());
  }
}
