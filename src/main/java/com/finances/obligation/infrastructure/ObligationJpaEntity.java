package com.finances.obligation.infrastructure;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.obligation.domain.Obligation;
import com.finances.obligation.domain.ObligationDirection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Currency;
import java.util.UUID;

@Entity
@Table(name = "obligation", schema = "obligation")
@SuppressWarnings("PMD.TooManyFields")
class ObligationJpaEntity {

  @Id private UUID id;
  private UUID financialEntityId;

  @Enumerated(EnumType.STRING)
  private ObligationDirection direction;

  private String description;
  private UUID originOperationId;
  private LocalDate accrualDate;
  private LocalDate dueDate;
  private BigDecimal originalAmount;
  private BigDecimal adjustmentAmount;
  private BigDecimal settledAmount;
  private String currency;
  private LocalDate lastSettlementDate;
  private Instant cancelledAt;
  private String cancellationReason;
  private String idempotencyKey;

  protected ObligationJpaEntity() {
    // Exigido pelo JPA.
  }

  static ObligationJpaEntity from(Obligation obligation) {
    ObligationJpaEntity e = new ObligationJpaEntity();
    e.id = obligation.id();
    e.financialEntityId = obligation.entityId().value();
    e.direction = obligation.direction();
    e.description = obligation.description();
    e.originOperationId = obligation.originOperationId().orElse(null);
    e.accrualDate = obligation.accrualDate();
    e.dueDate = obligation.dueDate();
    e.originalAmount = obligation.originalAmount().amount();
    e.adjustmentAmount = obligation.adjustmentAmount().amount();
    e.settledAmount = obligation.settledAmount().amount();
    e.currency = obligation.originalAmount().currency().getCurrencyCode();
    e.lastSettlementDate = obligation.lastSettlementDate().orElse(null);
    e.cancelledAt =
        obligation.cancellation().map(Obligation.Cancellation::cancelledAt).orElse(null);
    e.cancellationReason =
        obligation.cancellation().map(Obligation.Cancellation::reason).orElse(null);
    e.idempotencyKey = obligation.idempotencyKey();
    return e;
  }

  Obligation toDomain() {
    Currency unit = Currency.getInstance(currency);
    Obligation.Cancellation cancellation =
        cancelledAt != null ? new Obligation.Cancellation(cancelledAt, cancellationReason) : null;
    return Obligation.reconstitute(
        new Obligation.Metadata(
            id,
            new FinancialEntityId(financialEntityId),
            direction,
            description,
            originOperationId,
            accrualDate,
            dueDate),
        new Obligation.Amounts(
            new Money(originalAmount, unit),
            new Money(adjustmentAmount, unit),
            new Money(settledAmount, unit),
            lastSettlementDate),
        cancellation,
        idempotencyKey);
  }

  UUID financialEntityId() {
    return financialEntityId;
  }
}
