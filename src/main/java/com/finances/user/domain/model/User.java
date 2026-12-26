package com.finances.user.domain.model;

import com.finances.user.domain.valueobject.Email;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Objects;

public final class User {

  private final Long id;
  private String name;
  private Email email;
  private final String passwordHash;
  private LocalDate birthDate;
  private final OffsetDateTime creationDate;
  private OffsetDateTime dateUpdate;

  private User(
      Long id,
      String name,
      Email email,
      String passwordHash,
      LocalDate birthDate,
      OffsetDateTime creationDate,
      OffsetDateTime dateUpdate) {
    this.id = id;
    this.name = validateName(name);
    this.email = Objects.requireNonNull(email, "E-mail é obrigatório.");
    this.passwordHash = validatePasswordHash(passwordHash);
    this.birthDate = Objects.requireNonNull(birthDate, "Data de nascimento é obrigatória.");
    this.creationDate = creationDate;
    this.dateUpdate = dateUpdate;
  }

  public static User create(String name, Email email, String passwordHash, LocalDate birthDate) {
    return new User(null, name, email, passwordHash, birthDate, null, null);
  }

  public static User reconstitute(
      Long id,
      String name,
      Email email,
      String passwordHash,
      LocalDate birthDate,
      OffsetDateTime creationDate,
      OffsetDateTime dateUpdate) {
    Objects.requireNonNull(id, "ID do usuário é obrigatório.");
    return new User(id, name, email, passwordHash, birthDate, creationDate, dateUpdate);
  }

  public void updateProfile(String newName, Email newEmail, LocalDate newBirthDate) {
    if (newName != null) {
      this.name = validateName(newName);
    }
    if (newEmail != null) {
      this.email = newEmail;
    }
    if (newBirthDate != null) {
      this.birthDate = newBirthDate;
    }
    this.dateUpdate = OffsetDateTime.now();
  }

  private static String validateName(String value) {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException("Nome do usuário é obrigatório.");
    }
    return value.trim();
  }

  private static String validatePasswordHash(String value) {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException("Senha é obrigatória.");
    }
    return value;
  }

  public Long getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public Email getEmail() {
    return email;
  }

  public String getPasswordHash() {
    return passwordHash;
  }

  public LocalDate getBirthDate() {
    return birthDate;
  }

  public OffsetDateTime getCreationDate() {
    return creationDate;
  }

  public OffsetDateTime getDateUpdate() {
    return dateUpdate;
  }

  @Override
  public boolean equals(Object other) {
    if (this == other) {
      return true;
    }
    if (!(other instanceof User user)) {
      return false;
    }
    return id != null && Objects.equals(id, user.id);
  }

  @Override
  public int hashCode() {
    return Objects.hashCode(id);
  }
}
