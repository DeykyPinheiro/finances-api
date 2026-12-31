package com.finances.settlements.infrastructure;

import com.finances.Money;
import com.finances.settlements.domain.SettlementAllocation;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.Currency;
import java.util.UUID;

@Entity
@Table(name = "settlement_allocation", schema = "settlements")
class SettlementAllocationJpaEntity {

  @Id private UUID id;
  private UUID financialEntityId;
  private UUID settlementId;
  private int sequenceNumber;
  private UUID obligationId;
  private UUID installmentId;
  private UUID obligationAccountId;
  private BigDecimal amount;
  private String currency;

  protected SettlementAllocationJpaEntity() {
    // Exigido pelo JPA.
  }

  static SettlementAllocationJpaEntity from(
      UUID entityId, UUID settlementId, SettlementAllocation item) {
    SettlementAllocationJpaEntity entity = new SettlementAllocationJpaEntity();
    entity.id = item.id();
    entity.financialEntityId = entityId;
    entity.settlementId = settlementId;
    entity.sequenceNumber = item.sequence();
    entity.obligationId = item.obligationId();
    entity.installmentId = item.installmentId();
    entity.obligationAccountId = item.obligationAccountId();
    entity.amount = item.amount().amount();
    entity.currency = item.amount().currency().getCurrencyCode();
    return entity;
  }

  SettlementAllocation toDomain() {
    return new SettlementAllocation(
        id,
        sequenceNumber,
        obligationId,
        installmentId,
        obligationAccountId,
        new Money(amount, Currency.getInstance(currency)));
  }
}
