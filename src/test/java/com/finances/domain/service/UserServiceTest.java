package com.finances.domain.service;

import com.finances.domain.dto.user.UserDto;
import com.finances.domain.dto.user.UserListDto;
import com.finances.domain.dto.user.UserSaveDto;
import com.finances.domain.dto.user.UserUpdateDto;
import com.finances.domain.exception.UserNotFoundException;
import com.finances.domain.model.User;
import com.finances.domain.repository.UserRepository;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.modelmapper.ModelMapper;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

// @AutoConfigureMockMvc
@SpringBootTest
@ActiveProfiles("test")
class UserServiceTest {

  @InjectMocks private UserService userService;

  @Mock private UserRepository userRepository;

  @Mock private ModelMapper modelMapper;

  @Mock private PasswordEncoder passwordEncoder;

  //    @BeforeEach
  //    void setUp() {
  //        userService = new UserService(userRepository, modelMapper, passwordEncoder);
  //    }

  @Test
  void shouldReturnUserDto_WhenSaveCorrectly() {
    Long userId = 1L;
    LocalDate date = LocalDate.now();
    User userSaveRepositoryDto = new User(userId, "Deyky", "123456", "teste@teste.com", date);
    UserDto userExpectedServiceDto = new UserDto(userId, "Deyky", "teste@teste.com", date);
    Mockito.when(userRepository.save(Mockito.any(User.class))).thenReturn(userSaveRepositoryDto);
    UserSaveDto userSaveServicedto = new UserSaveDto("Deyky", "123456", "teste@teste.com", date);

    UserDto userResposeDto = userService.save(userSaveServicedto);

    Assertions.assertEquals(userExpectedServiceDto, userResposeDto);
  }

  @Test
  void shouldReturnNullPointerException_WhenCreateUserWithoutPassword() {
    LocalDate date = LocalDate.now();
    UserSaveDto userSaveServicedto = new UserSaveDto("Deyky", "", "teste@teste.com", date);

    NullPointerException error =
        Assertions.assertThrows(
            NullPointerException.class,
            () -> {
              userService.save(userSaveServicedto);
            });

    Assertions.assertTrue(error instanceof NullPointerException);
  }

  @Test
  void shouldReturnNullPointerException_WhenCreateUserWithoutName() {
    LocalDate date = LocalDate.now();
    UserSaveDto userSaveServicedto = new UserSaveDto("", "123456", "teste@teste.com", date);

    NullPointerException error =
        Assertions.assertThrows(
            NullPointerException.class,
            () -> {
              userService.save(userSaveServicedto);
            });

    Assertions.assertTrue(error instanceof NullPointerException);
  }

  @Test
  void shouldReturnNullPointerException_WhenCreateUserWithoutEmail() {
    LocalDate date = LocalDate.now();
    UserSaveDto userSaveServicedto = new UserSaveDto("deyky", "123456", "", date);

    NullPointerException error =
        Assertions.assertThrows(
            NullPointerException.class,
            () -> {
              userService.save(userSaveServicedto);
            });

    Assertions.assertTrue(error instanceof NullPointerException);
  }

  @Test
  void shouldReturnNullPointerException_WhenCreateUserWithInvalidEmail() {
    LocalDate date = LocalDate.now();
    UserSaveDto userSaveServicedto = new UserSaveDto("deyky", "123456", "testeteste.com", date);

    NullPointerException error =
        Assertions.assertThrows(
            NullPointerException.class,
            () -> {
              userService.save(userSaveServicedto);
            });

    Assertions.assertTrue(error instanceof NullPointerException);
  }

  @Test
  void shouldReturnNullPointerException_WhenCreateUserWithDate() {
    UserSaveDto userSaveServicedto = new UserSaveDto("deyky", "123456", "testeteste.com", null);

    NullPointerException error =
        Assertions.assertThrows(
            NullPointerException.class,
            () -> {
              userService.save(userSaveServicedto);
            });

    Assertions.assertTrue(error instanceof NullPointerException);
  }

  @Test
  void shouldReturnListUserDto_WhenListCorrectly() {
    Long userId = 1L;
    LocalDate date = LocalDate.now();
    User user = new User(userId, "Deyky", "123456", "teste@teste.com", date);
    Pageable pageable = PageRequest.of(0, 20);
    Page<User> pageUsers = new PageImpl<>(List.of(user));
    Mockito.when(userRepository.findAll(pageable)).thenReturn(pageUsers);
    Page<UserListDto> ExpectedPage = new PageImpl<>(List.of(new UserListDto(user)));

    Page<UserListDto> pageRespose = userService.list(pageable);

    Assertions.assertEquals(ExpectedPage, pageRespose);
  }

