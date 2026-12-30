package com.finances.accounting.infrastructure;

import com.finances.FinancialEntityId;
import com.finances.accounting.domain.JournalEntry;
import com.finances.accounting.domain.JournalEntryRepository;
import jakarta.persistence.EntityManager;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class JpaJournalEntryRepository implements JournalEntryRepository {

  private static final String BY_ID =
      "from JournalEntryJpaEntity e where e.financialEntityId = :entity and e.id = :value";
  private static final String BY_IDEMPOTENCY_KEY =
      "from JournalEntryJpaEntity e where e.financialEntityId = :entity and e.idempotencyKey = :value";
  private static final String BY_REVERSAL_OF =
      "from JournalEntryJpaEntity e where e.financialEntityId = :entity and e.reversalOf = :value";

  private final EntityManager entityManager;

  JpaJournalEntryRepository(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  @Override
  public void add(JournalEntry entry) {
    entityManager.persist(JournalEntryJpaEntity.from(entry));
  }

  @Override
  public Optional<JournalEntry> findById(FinancialEntityId entityId, UUID id) {
    return find(BY_ID, entityId, id);
  }

  @Override
  public Optional<JournalEntry> findByIdempotencyKey(FinancialEntityId entityId, String key) {
    return find(BY_IDEMPOTENCY_KEY, entityId, key);
  }

  @Override
  public boolean isReversed(FinancialEntityId entityId, UUID id) {
    return find(BY_REVERSAL_OF, entityId, id).isPresent();
  }

  private Optional<JournalEntry> find(String query, FinancialEntityId entityId, Object value) {
    return entityManager
        .createQuery(query, JournalEntryJpaEntity.class)
        .setParameter("entity", entityId.value())
        .setParameter("value", value)
        .getResultStream()
        .findFirst()
        .map(JournalEntryJpaEntity::toDomain);
  }
}
