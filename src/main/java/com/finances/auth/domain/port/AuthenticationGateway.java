package com.finances.auth.domain.port;

public interface AuthenticationGateway {

  String authenticate(String email, String password);
}
