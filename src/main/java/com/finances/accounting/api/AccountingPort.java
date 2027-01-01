package com.finances.accounting.api;

import com.finances.FinancialEntityId;
import com.finances.Money;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface AccountingPort {

  record AccountMovement(
      UUID journalEntryId,
      LocalDate date,
      String description,
      UUID reversalOf,
      boolean increasesBalance,
      Money amount) {}

  Map<UUID, AccountCategory> accountCategories(FinancialEntityId entityId);

  UUID postEntry(FinancialEntityId entityId, EntryRequest request);

  UUID reverseEntry(
      FinancialEntityId entityId,
      UUID entryId,
      LocalDate date,
      String reason,
      String idempotencyKey);

  boolean isEntryReversed(FinancialEntityId entityId, UUID entryId);

  Money balance(FinancialEntityId entityId, UUID accountId, LocalDate asOf);

  List<AccountMovement> accountMovements(
      FinancialEntityId entityId, UUID accountId, LocalDate from, LocalDate to);
}
