package com.finances.treasury.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.accounting.api.AccountingPort;
import com.finances.obligation.api.ObligationPort;
import com.finances.treasury.domain.TreasuryAccount;
import com.finances.treasury.domain.TreasuryAccountKind;
import com.finances.treasury.domain.TreasuryAccountRepository;
import com.finances.treasury.domain.TreasuryException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TreasuryQueriesTest {

  private final TreasuryAccountRepository accounts = mock(TreasuryAccountRepository.class);
  private final AccountingPort accounting = mock(AccountingPort.class);
  private final ObligationPort obligations = mock(ObligationPort.class);
  private final TreasuryQueries queries = new TreasuryQueries(accounts, accounting, obligations);
  private final FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());
  private final LocalDate asOf = LocalDate.of(2027, 1, 31);

  @Test
  void positionSeparatesAvailableCashFromCardLiability() {
    UUID cashId = UUID.randomUUID();
    UUID bankId = UUID.randomUUID();
    UUID cardId = UUID.randomUUID();
    when(accounts.findActive(entityId))
        .thenReturn(
            List.of(
                account(cashId, TreasuryAccountKind.CASH),
                account(bankId, TreasuryAccountKind.BANK),
                account(cardId, TreasuryAccountKind.CREDIT_CARD)));
    when(accounting.balance(entityId, cashId, asOf)).thenReturn(Money.brl("35.00"));
    when(accounting.balance(entityId, bankId, asOf)).thenReturn(Money.brl("965.00"));
    when(accounting.balance(entityId, cardId, asOf)).thenReturn(Money.brl("200.00"));

    TreasuryQueries.LiquidityPosition position = queries.position(entityId, asOf);

    assertThat(position.available()).isEqualTo(Money.brl("1000.00"));
    assertThat(position.accounts()).hasSize(3);
    assertThat(position.accounts())
        .filteredOn(TreasuryQueries.AccountBalance::includedInAvailable)
        .hasSize(2);
    assertThat(position.accounts())
        .filteredOn(balance -> !balance.includedInAvailable())
        .singleElement()
        .extracting(TreasuryQueries.AccountBalance::balance)
        .isEqualTo(Money.brl("200.00"));
  }

  @Test
  void cashFlowSeparatesRealizedFromProjectedAmounts() {
    UUID bankId = UUID.randomUUID();
    LocalDate from = LocalDate.of(2027, 2, 1);
    LocalDate to = LocalDate.of(2027, 2, 28);
    when(accounts.findActive(entityId))
        .thenReturn(List.of(account(bankId, TreasuryAccountKind.BANK)));
    when(accounting.balance(entityId, bankId, from.minusDays(1))).thenReturn(Money.brl("100.00"));
    when(accounting.accountMovements(entityId, bankId, from, to))
        .thenReturn(
            List.of(
                movement("sale", true, "50.00", from.plusDays(2)),
                movement("bill", false, "20.00", from.plusDays(3))));
    when(obligations.dueItems(entityId, from, to))
        .thenReturn(
            List.of(
                new ObligationPort.DueItem(
                    UUID.randomUUID(),
                    ObligationPort.Direction.RECEIVABLE,
                    from.plusDays(5),
                    Money.brl("30.00")),
                new ObligationPort.DueItem(
                    UUID.randomUUID(),
                    ObligationPort.Direction.PAYABLE,
                    from.plusDays(6),
                    Money.brl("10.00"))));

    TreasuryQueries.CashFlowReport report = queries.cashFlow(entityId, from, to);

    assertThat(report.openingAvailable()).isEqualTo(Money.brl("100.00"));
    assertThat(report.realizedInflows()).isEqualTo(Money.brl("50.00"));
    assertThat(report.realizedOutflows()).isEqualTo(Money.brl("-20.00"));
    assertThat(report.projectedReceivables()).isEqualTo(Money.brl("30.00"));
    assertThat(report.projectedPayables()).isEqualTo(Money.brl("10.00"));
    assertThat(report.projectedClosingAvailable()).isEqualTo(Money.brl("150.00"));
    assertThat(report.items()).filteredOn(TreasuryQueries.CashFlowItem::projected).hasSize(2);
  }

  @Test
  void rejectsMixedCurrenciesAndInvalidRange() {
    UUID bankId = UUID.randomUUID();
    UUID otherId = UUID.randomUUID();
    LocalDate from = LocalDate.of(2027, 2, 1);
    LocalDate to = LocalDate.of(2027, 2, 28);
    when(accounts.findActive(entityId))
        .thenReturn(
            List.of(
                account(bankId, TreasuryAccountKind.BANK),
                account(otherId, TreasuryAccountKind.CASH)));
    when(accounting.balance(entityId, bankId, from.minusDays(1))).thenReturn(Money.brl("100.00"));
    when(accounting.balance(entityId, otherId, from.minusDays(1)))
        .thenReturn(
            new Money(new java.math.BigDecimal("10.00"), java.util.Currency.getInstance("USD")));
    assertThatThrownBy(() -> queries.cashFlow(entityId, from, to))
        .isInstanceOf(TreasuryException.class);
    assertThatThrownBy(() -> queries.cashFlow(entityId, to, from))
        .isInstanceOf(TreasuryException.class);
  }

  @Test
  void returnsZeroWhenNoAccountsAreConfiguredAndRejectsPositionCurrencyMix() {
    when(accounts.findActive(entityId)).thenReturn(List.of());
    assertThat(queries.position(entityId, asOf).available()).isEqualTo(Money.brl("0.00"));

    UUID bankId = UUID.randomUUID();
    UUID cashId = UUID.randomUUID();
    when(accounts.findActive(entityId))
        .thenReturn(
            List.of(
                account(bankId, TreasuryAccountKind.BANK),
                account(cashId, TreasuryAccountKind.CASH)));
    when(accounting.balance(entityId, bankId, asOf)).thenReturn(Money.brl("1.00"));
    when(accounting.balance(entityId, cashId, asOf))
        .thenReturn(
            new Money(new java.math.BigDecimal("2.00"), java.util.Currency.getInstance("USD")));
    assertThatThrownBy(() -> queries.position(entityId, asOf))
        .isInstanceOf(TreasuryException.class);
  }

  private TreasuryAccount account(UUID id, TreasuryAccountKind kind) {
    return new TreasuryAccount(UUID.randomUUID(), entityId, id, kind, true);
  }

  private AccountingPort.AccountMovement movement(
      String key, boolean increases, String amount, LocalDate date) {
    return new AccountingPort.AccountMovement(
        UUID.nameUUIDFromBytes(key.getBytes(java.nio.charset.StandardCharsets.UTF_8)),
        date,
        key,
        null,
        increases,
        Money.brl(amount));
  }
}
