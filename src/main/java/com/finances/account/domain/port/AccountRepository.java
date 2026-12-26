package com.finances.account.domain.port;

import com.finances.account.domain.model.Account;
import java.util.Optional;

public interface AccountRepository {

  Account save(Account account);

  Optional<Account> findById(Long id);
}
