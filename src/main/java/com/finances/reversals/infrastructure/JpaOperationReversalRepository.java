package com.finances.reversals.infrastructure;

import com.finances.FinancialEntityId;
import com.finances.reversals.domain.OperationReversal;
import com.finances.reversals.domain.OperationReversalRepository;
import jakarta.persistence.EntityManager;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class JpaOperationReversalRepository implements OperationReversalRepository {

  private final EntityManager entityManager;

  JpaOperationReversalRepository(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  @Override
  public Optional<OperationReversal> findByIdempotencyKey(FinancialEntityId entityId, String key) {
    return find("r.idempotencyKey = :value", entityId, key);
  }

  @Override
  public Optional<OperationReversal> findByOperationId(
      FinancialEntityId entityId, UUID operationId) {
    return find("r.operationId = :value", entityId, operationId);
  }

  @Override
  public void add(OperationReversal reversal) {
    entityManager.persist(OperationReversalJpaEntity.from(reversal));
  }

  private Optional<OperationReversal> find(
      String predicate, FinancialEntityId entityId, Object value) {
    return entityManager
        .createQuery(
            "from OperationReversalJpaEntity r where r.financialEntityId = :entity and "
                + predicate,
            OperationReversalJpaEntity.class)
        .setParameter("entity", entityId.value())
        .setParameter("value", value)
        .getResultStream()
        .findFirst()
        .map(OperationReversalJpaEntity::toDomain);
  }
}
