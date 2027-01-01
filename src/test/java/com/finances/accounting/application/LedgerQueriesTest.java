package com.finances.accounting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.accounting.domain.Account;
import com.finances.accounting.domain.AccountRepository;
import com.finances.accounting.domain.AccountType;
import com.finances.accounting.domain.AccountingException;
import com.finances.accounting.domain.JournalEntry;
import com.finances.accounting.domain.JournalEntryRepository;
import com.finances.accounting.domain.JournalLine;
import com.finances.accounting.domain.Nature;
import com.finances.accounting.domain.Side;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LedgerQueriesTest {

  private final AccountRepository accounts = mock(AccountRepository.class);
  private final JournalEntryRepository entries = mock(JournalEntryRepository.class);
  private final LedgerQueries queries = new LedgerQueries(accounts, entries);
  private final FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());

  private final Account cash =
      new Account(
          UUID.randomUUID(),
          entityId,
          null,
          "1.1",
          "Caixa",
          AccountType.ASSET,
          Nature.DEBIT,
          true,
          true);
  private final Account revenue =
      new Account(
          UUID.randomUUID(),
          entityId,
          null,
          "3.1",
          "Receita",
          AccountType.REVENUE,
          Nature.CREDIT,
          true,
          true);

  @Test
  void buildsJournalAndStatementWithOpeningAndRunningBalances() {
    LocalDate d1 = LocalDate.of(2026, 12, 1);
    LocalDate d2 = LocalDate.of(2026, 12, 10);
    LocalDate d3 = LocalDate.of(2026, 12, 15);
    LocalDate d4 = LocalDate.of(2026, 12, 31);

    JournalEntry openingEntry =
        JournalEntry.post(
            entityId,
            d1,
            Instant.EPOCH,
            "Abertura",
            "k1",
            List.of(
                new JournalLine(cash.id(), Side.DEBIT, Money.brl("100.00")),
                new JournalLine(revenue.id(), Side.CREDIT, Money.brl("100.00"))));
    JournalEntry sale =
        JournalEntry.post(
            entityId,
            d2,
            Instant.EPOCH.plusSeconds(10),
            "Venda",
            "k2",
            List.of(
                new JournalLine(cash.id(), Side.DEBIT, Money.brl("50.00")),
                new JournalLine(revenue.id(), Side.CREDIT, Money.brl("50.00"))));
    JournalEntry reversal = sale.reverse(d3, Instant.EPOCH.plusSeconds(20), "Estorno", "k3");

    when(accounts.findAll(entityId)).thenReturn(List.of(cash, revenue));
    when(entries.findUpTo(entityId, d2.minusDays(1))).thenReturn(List.of(openingEntry));
    when(entries.findByPeriod(entityId, d2, d4)).thenReturn(List.of(sale, reversal));
    when(entries.findUpTo(entityId, d4)).thenReturn(List.of(openingEntry, sale, reversal));

    assertThat(queries.journal(entityId, d2, d4)).containsExactly(sale, reversal);
    assertThat(queries.balance(entityId, cash.id(), d4)).isEqualTo(Money.brl("100.00"));
    assertThat(queries.balance(entityId, revenue.id(), d4)).isEqualTo(Money.brl("100.00"));

    LedgerQueries.AccountStatement statement = queries.statement(entityId, cash.id(), d2, d4);
    assertThat(statement.openingBalance()).isEqualTo(Money.brl("100.00"));
    assertThat(statement.closingBalance()).isEqualTo(Money.brl("100.00"));
    assertThat(statement.movements()).hasSize(2);
    assertThat(statement.movements().get(0).runningBalance()).isEqualTo(Money.brl("150.00"));
    assertThat(statement.movements().get(1).runningBalance()).isEqualTo(Money.brl("100.00"));
    assertThat(statement.movements().get(1).reversalOf()).isEqualTo(sale.id());
  }

  @Test
  void handlesEmptyBalancesInvalidRangesUnknownAccountAndMixedCurrencies() {
    LocalDate d1 = LocalDate.of(2026, 12, 1);
    LocalDate d2 = LocalDate.of(2026, 12, 10);
    when(accounts.findAll(entityId)).thenReturn(List.of(cash));
    when(entries.findUpTo(entityId, d2)).thenReturn(List.of());
    when(entries.findUpTo(entityId, d1.minusDays(1))).thenReturn(List.of());
    when(entries.findByPeriod(entityId, d1, d2)).thenReturn(List.of());

    assertThat(queries.balance(entityId, cash.id(), d2)).isEqualTo(Money.brl("0.00"));
    LedgerQueries.AccountStatement emptyStatement = queries.statement(entityId, cash.id(), d1, d2);
    assertThat(emptyStatement.openingBalance()).isEqualTo(Money.brl("0.00"));
    assertThat(emptyStatement.closingBalance()).isEqualTo(Money.brl("0.00"));
    assertThat(emptyStatement.movements()).isEmpty();

    assertThatThrownBy(() -> queries.journal(entityId, d2, d1))
        .isInstanceOf(AccountingException.class);
    assertThatThrownBy(() -> queries.journal(entityId, null, d1))
        .isInstanceOf(AccountingException.class);
    assertThatThrownBy(() -> queries.journal(entityId, d1, null))
        .isInstanceOf(AccountingException.class);
    assertThatThrownBy(() -> queries.balance(entityId, UUID.randomUUID(), d2))
        .isInstanceOf(AccountingException.class);

    JournalEntry brl =
        JournalEntry.post(
            entityId,
            d1,
            Instant.EPOCH,
            "BRL",
            "k1",
            List.of(
                new JournalLine(cash.id(), Side.DEBIT, Money.brl("10.00")),
                new JournalLine(revenue.id(), Side.CREDIT, Money.brl("10.00"))));
    Money usdTen = new Money(new BigDecimal("10.00"), Currency.getInstance("USD"));
    JournalEntry usd =
        JournalEntry.post(
            entityId,
            d2,
            Instant.EPOCH.plusSeconds(1),
            "USD",
            "k2",
            List.of(
                new JournalLine(cash.id(), Side.DEBIT, usdTen),
                new JournalLine(revenue.id(), Side.CREDIT, usdTen)));
    when(entries.findUpTo(entityId, d2)).thenReturn(List.of(brl, usd));
    assertThatThrownBy(() -> queries.balance(entityId, cash.id(), d2))
        .isInstanceOf(AccountingException.class)
        .hasMessageContaining("multiple currencies");
  }

  @Test
  void exposesAccountMovementsWithBalanceDirectionAndReversalReference() {
    LocalDate date = LocalDate.of(2027, 1, 5);
    JournalEntry receipt =
        JournalEntry.post(
            entityId,
            date,
            Instant.EPOCH,
            "Recebimento",
            "movement-1",
            List.of(
                new JournalLine(cash.id(), Side.DEBIT, Money.brl("25.00")),
                new JournalLine(revenue.id(), Side.CREDIT, Money.brl("25.00"))));
    JournalEntry reversal =
        receipt.reverse(date.plusDays(1), Instant.EPOCH.plusSeconds(1), "Estorno", "movement-2");
    when(accounts.findAll(entityId)).thenReturn(List.of(cash, revenue));
    when(entries.findByPeriod(entityId, date, date.plusDays(1)))
        .thenReturn(List.of(receipt, reversal));

    List<LedgerQueries.AccountingMovement> movements =
        queries.movements(entityId, cash.id(), date, date.plusDays(1));

    assertThat(movements).hasSize(2);
    assertThat(movements.get(0).increasesBalance()).isTrue();
    assertThat(movements.get(1).increasesBalance()).isFalse();
    assertThat(movements.get(1).reversalOf()).isEqualTo(receipt.id());
    assertThatThrownBy(() -> queries.movements(entityId, cash.id(), date.plusDays(1), date))
        .isInstanceOf(AccountingException.class);
  }
}
