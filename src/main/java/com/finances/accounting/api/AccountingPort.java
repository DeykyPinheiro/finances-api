package com.finances.accounting.api;

import com.finances.FinancialEntityId;
import java.util.Map;
import java.util.UUID;

public interface AccountingPort {

  Map<UUID, AccountCategory> accountCategories(FinancialEntityId entityId);

  UUID postEntry(FinancialEntityId entityId, EntryRequest request);
}
