package com.finances.adjustments.infrastructure;

import com.finances.FinancialEntityId;
import com.finances.adjustments.domain.AdjustmentReversal;
import com.finances.adjustments.domain.AdjustmentReversalRepository;
import jakarta.persistence.EntityManager;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class JpaAdjustmentReversalRepository implements AdjustmentReversalRepository {

  private final EntityManager entityManager;

  JpaAdjustmentReversalRepository(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  @Override
  public Optional<AdjustmentReversal> findByIdempotencyKey(FinancialEntityId entityId, String key) {
    return entityManager
        .createQuery(
            "from AdjustmentReversalJpaEntity r where r.financialEntityId = :entity"
                + " and r.idempotencyKey = :key",
            AdjustmentReversalJpaEntity.class)
        .setParameter("entity", entityId.value())
        .setParameter("key", key)
        .getResultStream()
        .findFirst()
        .map(AdjustmentReversalJpaEntity::toDomain);
  }

  @Override
  public void add(AdjustmentReversal reversal) {
    entityManager.persist(AdjustmentReversalJpaEntity.from(reversal));
  }
}
