package com.finances.settlements.infrastructure;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.obligation.api.ObligationPort;
import com.finances.settlements.domain.Settlement;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "settlement", schema = "settlements")
class SettlementJpaEntity {

  @Id private UUID id;
  private UUID financialEntityId;

  @Enumerated(EnumType.STRING)
  private ObligationPort.Direction direction;

  private LocalDate settlementDate;
  private UUID cashAccountId;
  private BigDecimal totalAmount;
  private String currency;
  private UUID journalEntryId;
  private String idempotencyKey;

  protected SettlementJpaEntity() {
    // Exigido pelo JPA.
  }

  static SettlementJpaEntity from(Settlement settlement) {
    SettlementJpaEntity entity = new SettlementJpaEntity();
    entity.id = settlement.id();
    entity.financialEntityId = settlement.entityId().value();
    entity.direction = settlement.direction();
    entity.settlementDate = settlement.date();
    entity.cashAccountId = settlement.cashAccountId();
    entity.totalAmount = settlement.amount().amount();
    entity.currency = settlement.amount().currency().getCurrencyCode();
    entity.journalEntryId = settlement.journalEntryId();
    entity.idempotencyKey = settlement.idempotencyKey();
    return entity;
  }

  Settlement toDomain(List<com.finances.settlements.domain.SettlementAllocation> allocations) {
    return Settlement.reconstitute(
        id,
        new FinancialEntityId(financialEntityId),
        direction,
        new Settlement.Terms(
            settlementDate,
            cashAccountId,
            new Money(totalAmount, Currency.getInstance(currency)),
            journalEntryId,
            idempotencyKey),
        allocations);
  }

  UUID id() {
    return id;
  }

  UUID financialEntityId() {
    return financialEntityId;
  }
}
