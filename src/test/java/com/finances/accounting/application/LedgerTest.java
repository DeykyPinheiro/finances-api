package com.finances.accounting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.accounting.domain.Account;
import com.finances.accounting.domain.AccountRepository;
import com.finances.accounting.domain.AccountType;
import com.finances.accounting.domain.AccountingException;
import com.finances.accounting.domain.AccountingPeriod;
import com.finances.accounting.domain.AccountingPeriodRepository;
import com.finances.accounting.domain.JournalEntry;
import com.finances.accounting.domain.JournalEntryRepository;
import com.finances.accounting.domain.JournalLine;
import com.finances.accounting.domain.Nature;
import com.finances.accounting.domain.Side;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LedgerTest {

  private final AccountRepository accounts = mock(AccountRepository.class);
  private final JournalEntryRepository entries = mock(JournalEntryRepository.class);
  private final AccountingPeriodRepository periods = mock(AccountingPeriodRepository.class);
  private final Ledger ledger = new Ledger(accounts, entries, periods);
  private final FinancialEntityId entity = new FinancialEntityId(UUID.randomUUID());
  private final LocalDate date = LocalDate.of(2026, 12, 29);
  private final UUID debitId = UUID.randomUUID();
  private final UUID creditId = UUID.randomUUID();
  private final List<JournalLine> lines =
      List.of(
          new JournalLine(debitId, Side.DEBIT, Money.brl("100.00")),
          new JournalLine(creditId, Side.CREDIT, Money.brl("100.00")));

  @Test
  void rejectsUnknownAccount() {
    var command = new Ledger.NewEntry(date, "Compra", "k1", lines);

    assertThatThrownBy(() -> ledger.post(entity, command)).isInstanceOf(AccountingException.class);
    verify(entries, never()).add(any());
  }

  @Test
  void postsEntryWhenAccountsArePostable() {
    Account debit =
        new Account(
            debitId, entity, null, "1.1", "Caixa", AccountType.ASSET, Nature.DEBIT, true, true);
    Account credit =
        new Account(
            creditId,
            entity,
            null,
            "3.1",
            "Receita",
            AccountType.REVENUE,
            Nature.CREDIT,
            true,
            true);
    when(accounts.findAll(entity)).thenReturn(List.of(debit, credit));

    JournalEntry posted = ledger.post(entity, new Ledger.NewEntry(date, "Venda", "k1", lines));
    assertThat(posted.lines()).isEqualTo(lines);
    verify(entries).add(posted);
  }

  @Test
  void sameRequestReturnsExistingEntryAndDifferentRequestFails() {
    JournalEntry posted = JournalEntry.post(entity, date, Instant.EPOCH, "Compra", "k1", lines);
    when(entries.findByIdempotencyKey(entity, "k1")).thenReturn(Optional.of(posted));

    assertThat(ledger.post(entity, new Ledger.NewEntry(date, "Compra", "k1", lines)))
        .isSameAs(posted);
    verify(entries, never()).add(any());

    var different = new Ledger.NewEntry(date, "Outra", "k1", lines);
    assertThatThrownBy(() -> ledger.post(entity, different))
        .isInstanceOf(AccountingException.class);
  }

  @Test
  void reversesEntryAndValidatesIdempotencyAndDuplicates() {
    JournalEntry original = JournalEntry.post(entity, date, Instant.EPOCH, "Compra", "k1", lines);
    when(entries.findById(entity, original.id())).thenReturn(Optional.of(original));

    JournalEntry reversal = ledger.reverse(entity, original.id(), date, "Estorno", "rev-1");
    assertThat(reversal.reversalOf()).contains(original.id());
    verify(entries).add(reversal);

    when(entries.findByIdempotencyKey(entity, "rev-1")).thenReturn(Optional.of(reversal));
    assertThat(ledger.reverse(entity, original.id(), date, "Estorno", "rev-1")).isSameAs(reversal);

    assertThatThrownBy(() -> ledger.reverse(entity, UUID.randomUUID(), date, "Outro", "rev-1"))
        .isInstanceOf(AccountingException.class);

    when(entries.isReversed(entity, original.id())).thenReturn(true);
    assertThatThrownBy(() -> ledger.reverse(entity, original.id(), date, "Estorno", "rev-2"))
        .isInstanceOf(AccountingException.class);

    assertThatThrownBy(() -> ledger.reverse(entity, UUID.randomUUID(), date, "Estorno", "rev-3"))
        .isInstanceOf(AccountingException.class);
  }

  @Test
  void blocksPostAndReverseInClosedPeriod() {
    AccountingPeriod closed =
        AccountingPeriod.closed(entity, YearMonth.from(date), Instant.EPOCH, "Fechamento mensal");
    when(periods.find(entity, YearMonth.from(date))).thenReturn(Optional.of(closed));

    var command = new Ledger.NewEntry(date, "Compra", "k-closed", lines);
    assertThatThrownBy(() -> ledger.post(entity, command))
        .isInstanceOf(AccountingException.class)
        .hasMessageContaining("closed accounting period");

    assertThatThrownBy(() -> ledger.reverse(entity, UUID.randomUUID(), date, "Estorno", "r-closed"))
        .isInstanceOf(AccountingException.class)
        .hasMessageContaining("closed accounting period");

    verify(entries, never()).add(any());
  }
}
