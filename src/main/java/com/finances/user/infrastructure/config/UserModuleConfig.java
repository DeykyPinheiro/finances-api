package com.finances.user.infrastructure.config;

import com.finances.user.application.UserApplicationService;
import com.finances.user.domain.port.PasswordHasher;
import com.finances.user.domain.port.UserRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class UserModuleConfig {

  @Bean
  public UserApplicationService userApplicationService(
      UserRepository userRepository, PasswordHasher passwordHasher) {
    return new UserApplicationService(userRepository, passwordHasher);
  }
}
