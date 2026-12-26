package com.finances.transaction.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.finances.transaction.domain.valueobject.Money;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class TransactionDomainTest {

  @Test
  void shouldNormalizeMoneyScaleAndRejectNonPositive() {
    Money money = new Money(new BigDecimal("10.5"));
    assertEquals(new BigDecimal("10.50"), money.amount());
    assertThrows(NullPointerException.class, () -> new Money(null));
    assertThrows(IllegalArgumentException.class, () -> new Money(BigDecimal.ZERO));
    assertThrows(IllegalArgumentException.class, () -> new Money(new BigDecimal("-1.00")));
  }

  @Test
  void shouldRecordAndCompareTransactionsById() {
    Money money = new Money(new BigDecimal("99.90"));
    Transaction tx = Transaction.record(5L, TransactionType.INPUT, money, "Salário");
    assertEquals(5L, tx.getAccountId());
    assertEquals(TransactionType.INPUT, tx.getType());
    assertEquals(money, tx.getMoney());
    assertEquals("Salário", tx.getDescription());

    Transaction t1 =
        Transaction.reconstitute(1L, 5L, TransactionType.INPUT, money, "A", null, null);
    Transaction t2 = Transaction.reconstitute(1L, 5L, TransactionType.OUT, money, "B", null, null);
    assertEquals(t1, t1);
    assertEquals(t1, t2);
    assertEquals(t1.hashCode(), t2.hashCode());
    assertNotEquals(tx, t1);
    assertNotEquals(t1, "x");
    assertThrows(
        NullPointerException.class,
        () -> Transaction.reconstitute(null, 5L, TransactionType.INPUT, money, "A", null, null));
  }
}
