package com.finances.settlements.domain;

import com.finances.Money;
import java.util.Objects;
import java.util.UUID;

/** Parte de uma liquidação atribuída a uma obrigação e conta contábil. */
public record SettlementAllocation(
    UUID id,
    int sequence,
    UUID obligationId,
    UUID installmentId,
    UUID obligationAccountId,
    Money amount) {

  public SettlementAllocation {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(obligationId, "obligationId");
    Objects.requireNonNull(obligationAccountId, "obligationAccountId");
    Objects.requireNonNull(amount, "amount");
    if (sequence < 1 || !amount.isPositive()) {
      throw new SettlementException("Failed to validate settlement allocation");
    }
  }

  boolean matches(Settlement.AllocationRequest request) {
    return obligationId.equals(request.obligationId())
        && Objects.equals(installmentId, request.installmentId())
        && obligationAccountId.equals(request.obligationAccountId())
        && amount.equals(request.amount());
  }
}
