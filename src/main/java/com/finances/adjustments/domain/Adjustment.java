package com.finances.adjustments.domain;

import com.finances.FinancialEntityId;
import com.finances.Money;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/** Registro imutável de um ajuste aplicado a uma obrigação. */
public record Adjustment(
    UUID id,
    FinancialEntityId entityId,
    UUID obligationId,
    AdjustmentType type,
    Money delta,
    LocalDate date,
    String reason,
    UUID obligationAccountId,
    UUID resultAccountId,
    UUID journalEntryId,
    String idempotencyKey) {

  public Adjustment {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(entityId, "entityId");
    Objects.requireNonNull(obligationId, "obligationId");
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(delta, "delta");
    Objects.requireNonNull(date, "date");
    Objects.requireNonNull(obligationAccountId, "obligationAccountId");
    Objects.requireNonNull(resultAccountId, "resultAccountId");
    Objects.requireNonNull(journalEntryId, "journalEntryId");
    requireText(reason, 255, "Failed to validate adjustment reason");
    requireText(idempotencyKey, 96, "Failed to validate adjustment idempotency key");
    if (delta.amount().signum() == 0) {
      throw new AdjustmentException("Failed to validate zero adjustment");
    }
    if ((type == AdjustmentType.INTEREST || type == AdjustmentType.PENALTY)
        && !delta.isPositive()) {
      throw new AdjustmentException("Failed to require a positive interest or penalty");
    }
    if (type == AdjustmentType.DISCOUNT && delta.isPositive()) {
      throw new AdjustmentException("Failed to require a negative discount");
    }
    if (obligationAccountId.equals(resultAccountId)) {
      throw new AdjustmentException("Failed to use one account for both adjustment effects");
    }
  }

  private static void requireText(String value, int maxLength, String message) {
    if (value == null || value.isBlank() || value.length() > maxLength) {
      throw new AdjustmentException(message);
    }
  }
}
