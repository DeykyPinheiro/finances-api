package com.finances.reversals.domain;

import com.finances.FinancialEntityId;
import java.util.Optional;
import java.util.UUID;

public interface OperationReversalRepository {

  Optional<OperationReversal> findByIdempotencyKey(FinancialEntityId entityId, String key);

  Optional<OperationReversal> findByOperationId(FinancialEntityId entityId, UUID operationId);

  void add(OperationReversal reversal);
}
