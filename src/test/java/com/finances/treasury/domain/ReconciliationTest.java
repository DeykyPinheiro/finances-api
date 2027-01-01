package com.finances.treasury.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.finances.FinancialEntityId;
import com.finances.Money;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReconciliationTest {

  @Test
  void preservesDifferenceAndImmutableItems() {
    var item =
        new ReconciliationItem(
            1,
            "bank-row-1",
            LocalDate.of(2027, 1, 2),
            Money.brl("10.00"),
            UUID.randomUUID(),
            Money.brl("10.00"),
            ReconciliationStatus.MATCHED);
    var reconciliation =
        new Reconciliation(
            UUID.randomUUID(),
            new FinancialEntityId(UUID.randomUUID()),
            UUID.randomUUID(),
            LocalDate.of(2027, 1, 1),
            LocalDate.of(2027, 1, 31),
            Money.brl("115.00"),
            Money.brl("100.00"),
            Money.brl("15.00"),
            "Diferença de tarifa bancária",
            "reconciliation-1",
            List.of(item));

    assertThat(reconciliation.difference()).isEqualTo(Money.brl("15.00"));
    assertThat(reconciliation.items()).containsExactly(item);
    assertThatThrownBy(() -> reconciliation.items().add(item))
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void rejectsUnexplainedAndUnbalancedReconciliation() {
    assertThatThrownBy(
            () ->
                new Reconciliation(
                    UUID.randomUUID(),
                    new FinancialEntityId(UUID.randomUUID()),
                    UUID.randomUUID(),
                    LocalDate.of(2027, 2, 1),
                    LocalDate.of(2027, 1, 1),
                    Money.brl("1.00"),
                    Money.brl("1.00"),
                    Money.brl("0.00"),
                    "Motivo",
                    "key",
                    List.of()))
        .isInstanceOf(TreasuryException.class);
    assertThatThrownBy(
            () ->
                new Reconciliation(
                    UUID.randomUUID(),
                    new FinancialEntityId(UUID.randomUUID()),
                    UUID.randomUUID(),
                    LocalDate.of(2027, 1, 1),
                    LocalDate.of(2027, 1, 31),
                    Money.brl("1.00"),
                    Money.brl("0.00"),
                    Money.brl("0.00"),
                    "Motivo",
                    "key",
                    List.of()))
        .isInstanceOf(TreasuryException.class);
    assertThatThrownBy(
            () ->
                new Reconciliation(
                    UUID.randomUUID(),
                    new FinancialEntityId(UUID.randomUUID()),
                    UUID.randomUUID(),
                    LocalDate.of(2027, 1, 1),
                    LocalDate.of(2027, 1, 31),
                    Money.brl("0.00"),
                    Money.brl("0.00"),
                    Money.brl("0.00"),
                    " ",
                    "key",
                    List.of()))
        .isInstanceOf(TreasuryException.class);
    assertThatThrownBy(
            () ->
                new Reconciliation(
                    UUID.randomUUID(),
                    new FinancialEntityId(UUID.randomUUID()),
                    UUID.randomUUID(),
                    LocalDate.of(2027, 1, 1),
                    LocalDate.of(2027, 1, 31),
                    Money.brl("0.00"),
                    Money.brl("0.00"),
                    Money.brl("0.00"),
                    "Motivo",
                    " ",
                    List.of()))
        .isInstanceOf(TreasuryException.class);
  }

  @Test
  void validatesReconciliationItems() {
    assertThatThrownBy(
            () ->
                new ReconciliationItem(
                    0,
                    "row",
                    LocalDate.of(2027, 1, 1),
                    Money.brl("1.00"),
                    null,
                    null,
                    ReconciliationStatus.MISSING_IN_LEDGER))
        .isInstanceOf(TreasuryException.class);
    assertThatThrownBy(
            () ->
                new ReconciliationItem(
                    1,
                    " ",
                    LocalDate.of(2027, 1, 1),
                    Money.brl("1.00"),
                    null,
                    null,
                    ReconciliationStatus.MISSING_IN_LEDGER))
        .isInstanceOf(TreasuryException.class);
    assertThatThrownBy(
            () ->
                new ReconciliationItem(
                    1,
                    "row",
                    LocalDate.of(2027, 1, 1),
                    Money.brl("1.00"),
                    UUID.randomUUID(),
                    new Money(
                        new java.math.BigDecimal("1.00"), java.util.Currency.getInstance("USD")),
                    ReconciliationStatus.MATCHED))
        .isInstanceOf(TreasuryException.class);
  }
}
