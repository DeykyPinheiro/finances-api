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
        return find("e.id", entityId, id);
    }

    @Override
    public Optional<JournalEntry> findByIdempotencyKey(FinancialEntityId entityId, String key) {
        return find("e.idempotencyKey", entityId, key);
    }

    @Override
    public boolean isReversed(FinancialEntityId entityId, UUID id) {
        return find("e.reversalOf", entityId, id).isPresent();
    }

    private Optional<JournalEntry> find(String field, FinancialEntityId entityId, Object value) {
        return entityManager
                .createQuery("from JournalEntryJpaEntity e where e.financialEntityId = :entity and "
                        + field + " = :value", JournalEntryJpaEntity.class)
                .setParameter("entity", entityId.value())
                .setParameter("value", value)
                .getResultStream()
                .findFirst()
                .map(JournalEntryJpaEntity::toDomain);
    }
}