package com.finances.user.domain.port;

public interface PasswordHasher {

  String encode(String rawPassword);
}
