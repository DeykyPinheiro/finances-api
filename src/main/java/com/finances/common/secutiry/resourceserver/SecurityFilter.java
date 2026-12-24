package com.finances.common.secutiry.resourceserver;

import com.finances.domain.repository.UserRepository;
import com.finances.domain.service.TokenService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

// TODO
// configure user tokenJWT

@Component
public class SecurityFilter extends OncePerRequestFilter {

  private TokenService tokenService;

  private UserRepository userRepository;

  @Autowired
  public SecurityFilter(TokenService tokenService, UserRepository userRepository) {
    this.userRepository = userRepository;
    this.tokenService = tokenService;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    String token = this.recoverToken(request);

    if (token != null) {
      String subject = tokenService.validateToken(token);
      UserDetails user = userRepository.findUserByEmail(subject).orElseThrow();

      var authentication =
          new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
      SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    filterChain.doFilter(request, response);
  }

  private String recoverToken(HttpServletRequest request) {
    String authHeader = request.getHeader("Authorization");

    if (authHeader == null) {
      return null;
    }
    return authHeader.replace("Bearer ", "");
  }
}