  @Test
  void shouldReturnUserDto_WhenFindByUserWithValidId() {
    Long userId = 1L;
    LocalDate date = LocalDate.now();
    User user = new User(userId, "Deyky", "123456", "teste@teste.com", date);
    UserDto userExpected = new UserDto(userId, "Deyky", "teste@teste.com", date);
    Mockito.when(userRepository.findById(userId)).thenReturn(Optional.of(user));

    UserDto userDto = userService.findById(userId);

    Assertions.assertEquals(userExpected, userDto);
  }

  @Test
  void shouldReturnUserNotFound_WhenFindByUserWithInvalidId() {
    Long userId = 1L;
    LocalDate date = LocalDate.now();
    User user = new User(userId, "Deyky", "123456", "teste@teste.com", date);
    Mockito.when(userRepository.findById(userId)).thenThrow(new UserNotFoundException(userId));

    UserNotFoundException error =
        Assertions.assertThrows(
            UserNotFoundException.class,
            () -> {
              userService.findById(userId);
            });

    Assertions.assertTrue(error instanceof UserNotFoundException);
  }

  @Test
  void shouldDelete_WhenUseValidId() {
    Long userId = 1L;
    User user = new User(userId);
    Mockito.when(userRepository.findById(userId)).thenReturn(Optional.of(user));
    Mockito.doNothing().when(userRepository).delete(user);

    userService.delete(userId);

    Mockito.verify(userRepository).delete(user);
  }

  @Test
  void shouldReturnUserNotFound_WhenUseInvalidId() {
    Long userId = 1L;
    Mockito.when(userRepository.findById(userId)).thenThrow(new UserNotFoundException(userId));

    UserNotFoundException error =
        Assertions.assertThrows(
            UserNotFoundException.class,
            () -> {
              userService.delete(userId);
            });

    Assertions.assertTrue(error instanceof UserNotFoundException);
  }

  //    @Test
  //    void shouldReturnUserDto_WhenUpdateCorrectly() {
  //        Long userId = 1L;
  //        LocalDate date = LocalDate.now();
  //
  //        User user = new User(userId, "Deyky", "123456", "deyky@teste.com", date);
  //        UserUpdateDto userUpdateDto = new UserUpdateDto("janbrolhando",
  // "janbrolhando@teste.com", date);
  //        User userMapperRespose = new User(userUpdateDto);
  //        UserDto userExpected = new UserDto(userId, "janbrolhando", "janbrolhando@teste.com",
  // date);
  //
  //        Mockito.doReturn(userMapperRespose).when(modelMapper).map(new User(userUpdateDto),
  // user);
  //        Mockito.when(userRepository.findById(userId)).thenReturn(Optional.of(user));
  //        Mockito.doNothing().when(modelMapper).map(new User(userUpdateDto), user);
  //
  //        UserDto userResponseDto = userService.update(userId, userUpdateDto);
  //
  //        Assertions.assertEquals(userExpected, userResponseDto);
  //        Mockito.verify(modelMapper).map(new User(userUpdateDto), user);
  //    }

  @Test
  void shouldReturnUserDto_WhenUpdateCorrectly() {
    //        cenario
    final long userId = 1L;
    LocalDate date = LocalDate.now();

    User user = new User(userId, "Deyky", "123456", "deyky@teste.com", date);
    UserUpdateDto userUpdateDto = new UserUpdateDto("janbrolhando", "janbrolhando@teste.com", date);
    User userMapperRespose = new User(1L, "janbrolhando", "123456", "janbrolhando@teste.com", date);
    UserDto userExpected = new UserDto(userId, "janbrolhando", "janbrolhando@teste.com", date);

    Mockito.when(userRepository.findById(userId)).thenReturn(Optional.of(user));

    Mockito.doAnswer(
            invocation -> {
              Object[] args = invocation.getArguments();
              Object source = args[0];
              Object destination = args[1];

              ((User) destination).setName(((User) source).getName());
              ((User) destination).setEmail(((User) source).getEmail());
              ((User) destination).setBirthDate(((User) source).getBirthDate());

              return null;
            })
        .when(modelMapper)
        .map(Mockito.any(User.class), Mockito.any(User.class));

    //        teste
    UserDto userResponseDto = userService.update(userId, userUpdateDto);

    //        asserção
    Assertions.assertEquals(userExpected, userResponseDto);
    Mockito.verify(modelMapper).map(new User(userUpdateDto), user);
  }

  @Test
  void shouldReturnUserError_WhenUpdateWithInvalidId() {
    Long userId = 1L;
    LocalDate date = LocalDate.now();
    UserUpdateDto userUpdateDto = new UserUpdateDto("janbrolhando", "janbrolhando@teste.com", date);
    Mockito.when(userRepository.findById(userId)).thenThrow(new UserNotFoundException(userId));

    UserNotFoundException error =
        Assertions.assertThrows(
            UserNotFoundException.class,
            () -> {
              userService.update(userId, userUpdateDto);
            });

    Assertions.assertTrue(error instanceof UserNotFoundException);
  }
}
