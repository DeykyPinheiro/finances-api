package com.finances.accounting.api;

import com.finances.FinancialEntityId;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

public interface AccountingPort {

  Map<UUID, AccountCategory> accountCategories(FinancialEntityId entityId);

  UUID postEntry(FinancialEntityId entityId, EntryRequest request);

  UUID reverseEntry(
      FinancialEntityId entityId,
      UUID entryId,
      LocalDate date,
      String reason,
      String idempotencyKey);

  boolean isEntryReversed(FinancialEntityId entityId, UUID entryId);
}
