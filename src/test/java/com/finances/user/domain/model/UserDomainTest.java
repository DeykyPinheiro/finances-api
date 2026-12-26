package com.finances.user.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.finances.user.domain.valueobject.Email;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class UserDomainTest {

  @Test
  void shouldNormalizeValidEmail() {
    Email email = new Email("  Test@Example.COM  ");
    assertEquals("test@example.com", email.value());
  }

  @Test
  void shouldRejectInvalidEmail() {
    assertThrows(NullPointerException.class, () -> new Email(null));
    assertThrows(IllegalArgumentException.class, () -> new Email(""));
    assertThrows(IllegalArgumentException.class, () -> new Email("invalid-email"));
  }

  @Test
  void shouldCreateAndUpdateUserWithInvariants() {
    LocalDate birth = LocalDate.of(1995, 5, 10);
    User user = User.create("  Maria ", new Email("maria@test.com"), "hash", birth);
    assertNull(user.getId());
    assertEquals("Maria", user.getName());
    assertEquals("maria@test.com", user.getEmail().value());

    user.updateProfile("Maria Silva", new Email("silva@test.com"), birth.plusDays(1));
    assertEquals("Maria Silva", user.getName());
    assertEquals("silva@test.com", user.getEmail().value());
    assertEquals(birth.plusDays(1), user.getBirthDate());
    assertNotNull(user.getDateUpdate());

    user.updateProfile(null, null, null);
    assertEquals("Maria Silva", user.getName());
  }

  @Test
  void shouldRejectInvalidUserData() {
    LocalDate birth = LocalDate.of(1995, 5, 10);
    Email email = new Email("a@b.com");
    assertThrows(IllegalArgumentException.class, () -> User.create("", email, "hash", birth));
    assertThrows(IllegalArgumentException.class, () -> User.create(null, email, "hash", birth));
    assertThrows(IllegalArgumentException.class, () -> User.create("Ana", email, " ", birth));
    assertThrows(IllegalArgumentException.class, () -> User.create("Ana", email, null, birth));
    assertThrows(NullPointerException.class, () -> User.create("Ana", null, "hash", birth));
    assertThrows(NullPointerException.class, () -> User.create("Ana", email, "hash", null));
    assertThrows(
        NullPointerException.class,
        () -> User.reconstitute(null, "Ana", email, "h", birth, null, null));
  }

  @Test
  void shouldCompareUsersById() {
    LocalDate birth = LocalDate.of(1995, 5, 10);
    Email email = new Email("a@b.com");
    User transient1 = User.create("A", email, "h", birth);
    User transient2 = User.create("B", email, "h", birth);
    assertEquals(transient1, transient1);
    assertNotEquals(transient1, transient2);
    assertNotEquals(transient1, "other");

    User u1 = User.reconstitute(1L, "A", email, "h", birth, null, null);
    User u2 = User.reconstitute(1L, "B", email, "h", birth, null, null);
    User u3 = User.reconstitute(2L, "A", email, "h", birth, null, null);
    assertEquals(u1, u2);
    assertEquals(u1.hashCode(), u2.hashCode());
    assertNotEquals(u1, u3);
  }
}
