package com.finances.user.domain.port;

import com.finances.shared.api.pagination.PageQuery;
import com.finances.shared.api.pagination.PageResult;
import com.finances.user.domain.model.User;
import com.finances.user.domain.valueobject.Email;
import java.util.Optional;

public interface UserRepository {

  User save(User user);

  Optional<User> findById(Long id);

  Optional<User> findByEmail(Email email);

  PageResult<User> findAll(PageQuery pageQuery);

  void delete(User user);
}
