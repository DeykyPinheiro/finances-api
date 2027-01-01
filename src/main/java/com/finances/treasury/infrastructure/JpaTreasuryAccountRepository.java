package com.finances.treasury.infrastructure;

import com.finances.FinancialEntityId;
import com.finances.treasury.domain.TreasuryAccount;
import com.finances.treasury.domain.TreasuryAccountRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class JpaTreasuryAccountRepository implements TreasuryAccountRepository {
  private final EntityManager entityManager;

  JpaTreasuryAccountRepository(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  @Override
  public Optional<TreasuryAccount> findByAccountId(FinancialEntityId entityId, UUID accountId) {
    return entityManager
        .createQuery(
            "from TreasuryAccountJpaEntity a where a.financialEntityId = :entity"
                + " and a.accountId = :account",
            TreasuryAccountJpaEntity.class)
        .setParameter("entity", entityId.value())
        .setParameter("account", accountId)
        .getResultStream()
        .findFirst()
        .map(TreasuryAccountJpaEntity::toDomain);
  }

  @Override
  public List<TreasuryAccount> findActive(FinancialEntityId entityId) {
    return entityManager
        .createQuery(
            "from TreasuryAccountJpaEntity a where a.financialEntityId = :entity"
                + " and a.active = true order by a.accountKind, a.accountId",
            TreasuryAccountJpaEntity.class)
        .setParameter("entity", entityId.value())
        .getResultList()
        .stream()
        .map(TreasuryAccountJpaEntity::toDomain)
        .toList();
  }

  @Override
  public List<TreasuryAccount> lockActive(FinancialEntityId entityId) {
    return entityManager
        .createQuery(
            "from TreasuryAccountJpaEntity a where a.financialEntityId = :entity"
                + " and a.active = true order by a.id",
            TreasuryAccountJpaEntity.class)
        .setParameter("entity", entityId.value())
        .setLockMode(LockModeType.PESSIMISTIC_WRITE)
        .getResultList()
        .stream()
        .map(TreasuryAccountJpaEntity::toDomain)
        .toList();
  }

  @Override
  public TreasuryAccount add(TreasuryAccount account) {
    entityManager.persist(TreasuryAccountJpaEntity.from(account));
    return account;
  }
}
