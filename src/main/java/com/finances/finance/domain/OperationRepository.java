package com.finances.finance.domain;

import com.finances.FinancialEntityId;
import java.util.Optional;
import java.util.UUID;

public interface OperationRepository {

  void add(Operation operation);

  Optional<Operation> findById(FinancialEntityId entityId, UUID id);

  Optional<Operation> findByIdForUpdate(FinancialEntityId entityId, UUID id);

  Optional<Operation> findByJournalEntry(FinancialEntityId entityId, UUID journalEntryId);
}
