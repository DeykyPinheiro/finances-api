package com.finances.adjustments.domain;

import com.finances.FinancialEntityId;
import com.finances.Money;
import java.util.Optional;
import java.util.UUID;

public interface AdjustmentRepository {

  Optional<Adjustment> findByIdempotencyKey(FinancialEntityId entityId, String key);

  Optional<Adjustment> findByIdForUpdate(FinancialEntityId entityId, UUID id);

  Money totalReversed(FinancialEntityId entityId, UUID adjustmentId, Money zero);

  void add(Adjustment adjustment);
}
