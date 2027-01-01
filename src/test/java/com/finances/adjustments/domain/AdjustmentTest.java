package com.finances.adjustments.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.finances.FinancialEntityId;
import com.finances.Money;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AdjustmentTest {

  @Test
  void rejectsZeroDeltaNegativeInterestAndSameEffectAccounts() {
    UUID entityId = UUID.randomUUID();
    UUID obligationId = UUID.randomUUID();
    UUID obligationAccountId = UUID.randomUUID();
    UUID resultAccountId = UUID.randomUUID();
    var date = LocalDate.of(2027, 1, 10);

    assertThatThrownBy(
            () ->
                adjustment(
                    entityId,
                    obligationId,
                    AdjustmentType.INTEREST,
                    Money.brl("-1.00"),
                    obligationAccountId,
                    resultAccountId,
                    date))
        .isInstanceOf(AdjustmentException.class);
    assertThatThrownBy(
            () ->
                adjustment(
                    entityId,
                    obligationId,
                    AdjustmentType.DISCOUNT,
                    Money.brl("-1.00"),
                    obligationAccountId,
                    obligationAccountId,
                    date))
        .isInstanceOf(AdjustmentException.class);
    assertThatThrownBy(
            () ->
                new Adjustment(
                    null,
                    new FinancialEntityId(entityId),
                    obligationId,
                    AdjustmentType.PENALTY,
                    Money.brl("1.00"),
                    date,
                    "Multa",
                    obligationAccountId,
                    resultAccountId,
                    UUID.randomUUID(),
                    "invalid"))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(
            () ->
                adjustment(
                    entityId,
                    obligationId,
                    AdjustmentType.CORRECTION,
                    Money.brl("0.00"),
                    obligationAccountId,
                    resultAccountId,
                    date))
        .isInstanceOf(AdjustmentException.class);
    assertThatThrownBy(
            () ->
                adjustment(
                    entityId,
                    obligationId,
                    AdjustmentType.DISCOUNT,
                    Money.brl("5.00"),
                    obligationAccountId,
                    obligationAccountId,
                    date))
        .isInstanceOf(AdjustmentException.class);
  }

  @Test
  void adjustmentReversalsRequirePositiveAmountAndAuditableReasonAndKey() {
    UUID id = UUID.randomUUID();
    FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());
    UUID adjustmentId = UUID.randomUUID();
    UUID entryId = UUID.randomUUID();
    LocalDate date = LocalDate.of(2027, 1, 10);
    assertThatThrownBy(
            () ->
                new AdjustmentReversal(
                    id, entityId, adjustmentId, Money.brl("0.00"), date, "Estorno", entryId, "k"))
        .isInstanceOf(AdjustmentException.class);
    assertThatThrownBy(
            () ->
                new AdjustmentReversal(
                    id, entityId, adjustmentId, Money.brl("1.00"), date, " ", entryId, "k"))
        .isInstanceOf(AdjustmentException.class);
  }

  @Test
  void acceptsMaximumReasonAndKeyLengthsAndRejectsLongerValues() {
    UUID entityId = UUID.randomUUID();
    UUID obligationId = UUID.randomUUID();
    UUID obligationAccountId = UUID.randomUUID();
    UUID resultAccountId = UUID.randomUUID();
    LocalDate date = LocalDate.of(2027, 1, 10);
    Adjustment valid =
        new Adjustment(
            UUID.randomUUID(),
            new FinancialEntityId(entityId),
            obligationId,
            AdjustmentType.CORRECTION,
            Money.brl("1.00"),
            date,
            "r".repeat(255),
            obligationAccountId,
            resultAccountId,
            UUID.randomUUID(),
            "k".repeat(96));
    assertThat(valid.reason()).hasSize(255);

    assertThatThrownBy(
            () ->
                new Adjustment(
                    UUID.randomUUID(),
                    new FinancialEntityId(entityId),
                    obligationId,
                    AdjustmentType.CORRECTION,
                    Money.brl("1.00"),
                    date,
                    "r".repeat(256),
                    obligationAccountId,
                    resultAccountId,
                    UUID.randomUUID(),
                    "key"))
        .isInstanceOf(AdjustmentException.class);
    assertThatThrownBy(
            () ->
                new Adjustment(
                    UUID.randomUUID(),
                    new FinancialEntityId(entityId),
                    obligationId,
                    AdjustmentType.CORRECTION,
                    Money.brl("1.00"),
                    date,
                    "Motivo",
                    obligationAccountId,
                    resultAccountId,
                    UUID.randomUUID(),
                    "k".repeat(97)))
        .isInstanceOf(AdjustmentException.class);
    AdjustmentReversal validReversal =
        new AdjustmentReversal(
            UUID.randomUUID(),
            new FinancialEntityId(entityId),
            UUID.randomUUID(),
            Money.brl("1.00"),
            date,
            "r".repeat(255),
            UUID.randomUUID(),
            "k".repeat(96));
    assertThat(validReversal.reason()).hasSize(255);
    assertThatThrownBy(
            () ->
                new AdjustmentReversal(
                    UUID.randomUUID(),
                    new FinancialEntityId(entityId),
                    UUID.randomUUID(),
                    Money.brl("1.00"),
                    date,
                    "r".repeat(256),
                    UUID.randomUUID(),
                    "key"))
        .isInstanceOf(AdjustmentException.class);
  }

  private static Adjustment adjustment(
      UUID entityId,
      UUID obligationId,
      AdjustmentType type,
      Money delta,
      UUID obligationAccountId,
      UUID resultAccountId,
      LocalDate date) {
    return new Adjustment(
        UUID.randomUUID(),
        new FinancialEntityId(entityId),
        obligationId,
        type,
        delta,
        date,
        "Motivo",
        obligationAccountId,
        resultAccountId,
        UUID.randomUUID(),
        "adjustment-test");
  }
}
