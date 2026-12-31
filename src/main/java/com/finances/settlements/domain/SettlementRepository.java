package com.finances.settlements.domain;

import com.finances.FinancialEntityId;
import java.util.Optional;

public interface SettlementRepository {

  Optional<Settlement> findByIdempotencyKey(FinancialEntityId entityId, String key);

  void add(Settlement settlement);
}
