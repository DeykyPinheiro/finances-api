package com.finances.finance.infrastructure;

import com.finances.FinancialEntityId;
import com.finances.finance.domain.Operation;
import com.finances.finance.domain.OperationRepository;
import jakarta.persistence.EntityManager;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class JpaOperationRepository implements OperationRepository {

  private static final String BY_ID =
      "from OperationJpaEntity o where o.financialEntityId = :entity and o.id = :value";
  private static final String BY_JOURNAL_ENTRY =
      "from OperationJpaEntity o where o.financialEntityId = :entity and o.journalEntryId = :value";

  private final EntityManager entityManager;

  JpaOperationRepository(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  @Override
  public void add(Operation operation) {
    entityManager.persist(OperationJpaEntity.from(operation));
  }

  @Override
  public Optional<Operation> findById(FinancialEntityId entityId, UUID id) {
    return find(BY_ID, entityId, id);
  }

  @Override
  public Optional<Operation> findByJournalEntry(FinancialEntityId entityId, UUID journalEntryId) {
    return find(BY_JOURNAL_ENTRY, entityId, journalEntryId);
  }

  private Optional<Operation> find(String query, FinancialEntityId entityId, UUID value) {
    return entityManager
        .createQuery(query, OperationJpaEntity.class)
        .setParameter("entity", entityId.value())
        .setParameter("value", value)
        .getResultStream()
        .findFirst()
        .map(OperationJpaEntity::toDomain);
  }
}
