package com.finances.auth.infrastructure.web;

import com.finances.auth.api.JwksProvider;
import com.finances.auth.api.dto.AuthenticationDto;
import com.finances.auth.api.dto.TokenDto;
import com.finances.auth.application.AuthApplicationService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AuthController {

  private final AuthApplicationService authApplicationService;
  private final JwksProvider jwksProvider;

  public AuthController(AuthApplicationService authApplicationService, JwksProvider jwksProvider) {
    this.authApplicationService = authApplicationService;
    this.jwksProvider = jwksProvider;
  }

  @PostMapping("/login")
  public TokenDto login(@RequestBody @Valid AuthenticationDto authenticationDto) {
    return authApplicationService.login(authenticationDto);
  }

  @GetMapping("/jwks")
  public Map<String, Object> getRSAPublicKey() {
    return jwksProvider.publicKey();
  }
}
