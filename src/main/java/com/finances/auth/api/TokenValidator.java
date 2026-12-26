package com.finances.auth.api;

public interface TokenValidator {

  String validateToken(String token);
}
