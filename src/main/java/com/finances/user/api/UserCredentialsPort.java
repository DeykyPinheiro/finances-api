package com.finances.user.api;

import com.finances.user.api.dto.UserCredentialsDto;
import java.util.Optional;

public interface UserCredentialsPort {

  Optional<UserCredentialsDto> findCredentialsByEmail(String email);
}
