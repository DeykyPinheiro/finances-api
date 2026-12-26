package com.finances.auth.infrastructure.security;

import com.finances.auth.domain.port.AuthenticationGateway;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
public class SpringAuthenticationAdapter implements AuthenticationGateway {

  private final AuthenticationManager authenticationManager;

  public SpringAuthenticationAdapter(AuthenticationManager authenticationManager) {
    this.authenticationManager = authenticationManager;
  }

  @Override
  public String authenticate(String email, String password) {
    UsernamePasswordAuthenticationToken credentials =
        new UsernamePasswordAuthenticationToken(email, password);
    Authentication authentication = authenticationManager.authenticate(credentials);
    return authentication.getName();
  }
}
