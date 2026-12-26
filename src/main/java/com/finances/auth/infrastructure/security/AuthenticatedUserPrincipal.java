package com.finances.auth.infrastructure.security;

import com.finances.user.api.dto.UserCredentialsDto;
import java.io.Serial;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public class AuthenticatedUserPrincipal implements UserDetails {

  @Serial private static final long serialVersionUID = 1L;

  private final Long id;
  private final String email;
  private final String passwordHash;

  public AuthenticatedUserPrincipal(UserCredentialsDto credentials) {
    this.id = credentials.id();
    this.email = credentials.email();
    this.passwordHash = credentials.passwordHash();
  }

  public Long getId() {
    return id;
  }

  @Override
  public Collection<? extends GrantedAuthority> getAuthorities() {
    return List.of();
  }

  @Override
  public String getPassword() {
    return passwordHash;
  }

  @Override
  public String getUsername() {
    return email;
  }

  @Override
  public boolean isAccountNonExpired() {
    return true;
  }

  @Override
  public boolean isAccountNonLocked() {
    return true;
  }

  @Override
  public boolean isCredentialsNonExpired() {
    return true;
  }

  @Override
  public boolean isEnabled() {
    return true;
  }
}
