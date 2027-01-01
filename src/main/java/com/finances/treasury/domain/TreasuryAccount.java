package com.finances.treasury.domain;

import com.finances.FinancialEntityId;
import java.util.Objects;
import java.util.UUID;

/** Classificação operacional de uma conta contábil usada pela tesouraria. */
public record TreasuryAccount(
    UUID id, FinancialEntityId entityId, UUID accountId, TreasuryAccountKind kind, boolean active) {

  public TreasuryAccount {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(entityId, "entityId");
    Objects.requireNonNull(accountId, "accountId");
    Objects.requireNonNull(kind, "kind");
  }

  public static TreasuryAccount create(
      FinancialEntityId entityId, UUID accountId, TreasuryAccountKind kind) {
    return new TreasuryAccount(UUID.randomUUID(), entityId, accountId, kind, true);
  }
}
