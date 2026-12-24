package com.finances.domain.repository;

import static org.junit.jupiter.api.Assertions.*;

import com.finances.domain.model.User;
import java.time.LocalDate;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class UserRepositoryTest {

  @Autowired private UserRepository userRepository;

  @Autowired private TestEntityManager testEntityManager;

  @Test
  void shouldReturnValidUserId_WhenToCreateValidUser() {
    LocalDate date = LocalDate.now();
    Long userId = newUser("Deyky", "123456", date).getId();

    Assertions.assertNotNull(userId);
  }

  private User newUser(String name, String password, LocalDate birthDate) {
    User user = new User(null, name, password, birthDate);
    this.testEntityManager.persist(user);
    return user;
  }
}
