package com.finances.obligation.api;

import com.finances.FinancialEntityId;
import com.finances.Money;
import java.time.LocalDate;
import java.util.UUID;

/** Operações mínimas de obrigação usadas por módulos financeiros. */
public interface ObligationPort {

  enum Direction {
    PAYABLE,
    RECEIVABLE
  }

  record NewObligation(
      UUID id,
      Direction direction,
      String description,
      UUID originOperationId,
      LocalDate accrualDate,
      LocalDate dueDate,
      Money amount,
      String idempotencyKey) {}

  UUID create(FinancialEntityId entityId, NewObligation request);

  void cancelObligation(FinancialEntityId entityId, UUID obligationId, String reason);
}
