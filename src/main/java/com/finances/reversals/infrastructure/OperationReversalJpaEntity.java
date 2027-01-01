package com.finances.reversals.infrastructure;

import com.finances.FinancialEntityId;
import com.finances.reversals.domain.OperationReversal;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "operation_reversal", schema = "reversals")
class OperationReversalJpaEntity {

  @Id private UUID id;
  private UUID financialEntityId;
  private UUID operationId;
  private UUID originalJournalEntryId;
  private UUID reversalJournalEntryId;
  private LocalDate reversalDate;
  private String reason;
  private String idempotencyKey;

  protected OperationReversalJpaEntity() {
    // Exigido pelo JPA.
  }

  static OperationReversalJpaEntity from(OperationReversal reversal) {
    OperationReversalJpaEntity entity = new OperationReversalJpaEntity();
    entity.id = reversal.id();
    entity.financialEntityId = reversal.entityId().value();
    entity.operationId = reversal.operationId();
    entity.originalJournalEntryId = reversal.originalJournalEntryId();
    entity.reversalJournalEntryId = reversal.reversalJournalEntryId();
    entity.reversalDate = reversal.date();
    entity.reason = reversal.reason();
    entity.idempotencyKey = reversal.idempotencyKey();
    return entity;
  }

  OperationReversal toDomain() {
    return new OperationReversal(
        id,
        new FinancialEntityId(financialEntityId),
        operationId,
        originalJournalEntryId,
        reversalJournalEntryId,
        reversalDate,
        reason,
        idempotencyKey);
  }
}
