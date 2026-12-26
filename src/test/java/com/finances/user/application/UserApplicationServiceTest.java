package com.finances.user.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finances.shared.api.pagination.PageQuery;
import com.finances.shared.api.pagination.PageResult;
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
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UserApplicationServiceTest {

  @Mock private UserRepository userRepository;
  @Mock private PasswordHasher passwordHasher;

  private UserApplicationService service;

  @BeforeEach
  void setUp() {
    service = new UserApplicationService(userRepository, passwordHasher);
  }

  @Test
  void shouldSaveUserWithEncodedPassword() {
    LocalDate birth = LocalDate.of(1990, 1, 1);
    UserSaveDto request = new UserSaveDto("Deyky", "123456", "teste@teste.com", birth);
    User saved =
        User.reconstitute(1L, "Deyky", new Email("teste@teste.com"), "encoded", birth, null, null);
    when(passwordHasher.encode("123456")).thenReturn("encoded");
    when(userRepository.save(any(User.class))).thenReturn(saved);

    UserDto result = service.save(request);

    assertEquals(new UserDto(1L, "Deyky", "teste@teste.com", birth), result);
  }

  @Test
  void shouldListUsersPaginated() {
    LocalDate birth = LocalDate.of(1990, 1, 1);
    User user =
        User.reconstitute(1L, "Deyky", new Email("teste@teste.com"), "encoded", birth, null, null);
    PageQuery query = new PageQuery(0, 20);
    when(userRepository.findAll(query)).thenReturn(new PageResult<>(List.of(user), 0, 20, 1, 1));

    PageResult<UserListDto> result = service.list(query);

    assertEquals(1, result.content().size());
    assertEquals("teste@teste.com", result.content().get(0).email());
  }

  @Test
  void shouldFindAndDeleteUserById() {
    LocalDate birth = LocalDate.of(1990, 1, 1);
    User user =
        User.reconstitute(1L, "Deyky", new Email("teste@teste.com"), "encoded", birth, null, null);
    when(userRepository.findById(1L)).thenReturn(Optional.of(user));

    assertEquals(1L, service.findById(1L).id());
    service.delete(1L);
    verify(userRepository).delete(user);
  }

  @Test
  void shouldThrowWhenUserNotFound() {
    when(userRepository.findById(99L)).thenReturn(Optional.empty());
    assertThrows(UserNotFoundException.class, () -> service.findById(99L));
    assertThrows(UserNotFoundException.class, () -> service.delete(99L));
    assertThrows(
        UserNotFoundException.class, () -> service.update(99L, new UserUpdateDto("X", null, null)));
  }

  @Test
  void shouldUpdateUserProfile() {
    LocalDate birth = LocalDate.of(1990, 1, 1);
    User existing =
        User.reconstitute(1L, "Old", new Email("old@test.com"), "hash", birth, null, null);
    when(userRepository.findById(1L)).thenReturn(Optional.of(existing));
    when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

    UserDto updated = service.update(1L, new UserUpdateDto("New", "new@test.com", null));
    assertEquals("New", updated.name());
    assertEquals("new@test.com", updated.email());

    UserDto updatedNameOnly = service.update(1L, new UserUpdateDto("OnlyName", null, null));
    assertEquals("OnlyName", updatedNameOnly.name());
    assertEquals("new@test.com", updatedNameOnly.email());
  }

  @Test
  void shouldFindCredentialsByEmailAndHandleBlank() {
    LocalDate birth = LocalDate.of(1990, 1, 1);
    User user = User.reconstitute(1L, "Deyky", new Email("d@test.com"), "hash", birth, null, null);
    when(userRepository.findByEmail(new Email("d@test.com"))).thenReturn(Optional.of(user));

    assertTrue(service.findCredentialsByEmail("").isEmpty());
    assertTrue(service.findCredentialsByEmail(null).isEmpty());
    Optional<UserCredentialsDto> found = service.findCredentialsByEmail("d@test.com");
    assertTrue(found.isPresent());
    assertEquals("hash", found.get().passwordHash());
  }
}
