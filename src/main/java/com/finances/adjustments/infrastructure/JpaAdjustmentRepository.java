package com.finances.adjustments.infrastructure;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.adjustments.domain.Adjustment;
import com.finances.adjustments.domain.AdjustmentRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class JpaAdjustmentRepository implements AdjustmentRepository {

  private final EntityManager entityManager;

  JpaAdjustmentRepository(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  @Override
  public Optional<Adjustment> findByIdempotencyKey(FinancialEntityId entityId, String key) {
    return entityManager
        .createQuery(
            "from AdjustmentJpaEntity a where a.financialEntityId = :entity"
                + " and a.idempotencyKey = :key",
            AdjustmentJpaEntity.class)
        .setParameter("entity", entityId.value())
        .setParameter("key", key)
        .getResultStream()
        .findFirst()
        .map(AdjustmentJpaEntity::toDomain);
  }

  @Override
  public Optional<Adjustment> findByIdForUpdate(FinancialEntityId entityId, UUID id) {
    AdjustmentJpaEntity entity =
        entityManager.find(AdjustmentJpaEntity.class, id, LockModeType.PESSIMISTIC_WRITE);
    if (entity == null || !entity.financialEntityId().equals(entityId.value())) {
      return Optional.empty();
    }
    return Optional.of(entity.toDomain());
  }

  @Override
  public Money totalReversed(FinancialEntityId entityId, UUID adjustmentId, Money zero) {
    BigDecimal amount =
        entityManager
            .createQuery(
                "select coalesce(sum(r.amount), 0) from AdjustmentReversalJpaEntity r"
                    + " where r.financialEntityId = :entity and r.adjustmentId = :adjustment",
                BigDecimal.class)
            .setParameter("entity", entityId.value())
            .setParameter("adjustment", adjustmentId)
            .getSingleResult();
    return new Money(amount, zero.currency());
  }

  @Override
  public void add(Adjustment adjustment) {
    entityManager.persist(AdjustmentJpaEntity.from(adjustment));
  }
}
