package com.finances.treasury.infrastructure;

import com.finances.FinancialEntityId;
import com.finances.treasury.domain.Reconciliation;
import com.finances.treasury.domain.ReconciliationRepository;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class JpaReconciliationRepository implements ReconciliationRepository {
  private final EntityManager entityManager;

  JpaReconciliationRepository(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  @Override
  public Optional<Reconciliation> findByIdempotencyKey(FinancialEntityId entityId, String key) {
    return entityManager
        .createQuery(
            "select distinct r from ReconciliationJpaEntity r left join fetch r.items"
                + " where r.financialEntityId = :entity and r.idempotencyKey = :key",
            ReconciliationJpaEntity.class)
        .setParameter("entity", entityId.value())
        .setParameter("key", key)
        .getResultStream()
        .findFirst()
        .map(ReconciliationJpaEntity::toDomain);
  }

  @Override
  public List<Reconciliation> findByAccount(FinancialEntityId entityId, UUID treasuryAccountId) {
    return entityManager
        .createQuery(
            "select distinct r from ReconciliationJpaEntity r left join fetch r.items"
                + " where r.financialEntityId = :entity and r.treasuryAccountId = :account"
                + " order by r.periodTo desc, r.id",
            ReconciliationJpaEntity.class)
        .setParameter("entity", entityId.value())
        .setParameter("account", treasuryAccountId)
        .getResultList()
        .stream()
        .map(ReconciliationJpaEntity::toDomain)
        .toList();
  }

  @Override
  public Reconciliation add(Reconciliation reconciliation) {
    entityManager.persist(ReconciliationJpaEntity.from(reconciliation));
    return reconciliation;
  }
}
