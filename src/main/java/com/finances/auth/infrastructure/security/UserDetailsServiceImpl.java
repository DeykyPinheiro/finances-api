package com.finances.auth.infrastructure.security;

import com.finances.user.api.UserCredentialsPort;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class UserDetailsServiceImpl implements UserDetailsService {

  private final UserCredentialsPort userCredentialsPort;

  public UserDetailsServiceImpl(UserCredentialsPort userCredentialsPort) {
    this.userCredentialsPort = userCredentialsPort;
  }

  @Override
  public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
    return userCredentialsPort
        .findCredentialsByEmail(email)
        .map(AuthenticatedUserPrincipal::new)
        .orElseThrow(
            () -> new UsernameNotFoundException(String.format("email: %s não encontrado", email)));
  }
}
