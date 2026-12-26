package com.finances.bootstrap.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finances.auth.api.TokenValidator;
import com.finances.bootstrap.web.HelloController;
import com.finances.user.api.UserCredentialsPort;
import com.finances.user.api.dto.UserCredentialsDto;
import jakarta.servlet.FilterChain;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

@ExtendWith(MockitoExtension.class)
class SecurityFilterAndHelloTest {

  @Mock private TokenValidator tokenValidator;
  @Mock private UserCredentialsPort userCredentialsPort;
  @Mock private FilterChain filterChain;

  @AfterEach
  void clearContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void shouldAuthenticateWhenBearerTokenIsPresent() throws Exception {
    SecurityFilter filter = new SecurityFilter(tokenValidator, userCredentialsPort);
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader("Authorization", "Bearer abc");
    MockHttpServletResponse response = new MockHttpServletResponse();
    when(tokenValidator.validateToken("abc")).thenReturn("u@test.com");
    when(userCredentialsPort.findCredentialsByEmail("u@test.com"))
        .thenReturn(Optional.of(new UserCredentialsDto(1L, "u@test.com", "hash")));

    filter.doFilterInternal(request, response, filterChain);

    assertNotNull(SecurityContextHolder.getContext().getAuthentication());
    verify(filterChain).doFilter(request, response);
  }

  @Test
  void shouldContinueUnauthenticatedWhenHeaderMissingOrNotBearer() throws Exception {
    SecurityFilter filter = new SecurityFilter(tokenValidator, userCredentialsPort);
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader("Authorization", "Basic xyz");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilterInternal(request, response, filterChain);
    assertNull(SecurityContextHolder.getContext().getAuthentication());

    MockHttpServletRequest noHeader = new MockHttpServletRequest();
    filter.doFilterInternal(noHeader, response, filterChain);
    assertNull(SecurityContextHolder.getContext().getAuthentication());

    assertEquals("Hello World teste!", new HelloController().hello().get("message"));
  }
}
