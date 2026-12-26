package com.finances.account.infrastructure.persistence;

import com.finances.account.domain.model.Account;
import com.finances.account.domain.model.Bank;
import com.finances.account.domain.port.AccountRepository;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class AccountRepositoryAdapter implements AccountRepository {

  private final SpringDataAccountJpaRepository jpaRepository;

  public AccountRepositoryAdapter(SpringDataAccountJpaRepository jpaRepository) {
    this.jpaRepository = jpaRepository;
  }

  @Override
  public Account save(Account account) {
    AccountJpaEntity entity = new AccountJpaEntity();
    entity.setId(account.getId());
    entity.setOwnerId(account.getOwnerId());
    entity.setBank(account.getBank().name());
    entity.setCreationDate(account.getCreationDate());
    entity.setDateUpdate(account.getDateUpdate());
    return toDomain(jpaRepository.save(entity));
  }

  @Override
  public Optional<Account> findById(Long id) {
    return jpaRepository.findById(id).map(AccountRepositoryAdapter::toDomain);
  }

  private static Account toDomain(AccountJpaEntity entity) {
    return Account.reconstitute(
        entity.getId(),
        entity.getOwnerId(),
        Bank.valueOf(entity.getBank()),
        entity.getCreationDate(),
        entity.getDateUpdate());
  }
}
