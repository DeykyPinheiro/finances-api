package com.finances.obligation.api;

import com.finances.FinancialEntityId;
import com.finances.Money;
import java.time.LocalDate;
import java.util.Objects;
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

  record SettlementContext(Direction direction, Money totalAmount, Money pendingBalance) {
    public SettlementContext {
      Objects.requireNonNull(direction, "direction");
      Objects.requireNonNull(totalAmount, "totalAmount");
      Objects.requireNonNull(pendingBalance, "pendingBalance");
    }
  }

  record AdjustmentContext(
      Direction direction, Money totalAmount, Money settledAmount, Money pendingBalance) {
    public AdjustmentContext {
      Objects.requireNonNull(direction, "direction");
      Objects.requireNonNull(totalAmount, "totalAmount");
      Objects.requireNonNull(settledAmount, "settledAmount");
      Objects.requireNonNull(pendingBalance, "pendingBalance");
    }
  }

  record DueItem(UUID obligationId, Direction direction, LocalDate dueDate, Money pendingBalance) {}

  UUID create(FinancialEntityId entityId, NewObligation request);

  void cancelObligation(FinancialEntityId entityId, UUID obligationId, String reason);

  SettlementContext settlementContext(FinancialEntityId entityId, UUID obligationId);

  AdjustmentContext adjustmentContext(FinancialEntityId entityId, UUID obligationId);

  void recordAdjustment(FinancialEntityId entityId, UUID obligationId, Money delta);

  boolean hasUncancelledByOriginOperation(FinancialEntityId entityId, UUID operationId);

  java.util.List<DueItem> dueItems(FinancialEntityId entityId, LocalDate from, LocalDate to);

  void recordSettlement(
      FinancialEntityId entityId, UUID obligationId, Money amount, LocalDate settlementDate);
}
