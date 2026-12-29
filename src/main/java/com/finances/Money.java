package com.finances;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Objects;

public record Money(BigDecimal amount, Currency currency) implements Comparable<Money> {

  private static final Currency BRL = Currency.getInstance("BRL");

  public Money {
    Objects.requireNonNull(amount, "Valor monetário é obrigatório.");
    Objects.requireNonNull(currency, "Moeda é obrigatória.");
    // Lança ArithmeticException em vez de arredondar silenciosamente
    amount = amount.setScale(currency.getDefaultFractionDigits(), RoundingMode.UNNECESSARY);
  }

  public static Money brl(String amount) {
    return new Money(new BigDecimal(amount), BRL);
  }

  public static Money zero(Currency currency) {
    return new Money(BigDecimal.ZERO, currency);
  }

  public Money add(Money other) {
    return new Money(amount.add(sameCurrency(other).amount), currency);
  }

  public Money subtract(Money other) {
    return new Money(amount.subtract(sameCurrency(other).amount), currency);
  }

  public Money times(BigDecimal factor, RoundingMode rounding) {
    return new Money(amount.multiply(factor).setScale(amount.scale(), rounding), currency);
  }

  /** Rateio sem perda: os centavos restantes vão para as primeiras partes. */
  public List<Money> allocate(int parts) {
    if (parts < 1) {
      throw new IllegalArgumentException("A quantidade de partes deve ser positiva.");
    }
    BigInteger[] division = amount.unscaledValue().divideAndRemainder(BigInteger.valueOf(parts));
    int leftover = division[1].abs().intValueExact();
    BigInteger unit = BigInteger.valueOf(amount.signum());
    List<Money> result = new ArrayList<>(parts);
    for (int i = 0; i < parts; i++) {
      BigInteger cents = i < leftover ? division[0].add(unit) : division[0];
      result.add(new Money(new BigDecimal(cents, amount.scale()), currency));
    }
    return List.copyOf(result);
  }

  public boolean isPositive() {
    return amount.signum() > 0;
  }

  @Override
  public int compareTo(Money other) {
    return amount.compareTo(sameCurrency(other).amount);
  }

  private Money sameCurrency(Money other) {
    if (!currency.equals(other.currency)) {
      throw new IllegalArgumentException("Moedas diferentes: " + currency + " e " + other.currency);
    }
    return other;
  }
}
