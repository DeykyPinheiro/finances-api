package com.finances;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.List;
import org.junit.jupiter.api.Test;

class MoneyTest {

  private static final Currency BRL = Currency.getInstance("BRL");
  private static final Currency USD = Currency.getInstance("USD");

  @Test
  void supportsArithmeticComparisonAndAllocation() {
    Money ten = Money.brl("10.00");
    Money three = Money.brl("3.00");

    assertThat(ten.add(three)).isEqualTo(Money.brl("13.00"));
    assertThat(ten.subtract(three)).isEqualTo(Money.brl("7.00"));
    assertThat(ten.times(new BigDecimal("0.5"), RoundingMode.HALF_UP)).isEqualTo(Money.brl("5.00"));
    assertThat(ten.compareTo(three)).isPositive();
    assertThat(ten.isPositive()).isTrue();
    assertThat(Money.zero(BRL).isPositive()).isFalse();

    List<Money> parts = ten.allocate(3);
    assertThat(parts).containsExactly(Money.brl("3.34"), Money.brl("3.33"), Money.brl("3.33"));
  }

  @Test
  void rejectsInvalidAllocationAndCurrencyMismatch() {
    Money brl = Money.brl("10.00");
    Money usd = new Money(new BigDecimal("10.00"), USD);

    assertThatThrownBy(() -> brl.allocate(0)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> brl.add(usd)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> brl.subtract(usd)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> brl.compareTo(usd)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new Money(new BigDecimal("1.001"), BRL))
        .isInstanceOf(ArithmeticException.class);
  }
}
