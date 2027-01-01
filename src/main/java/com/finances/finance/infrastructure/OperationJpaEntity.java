package com.finances.finance.infrastructure;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.finance.domain.Operation;
import com.finances.finance.domain.OperationType;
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
@Table(name = "financial_operation", schema = "finance")
class OperationJpaEntity {

  @Id private UUID id;
  private UUID financialEntityId;

  @Enumerated(EnumType.STRING)
  @Column(name = "operation_type")
  private OperationType type;

  @Column(name = "operation_date")
  private LocalDate date;

  private String description;
  private BigDecimal amount;
  private String currency;
  private UUID sourceAccountId;
  private UUID destinationAccountId;
  private UUID journalEntryId;

  protected OperationJpaEntity() {
    // Exigido pelo JPA.
  }

  static OperationJpaEntity from(Operation o) {
    OperationJpaEntity e = new OperationJpaEntity();
    e.id = o.id();
    e.financialEntityId = o.entityId().value();
    e.type = o.type();
    e.date = o.date();
    e.description = o.description();
    e.amount = o.amount().amount();
    e.currency = o.amount().currency().getCurrencyCode();
    e.sourceAccountId = o.sourceAccountId();
    e.destinationAccountId = o.destinationAccountId();
    e.journalEntryId = o.journalEntryId();
    return e;
  }

  Operation toDomain() {
    return new Operation(
        id,
        new FinancialEntityId(financialEntityId),
        type,
        date,
        description,
        new Money(amount, Currency.getInstance(currency)),
        sourceAccountId,
        destinationAccountId,
        journalEntryId);
  }

  UUID financialEntityId() {
    return financialEntityId;
  }
}
