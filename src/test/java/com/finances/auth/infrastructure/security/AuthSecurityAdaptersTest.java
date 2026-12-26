package com.finances.auth.infrastructure.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import com.finances.auth.domain.model.IssuedToken;
import com.finances.user.api.UserCredentialsPort;
import com.finances.user.api.dto.UserCredentialsDto;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

@ExtendWith(MockitoExtension.class)
class AuthSecurityAdaptersTest {

  @Mock private UserCredentialsPort userCredentialsPort;
  @Mock private AuthenticationManager authenticationManager;
  @Mock private Authentication authentication;

  @Test
  void shouldLoadJwksAndIssueAndValidateJwt() {
    JwtKeyStoreProperties properties = new JwtKeyStoreProperties();
    properties.setJksLocation(new ClassPathResource("keys/keystore.jks"));
    properties.setPassword("dev-keystore");
    properties.setKeypairAlias("finances");

    JwtKeyStoreAdapter keyStoreAdapter = new JwtKeyStoreAdapter(properties);
    Map<String, Object> jwk = keyStoreAdapter.publicKey();
    assertEquals("finances_api", jwk.get("kid"));
    assertNotNull(jwk.get("x5t#S512"));

    JwtTokenAdapter tokenAdapter = new JwtTokenAdapter(keyStoreAdapter);
    IssuedToken issued = tokenAdapter.issue("user@test.com");
    assertEquals("Bearer", issued.tokenType());
    assertEquals("user@test.com", tokenAdapter.validateToken(issued.accessToken()));
    assertThrows(IllegalArgumentException.class, () -> tokenAdapter.validateToken("invalid.jwt"));
  }

  @Test
  void shouldLoadUserDetailsAndAuthenticate() {
    UserCredentialsDto creds = new UserCredentialsDto(1L, "user@test.com", "hash");
    when(userCredentialsPort.findCredentialsByEmail("user@test.com"))
        .thenReturn(Optional.of(creds));
    when(userCredentialsPort.findCredentialsByEmail("missing@test.com"))
        .thenReturn(Optional.empty());

    UserDetailsServiceImpl service = new UserDetailsServiceImpl(userCredentialsPort);
    UserDetails details = service.loadUserByUsername("user@test.com");
    assertEquals("user@test.com", details.getUsername());
    assertEquals("hash", details.getPassword());
    assertTrue(details.isEnabled());
    assertTrue(details.isAccountNonExpired());
    assertTrue(details.isAccountNonLocked());
    assertTrue(details.isCredentialsNonExpired());
    assertTrue(details.getAuthorities().isEmpty());
    assertEquals(1L, ((AuthenticatedUserPrincipal) details).getId());
    assertThrows(
        UsernameNotFoundException.class, () -> service.loadUserByUsername("missing@test.com"));

    UsernamePasswordAuthenticationToken token =
        new UsernamePasswordAuthenticationToken("user@test.com", "secret");
    when(authenticationManager.authenticate(token)).thenReturn(authentication);
    when(authentication.getName()).thenReturn("user@test.com");
    SpringAuthenticationAdapter gateway = new SpringAuthenticationAdapter(authenticationManager);
    assertEquals("user@test.com", gateway.authenticate("user@test.com", "secret"));
    assertFalse(gateway.authenticate("user@test.com", "secret").isBlank());
  }
}
