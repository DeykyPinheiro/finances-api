package com.finances.treasury.domain;

import com.finances.FinancialEntityId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReconciliationRepository {
  Optional<Reconciliation> findByIdempotencyKey(FinancialEntityId entityId, String key);

  List<Reconciliation> findByAccount(FinancialEntityId entityId, UUID treasuryAccountId);

  Reconciliation add(Reconciliation reconciliation);
}
