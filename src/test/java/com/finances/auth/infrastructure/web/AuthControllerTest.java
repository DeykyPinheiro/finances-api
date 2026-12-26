package com.finances.auth.infrastructure.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finances.auth.api.JwksProvider;
import com.finances.auth.api.dto.AuthenticationDto;
import com.finances.auth.api.dto.TokenDto;
import com.finances.auth.application.AuthApplicationService;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

  @Mock private AuthApplicationService authApplicationService;
  @Mock private JwksProvider jwksProvider;

  private MockMvc mockMvc;
  private ObjectMapper objectMapper;

  @BeforeEach
  void setUp() {
    objectMapper = new ObjectMapper().findAndRegisterModules();
    mockMvc =
        MockMvcBuilders.standaloneSetup(new AuthController(authApplicationService, jwksProvider))
            .build();
  }

  @Test
  void shouldLoginAndExposeJwks() throws Exception {
    when(authApplicationService.login(any(AuthenticationDto.class)))
        .thenReturn(new TokenDto("jwt", "Bearer", Instant.parse("2027-01-01T00:00:00Z")));
    when(jwksProvider.publicKey()).thenReturn(Map.of("kid", "finances_api"));

    mockMvc
        .perform(
            post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        new AuthenticationDto("user@test.com", "secret"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.accessToken").value("jwt"));

    mockMvc
        .perform(get("/auth/jwks"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.kid").value("finances_api"));
  }
}
