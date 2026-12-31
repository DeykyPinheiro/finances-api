package com.finances.settlements.infrastructure;

import com.finances.FinancialEntityId;
import com.finances.settlements.domain.Settlement;
import com.finances.settlements.domain.SettlementRepository;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class JpaSettlementRepository implements SettlementRepository {

  private final EntityManager entityManager;

  JpaSettlementRepository(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  @Override
  public Optional<Settlement> findByIdempotencyKey(FinancialEntityId entityId, String key) {
    return entityManager
        .createQuery(
            "from SettlementJpaEntity s where s.financialEntityId = :entity"
                + " and s.idempotencyKey = :key",
            SettlementJpaEntity.class)
        .setParameter("entity", entityId.value())
        .setParameter("key", key)
        .getResultStream()
        .findFirst()
        .map(this::toDomain);
  }

  @Override
  public void add(Settlement settlement) {
    entityManager.persist(SettlementJpaEntity.from(settlement));
    settlement.allocations().stream()
        .map(
            allocation ->
                SettlementAllocationJpaEntity.from(
                    settlement.entityId().value(), settlement.id(), allocation))
        .forEach(entityManager::persist);
  }

  private Settlement toDomain(SettlementJpaEntity entity) {
    List<com.finances.settlements.domain.SettlementAllocation> allocations =
        entityManager
            .createQuery(
                "from SettlementAllocationJpaEntity a where a.financialEntityId = :entity"
                    + " and a.settlementId = :settlement order by a.sequenceNumber",
                SettlementAllocationJpaEntity.class)
            .setParameter("entity", entity.financialEntityId())
            .setParameter("settlement", entity.id())
            .getResultList()
            .stream()
            .map(SettlementAllocationJpaEntity::toDomain)
            .toList();
    return entity.toDomain(allocations);
  }
}
