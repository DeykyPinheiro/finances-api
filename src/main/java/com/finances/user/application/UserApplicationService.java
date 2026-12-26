package com.finances.user.application;

import com.finances.shared.api.pagination.PageQuery;
import com.finances.shared.api.pagination.PageResult;
import com.finances.user.api.UserCredentialsPort;
import com.finances.user.api.dto.UserCredentialsDto;
import com.finances.user.api.dto.UserDto;
import com.finances.user.api.dto.UserListDto;
import com.finances.user.api.dto.UserSaveDto;
import com.finances.user.api.dto.UserUpdateDto;
import com.finances.user.api.exception.UserNotFoundException;
import com.finances.user.domain.model.User;
import com.finances.user.domain.port.PasswordHasher;
import com.finances.user.domain.port.UserRepository;
import com.finances.user.domain.valueobject.Email;
import java.util.Optional;

public class UserApplicationService implements UserCredentialsPort {

  private final UserRepository userRepository;
  private final PasswordHasher passwordHasher;

  public UserApplicationService(UserRepository userRepository, PasswordHasher passwordHasher) {
    this.userRepository = userRepository;
    this.passwordHasher = passwordHasher;
  }

  public UserDto save(UserSaveDto userDto) {
    String encodedPassword = passwordHasher.encode(userDto.password());
    User user =
        User.create(
            userDto.name(), new Email(userDto.email()), encodedPassword, userDto.birthDate());
    User saved = userRepository.save(user);
    return toUserDto(saved);
  }

  public PageResult<UserListDto> list(PageQuery pageQuery) {
    return userRepository
        .findAll(pageQuery)
        .map(
            user ->
                new UserListDto(
                    user.getId(), user.getName(), user.getEmail().value(), user.getBirthDate()));
  }

  public UserDto findById(Long userId) {
    return toUserDto(findEntityById(userId));
  }

  public void delete(Long userId) {
    User user = findEntityById(userId);
    userRepository.delete(user);
  }

  public UserDto update(Long userId, UserUpdateDto userDto) {
    User user = findEntityById(userId);
    Email newEmail = userDto.email() == null ? null : new Email(userDto.email());
    user.updateProfile(userDto.name(), newEmail, userDto.birthDate());
    User saved = userRepository.save(user);
    return toUserDto(saved);
  }

  @Override
  public Optional<UserCredentialsDto> findCredentialsByEmail(String email) {
    if (email == null || email.isBlank()) {
      return Optional.empty();
    }
    return userRepository
        .findByEmail(new Email(email))
        .map(
            user ->
                new UserCredentialsDto(
                    user.getId(), user.getEmail().value(), user.getPasswordHash()));
  }

  private User findEntityById(Long userId) {
    return userRepository.findById(userId).orElseThrow(() -> new UserNotFoundException(userId));
  }

  private static UserDto toUserDto(User user) {
    return new UserDto(user.getId(), user.getName(), user.getEmail().value(), user.getBirthDate());
  }
}
