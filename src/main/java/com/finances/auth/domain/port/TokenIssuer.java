package com.finances.auth.domain.port;

import com.finances.auth.domain.model.IssuedToken;

public interface TokenIssuer {

  IssuedToken issue(String subject);
}
