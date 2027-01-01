package com.finances.adjustments.domain;

import com.finances.FinancialEntityId;
import java.util.Optional;

public interface AdjustmentReversalRepository {

  Optional<AdjustmentReversal> findByIdempotencyKey(FinancialEntityId entityId, String key);

  void add(AdjustmentReversal reversal);
}
