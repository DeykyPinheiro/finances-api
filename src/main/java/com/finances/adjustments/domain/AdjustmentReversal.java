package com.finances.adjustments.domain;

import com.finances.FinancialEntityId;
import com.finances.Money;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/** Estorno rastreável, total ou parcial, de um ajuste anterior. */
public record AdjustmentReversal(
    UUID id,
    FinancialEntityId entityId,
    UUID adjustmentId,
    Money amount,
    LocalDate date,
    String reason,
    UUID journalEntryId,
    String idempotencyKey) {

  public AdjustmentReversal {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(entityId, "entityId");
    Objects.requireNonNull(adjustmentId, "adjustmentId");
    Objects.requireNonNull(amount, "amount");
    Objects.requireNonNull(date, "date");
    Objects.requireNonNull(journalEntryId, "journalEntryId");
    if (!amount.isPositive()) {
      throw new AdjustmentException("Failed to validate reversal amount");
    }
    requireText(reason, 255, "Failed to validate adjustment reversal reason");
    requireText(idempotencyKey, 96, "Failed to validate adjustment reversal idempotency key");
  }

  private static void requireText(String value, int maxLength, String message) {
    if (value == null || value.isBlank() || value.length() > maxLength) {
      throw new AdjustmentException(message);
    }
  }
}
