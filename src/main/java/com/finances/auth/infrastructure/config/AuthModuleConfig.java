package com.finances.auth.infrastructure.config;

import com.finances.auth.application.AuthApplicationService;
import com.finances.auth.domain.port.AuthenticationGateway;
import com.finances.auth.domain.port.TokenIssuer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AuthModuleConfig {

  @Bean
  public AuthApplicationService authApplicationService(
      AuthenticationGateway authenticationGateway, TokenIssuer tokenIssuer) {
    return new AuthApplicationService(authenticationGateway, tokenIssuer);
  }
}
