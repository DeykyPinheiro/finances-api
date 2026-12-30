package com.finances.accounting.infrastructure;

import com.finances.FinancialEntityId;
import com.finances.accounting.domain.AccountingPeriod;
import com.finances.accounting.domain.AccountingPeriodRepository;
import jakarta.persistence.EntityManager;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class JpaAccountingPeriodRepository implements AccountingPeriodRepository {

  private static final String BY_ENTITY_AND_PERIOD =
      "from AccountingPeriodJpaEntity p where p.financialEntityId = :entity and p.periodCode = :period";
  private static final String BY_ENTITY =
      "from AccountingPeriodJpaEntity p where p.financialEntityId = :entity order by p.periodCode asc";

  private final EntityManager entityManager;

  JpaAccountingPeriodRepository(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  @Override
  public Optional<AccountingPeriod> find(FinancialEntityId entityId, YearMonth period) {
    return entityManager
        .createQuery(BY_ENTITY_AND_PERIOD, AccountingPeriodJpaEntity.class)
        .setParameter("entity", entityId.value())
        .setParameter("period", period.toString())
        .getResultStream()
        .findFirst()
        .map(AccountingPeriodJpaEntity::toDomain);
  }

  @Override
  public List<AccountingPeriod> findAll(FinancialEntityId entityId) {
    return entityManager
        .createQuery(BY_ENTITY, AccountingPeriodJpaEntity.class)
        .setParameter("entity", entityId.value())
        .getResultList()
        .stream()
        .map(AccountingPeriodJpaEntity::toDomain)
        .toList();
  }

  @Override
  public AccountingPeriod save(AccountingPeriod accountingPeriod) {
    return entityManager.merge(AccountingPeriodJpaEntity.from(accountingPeriod)).toDomain();
  }
}
