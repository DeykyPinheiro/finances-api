package com.finances.obligation.infrastructure;

import com.finances.FinancialEntityId;
import com.finances.obligation.domain.Obligation;
import com.finances.obligation.domain.ObligationRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class JpaObligationRepository implements ObligationRepository {

  private static final String BY_ID =
      "from ObligationJpaEntity o where o.financialEntityId = :entity and o.id = :value";
  private static final String BY_IDEMPOTENCY_KEY =
      "from ObligationJpaEntity o where o.financialEntityId = :entity and o.idempotencyKey = :value";
  private static final String BY_DUE_PERIOD =
      "from ObligationJpaEntity o where o.financialEntityId = :entity"
          + " and o.dueDate >= :from and o.dueDate <= :to"
          + " order by o.dueDate asc, o.id asc";

  private final EntityManager entityManager;

  JpaObligationRepository(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  @Override
  public Optional<Obligation> findById(FinancialEntityId entityId, UUID id) {
    return findSingle(BY_ID, entityId, id);
  }

  @Override
  public Optional<Obligation> findByIdForUpdate(FinancialEntityId entityId, UUID id) {
    ObligationJpaEntity entity =
        entityManager.find(ObligationJpaEntity.class, id, LockModeType.PESSIMISTIC_WRITE);
    if (entity == null || !entity.financialEntityId().equals(entityId.value())) {
      return Optional.empty();
    }
    return Optional.of(entity.toDomain());
  }

  @Override
  public Optional<Obligation> findByIdempotencyKey(FinancialEntityId entityId, String key) {
    return findSingle(BY_IDEMPOTENCY_KEY, entityId, key);
  }

  @Override
  public List<Obligation> findByDuePeriod(
      FinancialEntityId entityId, LocalDate from, LocalDate to) {
    return entityManager
        .createQuery(BY_DUE_PERIOD, ObligationJpaEntity.class)
        .setParameter("entity", entityId.value())
        .setParameter("from", from)
        .setParameter("to", to)
        .getResultList()
        .stream()
        .map(ObligationJpaEntity::toDomain)
        .toList();
  }

  @Override
  public boolean hasUncancelledByOriginOperation(FinancialEntityId entityId, UUID operationId) {
    Long count =
        entityManager
            .createQuery(
                "select count(o.id) from ObligationJpaEntity o where o.financialEntityId = :entity"
                    + " and o.originOperationId = :operation and o.cancelledAt is null",
                Long.class)
            .setParameter("entity", entityId.value())
            .setParameter("operation", operationId)
            .getSingleResult();
    return count > 0;
  }

  @Override
  public Obligation save(Obligation obligation) {
    return entityManager.merge(ObligationJpaEntity.from(obligation)).toDomain();
  }

  private Optional<Obligation> findSingle(String query, FinancialEntityId entityId, Object value) {
    return entityManager
        .createQuery(query, ObligationJpaEntity.class)
        .setParameter("entity", entityId.value())
        .setParameter("value", value)
        .getResultStream()
        .findFirst()
        .map(ObligationJpaEntity::toDomain);
  }
}
