package com.finances.finance.api;

import com.finances.FinancialEntityId;
import java.util.UUID;

/** Leitura mínima de operações financeiras para validação de referências entre módulos. */
public interface OperationLookup {

  boolean exists(FinancialEntityId entityId, UUID operationId);
}
