package com.finances.bootstrap.security;

import com.finances.auth.api.TokenValidator;
import com.finances.user.api.UserCredentialsPort;
import com.finances.user.api.dto.UserCredentialsDto;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class SecurityFilter extends OncePerRequestFilter {

  private final TokenValidator tokenValidator;
  private final UserCredentialsPort userCredentialsPort;

  public SecurityFilter(TokenValidator tokenValidator, UserCredentialsPort userCredentialsPort) {
    this.tokenValidator = tokenValidator;
    this.userCredentialsPort = userCredentialsPort;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    String token = recoverToken(request);
    if (token != null) {
      String subject = tokenValidator.validateToken(token);
      UserCredentialsDto credentials =
          userCredentialsPort.findCredentialsByEmail(subject).orElseThrow();
      var authentication = new UsernamePasswordAuthenticationToken(credentials, null, List.of());
      SecurityContextHolder.getContext().setAuthentication(authentication);
    }
    filterChain.doFilter(request, response);
  }

  private String recoverToken(HttpServletRequest request) {
    String authHeader = request.getHeader("Authorization");
    if (authHeader == null || !authHeader.startsWith("Bearer ")) {
      return null;
    }
    return authHeader.substring("Bearer ".length());
  }
}
