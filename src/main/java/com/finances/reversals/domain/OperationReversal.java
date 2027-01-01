package com.finances.reversals.domain;

import com.finances.FinancialEntityId;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/** Reversão integral de uma operação, mantendo vínculo com os dois lançamentos. */
public record OperationReversal(
    UUID id,
    FinancialEntityId entityId,
    UUID operationId,
    UUID originalJournalEntryId,
    UUID reversalJournalEntryId,
    LocalDate date,
    String reason,
    String idempotencyKey) {

  public OperationReversal {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(entityId, "entityId");
    Objects.requireNonNull(operationId, "operationId");
    Objects.requireNonNull(originalJournalEntryId, "originalJournalEntryId");
    Objects.requireNonNull(reversalJournalEntryId, "reversalJournalEntryId");
    Objects.requireNonNull(date, "date");
    requireText(reason, 255, "Failed to validate operation reversal reason");
    requireText(idempotencyKey, 96, "Failed to validate operation reversal idempotency key");
    if (originalJournalEntryId.equals(reversalJournalEntryId)) {
      throw new ReversalException("Failed to link an operation to its original journal entry");
    }
  }

  private static void requireText(String value, int maxLength, String message) {
    if (value == null || value.isBlank() || value.length() > maxLength) {
      throw new ReversalException(message);
    }
  }
}
