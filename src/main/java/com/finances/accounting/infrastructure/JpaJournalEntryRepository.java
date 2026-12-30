package com.finances.accounting.infrastructure;

import com.finances.FinancialEntityId;
import com.finances.accounting.domain.JournalEntry;
import com.finances.accounting.domain.JournalEntryRepository;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.util.List;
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
  private static final String BY_PERIOD =
      "from JournalEntryJpaEntity e where e.financialEntityId = :entity"
          + " and e.entryDate >= :from and e.entryDate <= :to"
          + " order by e.entryDate asc, e.postedAt asc, e.id asc";
  private static final String UP_TO =
      "from JournalEntryJpaEntity e where e.financialEntityId = :entity"
          + " and e.entryDate <= :asOf"
          + " order by e.entryDate asc, e.postedAt asc, e.id asc";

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

  @Override
  public List<JournalEntry> findByPeriod(FinancialEntityId entityId, LocalDate from, LocalDate to) {
    return entityManager
        .createQuery(BY_PERIOD, JournalEntryJpaEntity.class)
        .setParameter("entity", entityId.value())
        .setParameter("from", from)
        .setParameter("to", to)
        .getResultList()
        .stream()
        .map(JournalEntryJpaEntity::toDomain)
        .toList();
  }

  @Override
  public List<JournalEntry> findUpTo(FinancialEntityId entityId, LocalDate asOf) {
    return entityManager
        .createQuery(UP_TO, JournalEntryJpaEntity.class)
        .setParameter("entity", entityId.value())
        .setParameter("asOf", asOf)
        .getResultList()
        .stream()
        .map(JournalEntryJpaEntity::toDomain)
        .toList();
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
