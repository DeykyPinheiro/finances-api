package com.finances.user.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.finances.shared.api.pagination.PageQuery;
import com.finances.user.domain.model.User;
import com.finances.user.domain.valueobject.Email;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class RepositoryAdaptersTest {

  @Autowired private SpringDataUserJpaRepository userJpaRepository;

  @Test
  void shouldPersistAndRetrieveUser() {
    UserRepositoryAdapter userRepo = new UserRepositoryAdapter(userJpaRepository);

    User savedUser =
        userRepo.save(
            User.create("Deyky", new Email("repo@test.com"), "hash", LocalDate.of(1995, 1, 1)));

    assertTrue(userRepo.findById(savedUser.getId()).isPresent());
    assertTrue(userRepo.findByEmail(new Email("repo@test.com")).isPresent());
    assertEquals(1, userRepo.findAll(new PageQuery(0, 10)).content().size());

    userRepo.delete(savedUser);

    assertTrue(userRepo.findById(savedUser.getId()).isEmpty());
  }
}
