package com.finances.accounting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.accounting.api.AccountCategory;
import com.finances.accounting.api.EntryLineRequest;
import com.finances.accounting.api.EntryRequest;
import com.finances.accounting.api.EntrySide;
import com.finances.accounting.domain.Account;
import com.finances.accounting.domain.AccountRepository;
import com.finances.accounting.domain.AccountType;
import com.finances.accounting.domain.JournalEntry;
import com.finances.accounting.domain.JournalLine;
import com.finances.accounting.domain.Nature;
import com.finances.accounting.domain.Side;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AccountingFacadeTest {

  private final AccountRepository accounts = mock(AccountRepository.class);
  private final Ledger ledger = mock(Ledger.class);
  private final LedgerQueries queries = mock(LedgerQueries.class);
  private final AccountingFacade facade = new AccountingFacade(accounts, ledger, queries);
  private final FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());

  @Test
  void mapsAccountCategoriesAndPostsEntry() {
    UUID assetId = UUID.randomUUID();
    UUID revenueId = UUID.randomUUID();
    when(accounts.findAll(entityId))
        .thenReturn(
            List.of(
                new Account(
                    assetId,
                    entityId,
                    null,
                    "1.1",
                    "Caixa",
                    AccountType.ASSET,
                    Nature.DEBIT,
                    true,
                    true),
                new Account(
                    revenueId,
                    entityId,
                    null,
                    "3.1",
                    "Salário",
                    AccountType.REVENUE,
                    Nature.CREDIT,
                    true,
                    true)));

    Map<UUID, AccountCategory> categories = facade.accountCategories(entityId);
    assertThat(categories)
        .containsEntry(assetId, AccountCategory.ASSET)
        .containsEntry(revenueId, AccountCategory.REVENUE);

    LocalDate date = LocalDate.of(2026, 12, 29);
    JournalEntry posted =
        JournalEntry.post(
            entityId,
            date,
            Instant.EPOCH,
            "Salário",
            "op-1",
            List.of(
                new JournalLine(assetId, Side.DEBIT, Money.brl("1000.00")),
                new JournalLine(revenueId, Side.CREDIT, Money.brl("1000.00"))));
    when(ledger.post(eq(entityId), any(Ledger.NewEntry.class))).thenReturn(posted);

    UUID entryId =
        facade.postEntry(
            entityId,
            new EntryRequest(date, "Salário", "op-1", assetId, revenueId, Money.brl("1000.00")));
    assertThat(entryId).isEqualTo(posted.id());
  }

  @Test
  void mapsMultipleApiLinesToOneJournalEntry() {
    UUID cashId = UUID.randomUUID();
    UUID firstLiabilityId = UUID.randomUUID();
    UUID secondLiabilityId = UUID.randomUUID();
    LocalDate date = LocalDate.of(2027, 1, 10);
    JournalEntry posted =
        JournalEntry.post(
            entityId,
            date,
            Instant.EPOCH,
            "Pagamento de obrigações",
            "settlement-1",
            List.of(
                new JournalLine(firstLiabilityId, Side.DEBIT, Money.brl("40.00")),
                new JournalLine(secondLiabilityId, Side.DEBIT, Money.brl("60.00")),
                new JournalLine(cashId, Side.CREDIT, Money.brl("100.00"))));
    when(ledger.post(eq(entityId), any(Ledger.NewEntry.class))).thenReturn(posted);
    EntryRequest request =
        new EntryRequest(
            date,
            "Pagamento de obrigações",
            "settlement-1",
            List.of(
                new EntryLineRequest(firstLiabilityId, EntrySide.DEBIT, Money.brl("40.00")),
                new EntryLineRequest(secondLiabilityId, EntrySide.DEBIT, Money.brl("60.00")),
                new EntryLineRequest(cashId, EntrySide.CREDIT, Money.brl("100.00"))));

    assertThat(facade.postEntry(entityId, request)).isEqualTo(posted.id());
    org.mockito.ArgumentCaptor<Ledger.NewEntry> command =
        org.mockito.ArgumentCaptor.forClass(Ledger.NewEntry.class);
    org.mockito.Mockito.verify(ledger).post(eq(entityId), command.capture());
    assertThat(command.getValue().lines())
        .containsExactly(
            new JournalLine(firstLiabilityId, Side.DEBIT, Money.brl("40.00")),
            new JournalLine(secondLiabilityId, Side.DEBIT, Money.brl("60.00")),
            new JournalLine(cashId, Side.CREDIT, Money.brl("100.00")));
  }

  @Test
  void exposesJournalEntryReversalThroughTheAccountingPort() {
    UUID originalEntryId = UUID.randomUUID();
    UUID reversalEntryId = UUID.randomUUID();
    LocalDate date = LocalDate.of(2027, 1, 10);
    JournalEntry reversal =
        JournalEntry.post(
            entityId,
            date,
            Instant.EPOCH,
            "Reversão",
            "reverse-1",
            List.of(
                new JournalLine(UUID.randomUUID(), Side.DEBIT, Money.brl("10.00")),
                new JournalLine(UUID.randomUUID(), Side.CREDIT, Money.brl("10.00"))));
    reversal =
        JournalEntry.reconstitute(
            new JournalEntry.Header(
                reversalEntryId, entityId, date, Instant.EPOCH, "Reversão", "reverse-1"),
            originalEntryId,
            reversal.lines());
    when(ledger.reverse(entityId, originalEntryId, date, "Motivo", "reverse-1"))
        .thenReturn(reversal);

    assertThat(facade.reverseEntry(entityId, originalEntryId, date, "Motivo", "reverse-1"))
        .isEqualTo(reversalEntryId);
  }
}
