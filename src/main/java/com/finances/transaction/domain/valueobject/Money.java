package com.finances.transaction.domain.valueobject;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public record Money(BigDecimal amount) {

  public Money {
    Objects.requireNonNull(amount, "Valor monetário é obrigatório.");
    if (amount.compareTo(BigDecimal.ZERO) <= 0) {
      throw new IllegalArgumentException("Valor monetário deve ser maior que zero.");
    }
    amount = amount.setScale(2, RoundingMode.HALF_UP);
  }
}
