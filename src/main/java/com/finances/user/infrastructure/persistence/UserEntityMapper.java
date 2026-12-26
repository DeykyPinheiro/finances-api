package com.finances.user.infrastructure.persistence;

import com.finances.user.domain.model.User;
import com.finances.user.domain.valueobject.Email;

final class UserEntityMapper {

  private UserEntityMapper() {}

  static UserJpaEntity toJpa(User user) {
    UserJpaEntity entity = new UserJpaEntity();
    entity.setId(user.getId());
    entity.setName(user.getName());
    entity.setEmail(user.getEmail().value());
    entity.setPassword(user.getPasswordHash());
    entity.setBirthDate(user.getBirthDate());
    entity.setCreationDate(user.getCreationDate());
    entity.setDateUpdate(user.getDateUpdate());
    return entity;
  }

  static User toDomain(UserJpaEntity entity) {
    return User.reconstitute(
        entity.getId(),
        entity.getName(),
        new Email(entity.getEmail()),
        entity.getPassword(),
        entity.getBirthDate(),
        entity.getCreationDate(),
        entity.getDateUpdate());
  }
}
