package com.finances.treasury.domain;

import com.finances.Money;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

public record ReconciliationItem(
    int sequence,
    String statementReference,
    LocalDate statementDate,
    Money statementAmount,
    UUID journalEntryId,
    Money ledgerAmount,
    ReconciliationStatus status) {

  public ReconciliationItem {
    if (sequence < 1) {
      throw new TreasuryException("Failed to validate reconciliation item sequence");
    }
    if (statementReference == null
        || statementReference.isBlank()
        || statementReference.length() > 120) {
      throw new TreasuryException("Failed to validate statement reference");
    }
    Objects.requireNonNull(statementDate, "statementDate");
    Objects.requireNonNull(statementAmount, "statementAmount");
    Objects.requireNonNull(status, "status");
    if (ledgerAmount != null && !ledgerAmount.currency().equals(statementAmount.currency())) {
      throw new TreasuryException("Failed to reconcile different currencies");
    }
  }
}
