package com.finances.user.infrastructure.persistence;

import com.finances.shared.api.pagination.PageQuery;
import com.finances.shared.api.pagination.PageResult;
import com.finances.user.domain.model.User;
import com.finances.user.domain.port.UserRepository;
import com.finances.user.domain.valueobject.Email;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

@Repository
public class UserRepositoryAdapter implements UserRepository {

  private final SpringDataUserJpaRepository jpaRepository;

  public UserRepositoryAdapter(SpringDataUserJpaRepository jpaRepository) {
    this.jpaRepository = jpaRepository;
  }

  @Override
  public User save(User user) {
    UserJpaEntity saved = jpaRepository.save(UserEntityMapper.toJpa(user));
    return UserEntityMapper.toDomain(saved);
  }

  @Override
  public Optional<User> findById(Long id) {
    return jpaRepository.findById(id).map(UserEntityMapper::toDomain);
  }

  @Override
  public Optional<User> findByEmail(Email email) {
    return jpaRepository.findByEmail(email.value()).map(UserEntityMapper::toDomain);
  }

  @Override
  public PageResult<User> findAll(PageQuery pageQuery) {
    Page<UserJpaEntity> page =
        jpaRepository.findAll(PageRequest.of(pageQuery.page(), pageQuery.size()));
    List<User> content = page.getContent().stream().map(UserEntityMapper::toDomain).toList();
    return new PageResult<>(
        content, page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
  }

  @Override
  public void delete(User user) {
    jpaRepository.deleteById(user.getId());
  }
}
