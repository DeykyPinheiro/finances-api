package com.finances.treasury.domain;

import com.finances.FinancialEntityId;
import com.finances.Money;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Fotografia imutável do saldo externo e dos itens comparados com o livro-razão. */
public record Reconciliation(
    UUID id,
    FinancialEntityId entityId,
    UUID treasuryAccountId,
    LocalDate from,
    LocalDate to,
    Money externalClosingBalance,
    Money ledgerClosingBalance,
    Money difference,
    String reason,
    String idempotencyKey,
    List<ReconciliationItem> items) {

  public Reconciliation {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(entityId, "entityId");
    Objects.requireNonNull(treasuryAccountId, "treasuryAccountId");
    Objects.requireNonNull(from, "from");
    Objects.requireNonNull(to, "to");
    Objects.requireNonNull(externalClosingBalance, "externalClosingBalance");
    Objects.requireNonNull(ledgerClosingBalance, "ledgerClosingBalance");
    Objects.requireNonNull(difference, "difference");
    if (from.isAfter(to)) {
      throw new TreasuryException("Failed to validate reconciliation period");
    }
    if (!externalClosingBalance.currency().equals(ledgerClosingBalance.currency())
        || !difference.equals(externalClosingBalance.subtract(ledgerClosingBalance))) {
      throw new TreasuryException("Failed to balance reconciliation snapshot");
    }
    if (reason == null || reason.isBlank() || reason.length() > 255) {
      throw new TreasuryException("Failed to validate reconciliation reason");
    }
    if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 100) {
      throw new TreasuryException("Failed to validate reconciliation idempotency key");
    }
    items = List.copyOf(items);
  }
}
