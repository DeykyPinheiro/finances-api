package com.finances.adjustments.infrastructure;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.adjustments.domain.AdjustmentReversal;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Currency;
import java.util.UUID;

@Entity
@Table(name = "adjustment_reversal", schema = "adjustments")
class AdjustmentReversalJpaEntity {

  @Id private UUID id;
  private UUID financialEntityId;
  private UUID adjustmentId;
  private BigDecimal amount;
  private String currency;
  private LocalDate reversalDate;
  private String reason;
  private UUID journalEntryId;
  private String idempotencyKey;

  protected AdjustmentReversalJpaEntity() {
    // Exigido pelo JPA.
  }

  static AdjustmentReversalJpaEntity from(AdjustmentReversal reversal) {
    AdjustmentReversalJpaEntity entity = new AdjustmentReversalJpaEntity();
    entity.id = reversal.id();
    entity.financialEntityId = reversal.entityId().value();
    entity.adjustmentId = reversal.adjustmentId();
    entity.amount = reversal.amount().amount();
    entity.currency = reversal.amount().currency().getCurrencyCode();
    entity.reversalDate = reversal.date();
    entity.reason = reversal.reason();
    entity.journalEntryId = reversal.journalEntryId();
    entity.idempotencyKey = reversal.idempotencyKey();
    return entity;
  }

  AdjustmentReversal toDomain() {
    return new AdjustmentReversal(
        id,
        new FinancialEntityId(financialEntityId),
        adjustmentId,
        new Money(amount, Currency.getInstance(currency)),
        reversalDate,
        reason,
        journalEntryId,
        idempotencyKey);
  }
}
