package com.finances.obligation.domain;

import com.finances.FinancialEntityId;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ObligationRepository {

  Optional<Obligation> findById(FinancialEntityId entityId, UUID id);

  Optional<Obligation> findByIdForUpdate(FinancialEntityId entityId, UUID id);

  Optional<Obligation> findByIdempotencyKey(FinancialEntityId entityId, String key);

  List<Obligation> findByDuePeriod(FinancialEntityId entityId, LocalDate from, LocalDate to);

  boolean hasUncancelledByOriginOperation(FinancialEntityId entityId, UUID operationId);

  Obligation save(Obligation obligation);
}
