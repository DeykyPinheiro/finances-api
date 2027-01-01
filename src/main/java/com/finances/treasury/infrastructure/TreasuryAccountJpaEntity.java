package com.finances.treasury.infrastructure;

import com.finances.FinancialEntityId;
import com.finances.treasury.domain.TreasuryAccount;
import com.finances.treasury.domain.TreasuryAccountKind;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "treasury_account", schema = "treasury")
class TreasuryAccountJpaEntity {
  @Id private UUID id;
  private UUID financialEntityId;
  private UUID accountId;

  @Enumerated(EnumType.STRING)
  private TreasuryAccountKind accountKind;

  private boolean active;

  protected TreasuryAccountJpaEntity() {
    // Exigido pelo JPA.
  }

  static TreasuryAccountJpaEntity from(TreasuryAccount account) {
    TreasuryAccountJpaEntity entity = new TreasuryAccountJpaEntity();
    entity.id = account.id();
    entity.financialEntityId = account.entityId().value();
    entity.accountId = account.accountId();
    entity.accountKind = account.kind();
    entity.active = account.active();
    return entity;
  }

  TreasuryAccount toDomain() {
    return new TreasuryAccount(
        id, new FinancialEntityId(financialEntityId), accountId, accountKind, active);
  }
}
