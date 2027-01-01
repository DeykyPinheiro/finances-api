package com.finances.treasury.application;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.accounting.api.AccountingPort;
import com.finances.obligation.api.ObligationPort;
import com.finances.treasury.domain.TreasuryAccount;
import com.finances.treasury.domain.TreasuryAccountKind;
import com.finances.treasury.domain.TreasuryAccountRepository;
import com.finances.treasury.domain.TreasuryException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Saldos de caixa e projeções reconstruídos dos lançamentos e obrigações vigentes. */
@Service
@Transactional(readOnly = true)
public class TreasuryQueries {

  public record AccountBalance(
      UUID accountId, TreasuryAccountKind kind, Money balance, boolean includedInAvailable) {}

  public record LiquidityPosition(LocalDate asOf, List<AccountBalance> accounts, Money available) {
    public LiquidityPosition {
      accounts = List.copyOf(accounts);
    }
  }

  public record CashFlowItem(
      LocalDate date, String description, Money amount, boolean projected, UUID referenceId) {}

  public record CashFlowReport(
      LocalDate from,
      LocalDate to,
      Money openingAvailable,
      List<CashFlowItem> items,
      Money realizedInflows,
      Money realizedOutflows,
      Money projectedReceivables,
      Money projectedPayables,
      Money projectedClosingAvailable) {
    public CashFlowReport {
      items = List.copyOf(items);
    }
  }

  private record RealizedFlow(
      Money opening, List<CashFlowItem> items, Money inflows, Money outflows) {}

  private record ProjectedFlow(List<CashFlowItem> items, Money receivables, Money payables) {}

  private final TreasuryAccountRepository accounts;
  private final AccountingPort accounting;
  private final ObligationPort obligations;

  public TreasuryQueries(
      TreasuryAccountRepository accounts, AccountingPort accounting, ObligationPort obligations) {
    this.accounts = accounts;
    this.accounting = accounting;
    this.obligations = obligations;
  }

  public LiquidityPosition position(FinancialEntityId entityId, LocalDate asOf) {
    Objects.requireNonNull(asOf, "asOf");
    List<TreasuryAccount> configured = accounts.findActive(entityId);
    Currency currency = currencyOf(configured, entityId, asOf);
    Money available = Money.zero(currency);
    List<AccountBalance> balances = new ArrayList<>();
    for (TreasuryAccount account : configured) {
      Money balance = accounting.balance(entityId, account.accountId(), asOf);
      requireCurrency(currency, balance);
      boolean availableAccount = account.kind() != TreasuryAccountKind.CREDIT_CARD;
      if (availableAccount) {
        available = available.add(balance);
      }
      balances.add(
          new AccountBalance(account.accountId(), account.kind(), balance, availableAccount));
    }
    return new LiquidityPosition(asOf, balances, available);
  }

  public CashFlowReport cashFlow(FinancialEntityId entityId, LocalDate from, LocalDate to) {
    requireRange(from, to);
    List<TreasuryAccount> liquidAccounts =
        accounts.findActive(entityId).stream()
            .filter(account -> account.kind() != TreasuryAccountKind.CREDIT_CARD)
            .toList();
    Currency currency = currencyOf(liquidAccounts, entityId, from.minusDays(1));
    RealizedFlow realized = realizedFlow(entityId, liquidAccounts, from, to, currency);
    ProjectedFlow projected = projectedFlow(entityId, from, to, currency);
    List<CashFlowItem> items = new ArrayList<>(realized.items());
    items.addAll(projected.items());
    items.sort(java.util.Comparator.comparing(CashFlowItem::date));
    Money closing =
        realized
            .opening()
            .add(realized.inflows())
            .add(realized.outflows())
            .add(projected.receivables())
            .subtract(projected.payables());
    return new CashFlowReport(
        from,
        to,
        realized.opening(),
        items,
        realized.inflows(),
        realized.outflows(),
        projected.receivables(),
        projected.payables(),
        closing);
  }

  private RealizedFlow realizedFlow(
      FinancialEntityId entityId,
      List<TreasuryAccount> liquidAccounts,
      LocalDate from,
      LocalDate to,
      Currency currency) {
    Money opening = Money.zero(currency);
    List<CashFlowItem> items = new ArrayList<>();
    Money inflows = Money.zero(currency);
    Money outflows = Money.zero(currency);
    for (TreasuryAccount account : liquidAccounts) {
      Money initial = accounting.balance(entityId, account.accountId(), from.minusDays(1));
      requireCurrency(currency, initial);
      opening = opening.add(initial);
      for (AccountingPort.AccountMovement movement :
          accounting.accountMovements(entityId, account.accountId(), from, to)) {
        requireCurrency(currency, movement.amount());
        Money signed = signed(movement.amount(), movement.increasesBalance());
        items.add(
            new CashFlowItem(
                movement.date(), movement.description(), signed, false, movement.journalEntryId()));
        if (signed.amount().signum() >= 0) {
          inflows = inflows.add(signed);
        } else {
          outflows = outflows.add(signed);
        }
      }
    }
    return new RealizedFlow(opening, items, inflows, outflows);
  }

  private ProjectedFlow projectedFlow(
      FinancialEntityId entityId, LocalDate from, LocalDate to, Currency currency) {
    List<CashFlowItem> items = new ArrayList<>();
    Money receivables = Money.zero(currency);
    Money payables = Money.zero(currency);
    for (ObligationPort.DueItem due : obligations.dueItems(entityId, from, to)) {
      requireCurrency(currency, due.pendingBalance());
      boolean inflow = due.direction() == ObligationPort.Direction.RECEIVABLE;
      Money amount = signed(due.pendingBalance(), inflow);
      items.add(
          new CashFlowItem(
              due.dueDate(),
              inflow ? "Recebimento previsto" : "Pagamento previsto",
              amount,
              true,
              due.obligationId()));
      if (inflow) {
        receivables = receivables.add(due.pendingBalance());
      } else {
        payables = payables.add(due.pendingBalance());
      }
    }
    return new ProjectedFlow(items, receivables, payables);
  }

  private Currency currencyOf(
      List<TreasuryAccount> configured, FinancialEntityId entityId, LocalDate asOf) {
    if (configured.isEmpty()) {
      return Currency.getInstance("BRL");
    }
    return accounting.balance(entityId, configured.get(0).accountId(), asOf).currency();
  }

  private static Money signed(Money amount, boolean positive) {
    return positive ? amount : new Money(amount.amount().negate(), amount.currency());
  }

  private static void requireCurrency(Currency expected, Money actual) {
    if (!expected.equals(actual.currency())) {
      throw new TreasuryException("Failed to combine treasury amounts in different currencies");
    }
  }

  private static void requireRange(LocalDate from, LocalDate to) {
    if (from == null || to == null || from.isAfter(to)) {
      throw new TreasuryException("Failed to validate cash flow period");
    }
  }
}
