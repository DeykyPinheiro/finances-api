package com.finances.installments.domain;

import com.finances.Money;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/** Parcela imutável vinculada à obrigação que representa seu saldo. */
public record Installment(
    UUID id,
    int sequence,
    InstallmentType type,
    LocalDate dueDate,
    Money principalAmount,
    Money interestAmount,
    UUID obligationId,
    UUID paymentAccountId) {

  public Installment(
      UUID id,
      int sequence,
      InstallmentType type,
      LocalDate dueDate,
      Money principalAmount,
      Money interestAmount,
      UUID obligationId) {
    this(id, sequence, type, dueDate, principalAmount, interestAmount, obligationId, null);
  }

  public Installment {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(dueDate, "dueDate");
    Objects.requireNonNull(principalAmount, "principalAmount");
    Objects.requireNonNull(interestAmount, "interestAmount");
    Objects.requireNonNull(obligationId, "obligationId");
    if (sequence < 1 || (!principalAmount.isPositive() && !interestAmount.isPositive())) {
      throw new InstallmentException("Failed to validate installment sequence and amount");
    }
    principalAmount.add(interestAmount);
  }

  public Money amount() {
    return principalAmount.add(interestAmount);
  }
}
