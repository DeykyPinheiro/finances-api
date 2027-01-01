package com.finances.adjustments.infrastructure;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.adjustments.domain.Adjustment;
import com.finances.adjustments.domain.AdjustmentType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Currency;
import java.util.UUID;

@Entity
@Table(name = "adjustment", schema = "adjustments")
class AdjustmentJpaEntity {

  @Id private UUID id;
  private UUID financialEntityId;
  private UUID obligationId;

  @Enumerated(EnumType.STRING)
  @Column(name = "adjustment_type")
  private AdjustmentType type;

  @Column(name = "delta_amount")
  private BigDecimal deltaAmount;

  private String currency;
  private LocalDate adjustmentDate;
  private String reason;
  private UUID obligationAccountId;
  private UUID resultAccountId;
  private UUID journalEntryId;
  private String idempotencyKey;

  protected AdjustmentJpaEntity() {
    // Exigido pelo JPA.
  }

  static AdjustmentJpaEntity from(Adjustment adjustment) {
    AdjustmentJpaEntity entity = new AdjustmentJpaEntity();
    entity.id = adjustment.id();
    entity.financialEntityId = adjustment.entityId().value();
    entity.obligationId = adjustment.obligationId();
    entity.type = adjustment.type();
    entity.deltaAmount = adjustment.delta().amount();
    entity.currency = adjustment.delta().currency().getCurrencyCode();
    entity.adjustmentDate = adjustment.date();
    entity.reason = adjustment.reason();
    entity.obligationAccountId = adjustment.obligationAccountId();
    entity.resultAccountId = adjustment.resultAccountId();
    entity.journalEntryId = adjustment.journalEntryId();
    entity.idempotencyKey = adjustment.idempotencyKey();
    return entity;
  }

  Adjustment toDomain() {
    return new Adjustment(
        id,
        new FinancialEntityId(financialEntityId),
        obligationId,
        type,
        new Money(deltaAmount, Currency.getInstance(currency)),
        adjustmentDate,
        reason,
        obligationAccountId,
        resultAccountId,
        journalEntryId,
        idempotencyKey);
  }

  UUID financialEntityId() {
    return financialEntityId;
  }
}
