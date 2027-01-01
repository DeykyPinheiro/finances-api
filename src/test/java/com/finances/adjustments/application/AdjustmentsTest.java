package com.finances.adjustments.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.accounting.api.AccountCategory;
import com.finances.accounting.api.AccountingPort;
import com.finances.accounting.api.EntryRequest;
import com.finances.accounting.api.EntrySide;
import com.finances.adjustments.domain.Adjustment;
import com.finances.adjustments.domain.AdjustmentException;
import com.finances.adjustments.domain.AdjustmentRepository;
import com.finances.adjustments.domain.AdjustmentReversal;
import com.finances.adjustments.domain.AdjustmentReversalRepository;
import com.finances.adjustments.domain.AdjustmentType;
import com.finances.obligation.api.ObligationPort;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class AdjustmentsTest {

  private final AdjustmentRepository adjustments = mock(AdjustmentRepository.class);
  private final AdjustmentReversalRepository reversals = mock(AdjustmentReversalRepository.class);
  private final ObligationPort obligations = mock(ObligationPort.class);
  private final AccountingPort accounting = mock(AccountingPort.class);
  private final AdjustmentAccounting adjustmentAccounting = new AdjustmentAccounting(accounting);
  private final Adjustments service =
      new Adjustments(adjustments, reversals, obligations, adjustmentAccounting);
  private final FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());
  private final UUID obligationId = UUID.randomUUID();
  private final UUID liabilityAccountId = UUID.randomUUID();
  private final UUID expenseAccountId = UUID.randomUUID();
  private final UUID adjustmentId = UUID.randomUUID();
  private final LocalDate date = LocalDate.of(2027, 1, 10);

  @Test
  void postsPayablePenaltyAndUpdatesOnlyTheAdjustmentAmount() {
    var command =
        new Adjustments.NewAdjustment(
            obligationId,
            AdjustmentType.PENALTY,
            Money.brl("15.00"),
            date,
            "Atraso",
            liabilityAccountId,
            expenseAccountId,
            "penalty-1");
    UUID journalEntryId = UUID.randomUUID();
    when(obligations.adjustmentContext(entityId, obligationId))
        .thenReturn(context(ObligationPort.Direction.PAYABLE, "100.00", "0.00"));
    when(accounting.accountCategories(entityId))
        .thenReturn(
            Map.of(
                liabilityAccountId, AccountCategory.LIABILITY,
                expenseAccountId, AccountCategory.EXPENSE));
    when(accounting.postEntry(eq(entityId), any(EntryRequest.class))).thenReturn(journalEntryId);

    Adjustment created = service.apply(entityId, command);

    assertThat(created.journalEntryId()).isEqualTo(journalEntryId);
    ArgumentCaptor<EntryRequest> request = ArgumentCaptor.forClass(EntryRequest.class);
    verify(accounting).postEntry(eq(entityId), request.capture());
    assertThat(request.getValue().lines())
        .extracting("side")
        .containsExactly(EntrySide.DEBIT, EntrySide.CREDIT);
    assertThat(request.getValue().lines())
        .extracting("accountId")
        .containsExactly(expenseAccountId, liabilityAccountId);
    verify(obligations).recordAdjustment(entityId, obligationId, Money.brl("15.00"));
    verify(adjustments).add(created);
  }

  @Test
  void reversesAnAdjustmentPartiallyAndKeepsTheOriginalRecord() {
    Adjustment adjustment =
        new Adjustment(
            adjustmentId,
            entityId,
            obligationId,
            AdjustmentType.INTEREST,
            Money.brl("30.00"),
            date,
            "Juros",
            liabilityAccountId,
            expenseAccountId,
            UUID.randomUUID(),
            "interest-1");
    when(adjustments.findByIdForUpdate(entityId, adjustmentId)).thenReturn(Optional.of(adjustment));
    when(adjustments.totalReversed(
            entityId, adjustmentId, Money.zero(Money.brl("0.00").currency())))
        .thenReturn(Money.brl("0.00"));
    when(obligations.adjustmentContext(entityId, obligationId))
        .thenReturn(context(ObligationPort.Direction.PAYABLE, "130.00", "0.00"));
    UUID reversalJournalEntryId = UUID.randomUUID();
    when(accounting.postEntry(eq(entityId), any(EntryRequest.class)))
        .thenReturn(reversalJournalEntryId);
    var command =
        new Adjustments.ReverseAdjustment(
            adjustmentId, Money.brl("10.00"), date.plusDays(1), "Correção parcial", "reverse-1");

    AdjustmentReversal reversal = service.reverse(entityId, command);

    assertThat(reversal.amount()).isEqualTo(Money.brl("10.00"));
    assertThat(reversal.journalEntryId()).isEqualTo(reversalJournalEntryId);
    verify(obligations).recordAdjustment(entityId, obligationId, Money.brl("-10.00"));
    verify(reversals).add(reversal);
    ArgumentCaptor<EntryRequest> request = ArgumentCaptor.forClass(EntryRequest.class);
    verify(accounting).postEntry(eq(entityId), request.capture());
    assertThat(request.getValue().lines())
        .extracting("accountId")
        .containsExactly(liabilityAccountId, expenseAccountId);
  }

  @Test
  void rejectsDiscountThatWouldReduceObligationBelowSettledAmountBeforePosting() {
    var command =
        new Adjustments.NewAdjustment(
            obligationId,
            AdjustmentType.DISCOUNT,
            Money.brl("-30.00"),
            date,
            "Desconto",
            liabilityAccountId,
            expenseAccountId,
            "discount-1");
    when(obligations.adjustmentContext(entityId, obligationId))
        .thenReturn(context(ObligationPort.Direction.PAYABLE, "100.00", "80.00"));

    assertThatThrownBy(() -> service.apply(entityId, command))
        .isInstanceOf(AdjustmentException.class);
    verify(accounting, never()).postEntry(eq(entityId), any());
    verify(adjustments, never()).add(any());
  }

  @Test
  void rejectsAdjustmentReversalAboveRemainingAmount() {
    Adjustment adjustment =
        new Adjustment(
            adjustmentId,
            entityId,
            obligationId,
            AdjustmentType.PENALTY,
            Money.brl("10.00"),
            date,
            "Multa",
            liabilityAccountId,
            expenseAccountId,
            UUID.randomUUID(),
            "penalty-existing");
    when(adjustments.findByIdForUpdate(entityId, adjustmentId)).thenReturn(Optional.of(adjustment));
    when(adjustments.totalReversed(
            entityId, adjustmentId, Money.zero(Money.brl("0.00").currency())))
        .thenReturn(Money.brl("4.00"));
    var command =
        new Adjustments.ReverseAdjustment(
            adjustmentId, Money.brl("7.00"), date, "Estorno", "reverse-too-much");

    assertThatThrownBy(() -> service.reverse(entityId, command))
        .isInstanceOf(AdjustmentException.class);
    verify(accounting, never()).postEntry(eq(entityId), any());
    verify(reversals, never()).add(any());
  }

  @Test
  void replaysAdjustmentByIdempotencyKeyWithoutRepeatingEffects() {
    var command =
        new Adjustments.NewAdjustment(
            obligationId,
            AdjustmentType.PENALTY,
            Money.brl("15.00"),
            date,
            "Atraso",
            liabilityAccountId,
            expenseAccountId,
            "penalty-1");
    Adjustment adjustment =
        new Adjustment(
            UUID.randomUUID(),
            entityId,
            obligationId,
            AdjustmentType.PENALTY,
            Money.brl("15.00"),
            date,
            "Atraso",
            liabilityAccountId,
            expenseAccountId,
            UUID.randomUUID(),
            "penalty-1");
    when(adjustments.findByIdempotencyKey(entityId, "penalty-1"))
        .thenReturn(Optional.of(adjustment));

    assertThat(service.apply(entityId, command)).isSameAs(adjustment);
    verify(accounting, never()).postEntry(eq(entityId), any());
    verify(obligations, never()).recordAdjustment(eq(entityId), any(), any());

    var mismatches =
        java.util.List.of(
            new Adjustments.NewAdjustment(
                UUID.randomUUID(),
                command.type(),
                command.delta(),
                command.date(),
                command.reason(),
                command.obligationAccountId(),
                command.resultAccountId(),
                command.idempotencyKey()),
            new Adjustments.NewAdjustment(
                command.obligationId(),
                AdjustmentType.CORRECTION,
                command.delta(),
                command.date(),
                command.reason(),
                command.obligationAccountId(),
                command.resultAccountId(),
                command.idempotencyKey()),
            new Adjustments.NewAdjustment(
                command.obligationId(),
                command.type(),
                Money.brl("16.00"),
                command.date(),
                command.reason(),
                command.obligationAccountId(),
                command.resultAccountId(),
                command.idempotencyKey()),
            new Adjustments.NewAdjustment(
                command.obligationId(),
                command.type(),
                command.delta(),
                date.plusDays(1),
                command.reason(),
                command.obligationAccountId(),
                command.resultAccountId(),
                command.idempotencyKey()),
            new Adjustments.NewAdjustment(
                command.obligationId(),
                command.type(),
                command.delta(),
                command.date(),
                "Outro motivo",
                command.obligationAccountId(),
                command.resultAccountId(),
                command.idempotencyKey()),
            new Adjustments.NewAdjustment(
                command.obligationId(),
                command.type(),
                command.delta(),
                command.date(),
                command.reason(),
                UUID.randomUUID(),
                command.resultAccountId(),
                command.idempotencyKey()),
            new Adjustments.NewAdjustment(
                command.obligationId(),
                command.type(),
                command.delta(),
                command.date(),
                command.reason(),
                command.obligationAccountId(),
                UUID.randomUUID(),
                command.idempotencyKey()));
    mismatches.forEach(
        mismatch ->
            assertThatThrownBy(() -> service.apply(entityId, mismatch))
                .isInstanceOf(AdjustmentException.class));
  }

  @Test
  void mapsReceivableInterestAndDiscountToTheCorrectAccounts() {
    UUID receivableAccountId = UUID.randomUUID();
    UUID revenueAccountId = UUID.randomUUID();
    UUID expenseAccountId = UUID.randomUUID();
    when(obligations.adjustmentContext(entityId, obligationId))
        .thenReturn(context(ObligationPort.Direction.RECEIVABLE, "100.00", "0.00"));
    when(accounting.accountCategories(entityId))
        .thenReturn(
            Map.of(
                receivableAccountId, AccountCategory.ASSET,
                revenueAccountId, AccountCategory.REVENUE,
                expenseAccountId, AccountCategory.EXPENSE));
    when(accounting.postEntry(eq(entityId), any(EntryRequest.class)))
        .thenReturn(UUID.randomUUID(), UUID.randomUUID());

    Adjustment interest =
        service.apply(
            entityId,
            new Adjustments.NewAdjustment(
                obligationId,
                AdjustmentType.INTEREST,
                Money.brl("5.00"),
                date,
                "Juros a receber",
                receivableAccountId,
                revenueAccountId,
                "receivable-interest"));
    Adjustment discount =
        service.apply(
            entityId,
            new Adjustments.NewAdjustment(
                obligationId,
                AdjustmentType.DISCOUNT,
                Money.brl("-3.00"),
                date,
                "Desconto concedido",
                receivableAccountId,
                expenseAccountId,
                "receivable-discount"));

    assertThat(interest.delta()).isEqualTo(Money.brl("5.00"));
    assertThat(discount.delta()).isEqualTo(Money.brl("-3.00"));
    ArgumentCaptor<EntryRequest> request = ArgumentCaptor.forClass(EntryRequest.class);
    verify(accounting, org.mockito.Mockito.times(2)).postEntry(eq(entityId), request.capture());
    assertThat(request.getAllValues().get(0).lines())
        .extracting("accountId")
        .containsExactly(receivableAccountId, revenueAccountId);
    assertThat(request.getAllValues().get(1).lines())
        .extracting("accountId")
        .containsExactly(expenseAccountId, receivableAccountId);
  }

  @Test
  void permitsDiscountExactlyToTheSettledBalanceAndRejectsWrongLiabilityAccount() {
    var discount =
        new Adjustments.NewAdjustment(
            obligationId,
            AdjustmentType.DISCOUNT,
            Money.brl("-20.00"),
            date,
            "Desconto até o liquidado",
            liabilityAccountId,
            expenseAccountId,
            "discount-boundary");
    when(obligations.adjustmentContext(entityId, obligationId))
        .thenReturn(context(ObligationPort.Direction.PAYABLE, "100.00", "80.00"));
    when(accounting.accountCategories(entityId))
        .thenReturn(
            Map.of(
                liabilityAccountId, AccountCategory.LIABILITY,
                expenseAccountId, AccountCategory.REVENUE));
    when(accounting.postEntry(eq(entityId), any(EntryRequest.class))).thenReturn(UUID.randomUUID());

    assertThat(service.apply(entityId, discount).delta()).isEqualTo(Money.brl("-20.00"));

    var wrongLiability =
        new Adjustments.NewAdjustment(
            obligationId,
            AdjustmentType.PENALTY,
            Money.brl("5.00"),
            date,
            "Multa",
            liabilityAccountId,
            expenseAccountId,
            "wrong-liability");
    when(accounting.accountCategories(entityId))
        .thenReturn(
            Map.of(
                liabilityAccountId, AccountCategory.ASSET,
                expenseAccountId, AccountCategory.EXPENSE));
    assertThatThrownBy(() -> service.apply(entityId, wrongLiability))
        .isInstanceOf(AdjustmentException.class);
  }

  @Test
  void allowsReversingExactlyTheRemainingAmount() {
    Adjustment adjustment =
        new Adjustment(
            adjustmentId,
            entityId,
            obligationId,
            AdjustmentType.PENALTY,
            Money.brl("10.00"),
            date,
            "Multa",
            liabilityAccountId,
            expenseAccountId,
            UUID.randomUUID(),
            "penalty-exact-reversal");
    when(adjustments.findByIdForUpdate(entityId, adjustmentId)).thenReturn(Optional.of(adjustment));
    when(adjustments.totalReversed(
            entityId, adjustmentId, Money.zero(Money.brl("0.00").currency())))
        .thenReturn(Money.brl("4.00"));
    when(obligations.adjustmentContext(entityId, obligationId))
        .thenReturn(context(ObligationPort.Direction.PAYABLE, "106.00", "0.00"));
    when(accounting.postEntry(eq(entityId), any(EntryRequest.class))).thenReturn(UUID.randomUUID());
    var command =
        new Adjustments.ReverseAdjustment(
            adjustmentId, Money.brl("6.00"), date, "Saldo exato", "exact-reversal");

    assertThat(service.reverse(entityId, command).amount()).isEqualTo(Money.brl("6.00"));
  }

  @Test
  void rejectsReversalThatWouldTakeAnAdjustedObligationBelowSettledAmount() {
    Adjustment adjustment =
        new Adjustment(
            adjustmentId,
            entityId,
            obligationId,
            AdjustmentType.PENALTY,
            Money.brl("30.00"),
            date,
            "Multa",
            liabilityAccountId,
            expenseAccountId,
            UUID.randomUUID(),
            "penalty-reversal-limit");
    when(adjustments.findByIdForUpdate(entityId, adjustmentId)).thenReturn(Optional.of(adjustment));
    when(adjustments.totalReversed(
            entityId, adjustmentId, Money.zero(Money.brl("0.00").currency())))
        .thenReturn(Money.brl("0.00"));
    when(obligations.adjustmentContext(entityId, obligationId))
        .thenReturn(context(ObligationPort.Direction.PAYABLE, "130.00", "110.00"));
    var command =
        new Adjustments.ReverseAdjustment(
            adjustmentId, Money.brl("25.00"), date, "Acima do elegível", "reverse-below-settled");

    assertThatThrownBy(() -> service.reverse(entityId, command))
        .isInstanceOf(AdjustmentException.class)
        .hasMessageContaining("below settled amount");
    verify(accounting, never()).postEntry(eq(entityId), any());
  }

  @Test
  void replaysConcurrentAdjustmentAfterTheAccountingIdempotencyLock() {
    var command =
        new Adjustments.NewAdjustment(
            obligationId,
            AdjustmentType.PENALTY,
            Money.brl("15.00"),
            date,
            "Atraso",
            liabilityAccountId,
            expenseAccountId,
            "penalty-race");
    Adjustment existing =
        new Adjustment(
            UUID.randomUUID(),
            entityId,
            obligationId,
            AdjustmentType.PENALTY,
            Money.brl("15.00"),
            date,
            "Atraso",
            liabilityAccountId,
            expenseAccountId,
            UUID.randomUUID(),
            "penalty-race");
    when(adjustments.findByIdempotencyKey(entityId, "penalty-race"))
        .thenReturn(Optional.empty(), Optional.of(existing));
    when(obligations.adjustmentContext(entityId, obligationId))
        .thenReturn(context(ObligationPort.Direction.PAYABLE, "100.00", "0.00"));
    when(accounting.accountCategories(entityId))
        .thenReturn(
            Map.of(
                liabilityAccountId, AccountCategory.LIABILITY,
                expenseAccountId, AccountCategory.EXPENSE));
    when(accounting.postEntry(eq(entityId), any(EntryRequest.class)))
        .thenReturn(existing.journalEntryId());

    assertThat(service.apply(entityId, command)).isSameAs(existing);
    verify(obligations, never()).recordAdjustment(eq(entityId), any(), any());
    verify(adjustments, never()).add(any());
  }

  @Test
  void rejectsWrongResultAccountCategoryAndDifferentCurrency() {
    var command =
        new Adjustments.NewAdjustment(
            obligationId,
            AdjustmentType.PENALTY,
            Money.brl("15.00"),
            date,
            "Atraso",
            liabilityAccountId,
            expenseAccountId,
            "wrong-account");
    when(obligations.adjustmentContext(entityId, obligationId))
        .thenReturn(context(ObligationPort.Direction.PAYABLE, "100.00", "0.00"));
    when(accounting.accountCategories(entityId))
        .thenReturn(
            Map.of(
                liabilityAccountId, AccountCategory.LIABILITY,
                expenseAccountId, AccountCategory.REVENUE));
    assertThatThrownBy(() -> service.apply(entityId, command))
        .isInstanceOf(AdjustmentException.class);

    var currencyMismatch =
        new Adjustments.NewAdjustment(
            obligationId,
            AdjustmentType.PENALTY,
            Money.brl("15.00"),
            date,
            "Atraso",
            liabilityAccountId,
            expenseAccountId,
            "currency-mismatch");
    java.util.Currency usdCurrency = java.util.Currency.getInstance("USD");
    Money usdTotal = new Money(new java.math.BigDecimal("100.00"), usdCurrency);
    when(obligations.adjustmentContext(entityId, obligationId))
        .thenReturn(
            new ObligationPort.AdjustmentContext(
                ObligationPort.Direction.PAYABLE, usdTotal, Money.zero(usdCurrency), usdTotal));
    assertThatThrownBy(() -> service.apply(entityId, currencyMismatch))
        .isInstanceOf(AdjustmentException.class);
  }

  @Test
  void replaysConcurrentAdjustmentReversalAndRejectsCurrencyMismatch() {
    Adjustment adjustment =
        new Adjustment(
            adjustmentId,
            entityId,
            obligationId,
            AdjustmentType.PENALTY,
            Money.brl("10.00"),
            date,
            "Multa",
            liabilityAccountId,
            expenseAccountId,
            UUID.randomUUID(),
            "penalty-for-reversal");
    var command =
        new Adjustments.ReverseAdjustment(
            adjustmentId, Money.brl("5.00"), date, "Estorno parcial", "reversal-race");
    AdjustmentReversal existing =
        new AdjustmentReversal(
            UUID.randomUUID(),
            entityId,
            adjustmentId,
            Money.brl("5.00"),
            date,
            "Estorno parcial",
            UUID.randomUUID(),
            "reversal-race");
    when(reversals.findByIdempotencyKey(entityId, "reversal-race"))
        .thenReturn(Optional.empty(), Optional.of(existing));
    when(adjustments.findByIdForUpdate(entityId, adjustmentId)).thenReturn(Optional.of(adjustment));

    assertThat(service.reverse(entityId, command)).isSameAs(existing);
    verify(accounting, never()).postEntry(eq(entityId), any());
    verify(reversals, never()).add(any());

    when(reversals.findByIdempotencyKey(entityId, "usd-reversal")).thenReturn(Optional.empty());
    when(adjustments.totalReversed(
            entityId, adjustmentId, Money.zero(Money.brl("0.00").currency())))
        .thenReturn(Money.brl("0.00"));
    when(obligations.adjustmentContext(entityId, obligationId))
        .thenReturn(context(ObligationPort.Direction.PAYABLE, "110.00", "0.00"));
    Money usd = new Money(new java.math.BigDecimal("5.00"), java.util.Currency.getInstance("USD"));
    var wrongCurrency =
        new Adjustments.ReverseAdjustment(adjustmentId, usd, date, "Estorno", "usd-reversal");
    assertThatThrownBy(() -> service.reverse(entityId, wrongCurrency))
        .isInstanceOf(AdjustmentException.class);
  }

  @Test
  void rejectsMissingAdjustmentCommandFieldsAndInvalidText() {
    assertThatThrownBy(
            () ->
                service.apply(
                    entityId,
                    new Adjustments.NewAdjustment(
                        null,
                        AdjustmentType.PENALTY,
                        Money.brl("1.00"),
                        date,
                        "Motivo",
                        liabilityAccountId,
                        expenseAccountId,
                        "key")))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(
            () ->
                service.apply(
                    entityId,
                    new Adjustments.NewAdjustment(
                        obligationId,
                        null,
                        Money.brl("1.00"),
                        date,
                        "Motivo",
                        liabilityAccountId,
                        expenseAccountId,
                        "key")))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(
            () ->
                service.apply(
                    entityId,
                    new Adjustments.NewAdjustment(
                        obligationId,
                        AdjustmentType.PENALTY,
                        null,
                        date,
                        "Motivo",
                        liabilityAccountId,
                        expenseAccountId,
                        "key")))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(
            () ->
                service.apply(
                    entityId,
                    new Adjustments.NewAdjustment(
                        obligationId,
                        AdjustmentType.PENALTY,
                        Money.brl("1.00"),
                        null,
                        "Motivo",
                        liabilityAccountId,
                        expenseAccountId,
                        "key")))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(
            () ->
                service.apply(
                    entityId,
                    new Adjustments.NewAdjustment(
                        obligationId,
                        AdjustmentType.PENALTY,
                        Money.brl("1.00"),
                        date,
                        "Motivo",
                        null,
                        expenseAccountId,
                        "key")))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(
            () ->
                service.apply(
                    entityId,
                    new Adjustments.NewAdjustment(
                        obligationId,
                        AdjustmentType.PENALTY,
                        Money.brl("1.00"),
                        date,
                        "Motivo",
                        liabilityAccountId,
                        null,
                        "key")))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(
            () ->
                service.apply(
                    entityId,
                    new Adjustments.NewAdjustment(
                        obligationId,
                        AdjustmentType.PENALTY,
                        Money.brl("1.00"),
                        date,
                        " ",
                        liabilityAccountId,
                        expenseAccountId,
                        "key")))
        .isInstanceOf(AdjustmentException.class);
    assertThatThrownBy(
            () ->
                service.apply(
                    entityId,
                    new Adjustments.NewAdjustment(
                        obligationId,
                        AdjustmentType.PENALTY,
                        Money.brl("1.00"),
                        date,
                        "Motivo",
                        liabilityAccountId,
                        expenseAccountId,
                        " ".repeat(97))))
        .isInstanceOf(AdjustmentException.class);
  }

  @Test
  void rejectsMissingReversalFieldsAndReplaysMatchingReversal() {
    assertThatThrownBy(
            () ->
                service.reverse(
                    entityId,
                    new Adjustments.ReverseAdjustment(
                        null, Money.brl("1.00"), date, "Motivo", "key")))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(
            () ->
                service.reverse(
                    entityId,
                    new Adjustments.ReverseAdjustment(adjustmentId, null, date, "Motivo", "key")))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(
            () ->
                service.reverse(
                    entityId,
                    new Adjustments.ReverseAdjustment(
                        adjustmentId, Money.brl("1.00"), null, "Motivo", "key")))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(
            () ->
                service.reverse(
                    entityId,
                    new Adjustments.ReverseAdjustment(
                        adjustmentId, Money.brl("1.00"), date, " ", "key")))
        .isInstanceOf(AdjustmentException.class);
    assertThatThrownBy(
            () ->
                service.reverse(
                    entityId,
                    new Adjustments.ReverseAdjustment(
                        adjustmentId, Money.brl("1.00"), date, "Motivo", " ".repeat(97))))
        .isInstanceOf(AdjustmentException.class);

    AdjustmentReversal existing =
        new AdjustmentReversal(
            UUID.randomUUID(),
            entityId,
            adjustmentId,
            Money.brl("1.00"),
            date,
            "Motivo",
            UUID.randomUUID(),
            "reverse-existing");
    var command =
        new Adjustments.ReverseAdjustment(
            adjustmentId, Money.brl("1.00"), date, "Motivo", "reverse-existing");
    when(reversals.findByIdempotencyKey(entityId, "reverse-existing"))
        .thenReturn(Optional.of(existing));
    assertThat(service.reverse(entityId, command)).isSameAs(existing);
    var mismatch =
        new Adjustments.ReverseAdjustment(
            adjustmentId, Money.brl("2.00"), date, "Motivo", "reverse-existing");
    assertThatThrownBy(() -> service.reverse(entityId, mismatch))
        .isInstanceOf(AdjustmentException.class);
    var mismatchedAdjustment =
        new Adjustments.ReverseAdjustment(
            UUID.randomUUID(), Money.brl("1.00"), date, "Motivo", "reverse-existing");
    var mismatchedDate =
        new Adjustments.ReverseAdjustment(
            adjustmentId, Money.brl("1.00"), date.plusDays(1), "Motivo", "reverse-existing");
    var mismatchedReason =
        new Adjustments.ReverseAdjustment(
            adjustmentId, Money.brl("1.00"), date, "Outro", "reverse-existing");
    for (var request : java.util.List.of(mismatchedAdjustment, mismatchedDate, mismatchedReason)) {
      assertThatThrownBy(() -> service.reverse(entityId, request))
          .isInstanceOf(AdjustmentException.class);
    }
  }

  private static ObligationPort.AdjustmentContext context(
      ObligationPort.Direction direction, String total, String settled) {
    Money totalAmount = Money.brl(total);
    Money settledAmount = Money.brl(settled);
    return new ObligationPort.AdjustmentContext(
        direction, totalAmount, settledAmount, totalAmount.subtract(settledAmount));
  }
}
