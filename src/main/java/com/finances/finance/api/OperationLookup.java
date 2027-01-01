package com.finances.finance.api;

import com.finances.FinancialEntityId;
import java.util.Optional;
import java.util.UUID;

/** Leitura mínima de operações financeiras para validação de referências entre módulos. */
public interface OperationLookup {

  record OperationDetails(UUID operationId, UUID journalEntryId, boolean reversed) {}

  boolean exists(FinancialEntityId entityId, UUID operationId);

  Optional<OperationDetails> findOperation(FinancialEntityId entityId, UUID operationId);

  Optional<OperationDetails> findOperationForUpdate(FinancialEntityId entityId, UUID operationId);
}
