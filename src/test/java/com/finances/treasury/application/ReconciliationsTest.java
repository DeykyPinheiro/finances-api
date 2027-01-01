package com.finances.treasury.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.accounting.api.AccountingPort;
import com.finances.treasury.domain.Reconciliation;
import com.finances.treasury.domain.ReconciliationRepository;
import com.finances.treasury.domain.ReconciliationStatus;
import com.finances.treasury.domain.TreasuryAccount;
import com.finances.treasury.domain.TreasuryAccountKind;
import com.finances.treasury.domain.TreasuryAccountRepository;
import com.finances.treasury.domain.TreasuryException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReconciliationsTest {

  private final TreasuryAccountRepository accounts = mock(TreasuryAccountRepository.class);
  private final ReconciliationRepository repository = mock(ReconciliationRepository.class);
  private final AccountingPort accounting = mock(AccountingPort.class);
  private final Reconciliations service = new Reconciliations(accounts, repository, accounting);
  private final FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());
  private final UUID accountId = UUID.randomUUID();
  private final UUID ledgerEntry = UUID.randomUUID();
  private final LocalDate from = LocalDate.of(2027, 1, 1);
  private final LocalDate to = LocalDate.of(2027, 1, 31);
  private final TreasuryAccount account =
      new TreasuryAccount(UUID.randomUUID(), entityId, accountId, TreasuryAccountKind.BANK, true);

  @Test
  void recordsMatchesMissingDuplicateAndDivergentStatementLines() {
    UUID secondEntry = UUID.randomUUID();
    UUID missingStatementEntry = UUID.randomUUID();
    when(repository.findByIdempotencyKey(entityId, "reconcile-1")).thenReturn(Optional.empty());
    when(accounts.findActive(entityId)).thenReturn(List.of(account));
    when(accounting.accountMovements(entityId, accountId, from, to))
        .thenReturn(
            List.of(
                movement(ledgerEntry, from.plusDays(1), true, "50.00"),
                movement(secondEntry, from.plusDays(2), false, "10.00"),
                movement(missingStatementEntry, from.plusDays(5), false, "1.00")));
    when(accounting.balance(entityId, accountId, to)).thenReturn(Money.brl("40.00"));
    when(repository.add(org.mockito.ArgumentMatchers.any(Reconciliation.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    var request =
        new Reconciliations.NewReconciliation(
            account.id(),
            from,
            to,
            Money.brl("42.00"),
            "Diferença de tarifa",
            "reconcile-1",
            List.of(
                new Reconciliations.StatementLine(
                    "row-1", from.plusDays(1), Money.brl("50.00"), ledgerEntry),
                new Reconciliations.StatementLine(
                    "row-2", from.plusDays(2), Money.brl("-11.00"), secondEntry),
                new Reconciliations.StatementLine(
                    "row-3", from.plusDays(3), Money.brl("5.00"), null),
                new Reconciliations.StatementLine(
                    "row-3", from.plusDays(4), Money.brl("2.00"), UUID.randomUUID()),
                new Reconciliations.StatementLine(
                    "row-4", from.plusDays(6), Money.brl("3.00"), UUID.randomUUID()),
                new Reconciliations.StatementLine(
                    "row-5", from.plusDays(1), Money.brl("50.00"), ledgerEntry)));

    Reconciliation result = service.reconcile(entityId, request);

    assertThat(result.difference()).isEqualTo(Money.brl("2.00"));
    assertThat(result.items())
        .extracting("status")
        .containsExactly(
            ReconciliationStatus.MATCHED,
            ReconciliationStatus.DIVERGENT_AMOUNT_OR_DATE,
            ReconciliationStatus.MISSING_IN_LEDGER,
            ReconciliationStatus.DUPLICATE_STATEMENT_LINE,
            ReconciliationStatus.UNKNOWN_LEDGER_ENTRY,
            ReconciliationStatus.DUPLICATE_STATEMENT_LINE,
            ReconciliationStatus.MISSING_IN_STATEMENT);
    assertThat(result.items())
        .filteredOn(item -> item.status() == ReconciliationStatus.MISSING_IN_STATEMENT)
        .singleElement()
        .extracting("journalEntryId")
        .isEqualTo(missingStatementEntry);
  }

  @Test
  void replaysMatchingRequestAndRejectsDifferentRequest() {
    var request =
        new Reconciliations.NewReconciliation(
            account.id(), from, to, Money.brl("0.00"), "Fechamento", "same-key", List.of());
    Reconciliation existing =
        new Reconciliation(
            UUID.randomUUID(),
            entityId,
            account.id(),
            from,
            to,
            Money.brl("0.00"),
            Money.brl("0.00"),
            Money.brl("0.00"),
            "Fechamento",
            "same-key",
            List.of());
    when(repository.findByIdempotencyKey(entityId, "same-key")).thenReturn(Optional.of(existing));
    assertThat(service.reconcile(entityId, request)).isSameAs(existing);
    assertThatThrownBy(
            () ->
                service.reconcile(
                    entityId,
                    new Reconciliations.NewReconciliation(
                        account.id(),
                        from,
                        to,
                        Money.brl("1.00"),
                        "Fechamento",
                        "same-key",
                        List.of())))
        .isInstanceOf(TreasuryException.class);
    verify(accounting, never()).balance(entityId, accountId, to);
  }

  @Test
  void refusesToReconcileCardAndDifferentCurrencies() {
    TreasuryAccount card =
        new TreasuryAccount(
            UUID.randomUUID(), entityId, accountId, TreasuryAccountKind.CREDIT_CARD, true);
    when(repository.findByIdempotencyKey(entityId, "card")).thenReturn(Optional.empty());
    when(accounts.findActive(entityId)).thenReturn(List.of(card));
    var cardRequest =
        new Reconciliations.NewReconciliation(
            card.id(), from, to, Money.brl("0.00"), "Motivo", "card", List.of());
    assertThatThrownBy(() -> service.reconcile(entityId, cardRequest))
        .isInstanceOf(TreasuryException.class);

    when(accounts.findActive(entityId)).thenReturn(List.of(account));
    when(repository.findByIdempotencyKey(entityId, "currency")).thenReturn(Optional.empty());
    var foreignLine =
        new Reconciliations.StatementLine(
            "usd",
            from,
            new Money(new java.math.BigDecimal("1.00"), java.util.Currency.getInstance("USD")),
            null);
    var currencyRequest =
        new Reconciliations.NewReconciliation(
            account.id(), from, to, Money.brl("0.00"), "Motivo", "currency", List.of(foreignLine));
    assertThatThrownBy(() -> service.reconcile(entityId, currencyRequest))
        .isInstanceOf(TreasuryException.class);

    when(repository.findByIdempotencyKey(entityId, "missing-account")).thenReturn(Optional.empty());
    when(accounts.findActive(entityId)).thenReturn(List.of());
    var missingAccount =
        new Reconciliations.NewReconciliation(
            UUID.randomUUID(), from, to, Money.brl("0.00"), "Motivo", "missing-account", List.of());
    assertThatThrownBy(() -> service.reconcile(entityId, missingAccount))
        .isInstanceOf(TreasuryException.class);
  }

  @Test
  void rejectsInvalidRangesReasonsKeysAndStatementLines() {
    assertThatThrownBy(
            () ->
                service.reconcile(
                    entityId,
                    new Reconciliations.NewReconciliation(
                        account.id(), to, from, Money.brl("0.00"), "Motivo", "range", List.of())))
        .isInstanceOf(TreasuryException.class);
    assertThatThrownBy(
            () ->
                service.reconcile(
                    entityId,
                    new Reconciliations.NewReconciliation(
                        account.id(), from, to, Money.brl("0.00"), "Motivo", "lines", null)))
        .isInstanceOf(TreasuryException.class);
    for (var request :
        List.of(
            new Reconciliations.NewReconciliation(
                account.id(), from, to, Money.brl("0.00"), " ", "reason", List.of()),
            new Reconciliations.NewReconciliation(
                account.id(),
                from,
                to,
                Money.brl("0.00"),
                "r".repeat(256),
                "long-reason",
                List.of()),
            new Reconciliations.NewReconciliation(
                account.id(), from, to, Money.brl("0.00"), "Motivo", " ", List.of()),
            new Reconciliations.NewReconciliation(
                account.id(), from, to, Money.brl("0.00"), "Motivo", "k".repeat(101), List.of()),
            new Reconciliations.NewReconciliation(
                account.id(),
                from,
                to,
                Money.brl("0.00"),
                "Motivo",
                "outside",
                List.of(
                    new Reconciliations.StatementLine(
                        "late", to.plusDays(1), Money.brl("1.00"), null))),
            new Reconciliations.NewReconciliation(
                account.id(),
                from,
                to,
                Money.brl("0.00"),
                "Motivo",
                "zero",
                List.of(
                    new Reconciliations.StatementLine("zero", from, Money.brl("0.00"), null))))) {
      assertThatThrownBy(() -> service.reconcile(entityId, request))
          .isInstanceOf(TreasuryException.class);
    }
    assertThatThrownBy(
            () ->
                new Reconciliations.NewReconciliation(
                    account.id(),
                    from,
                    to,
                    Money.brl("0.00"),
                    "Motivo",
                    "null-line",
                    List.of(null)))
        .isInstanceOf(NullPointerException.class);
  }

  private AccountingPort.AccountMovement movement(
      UUID id, LocalDate date, boolean increase, String amount) {
    return new AccountingPort.AccountMovement(
        id, date, "movimento", null, increase, Money.brl(amount));
  }
}
