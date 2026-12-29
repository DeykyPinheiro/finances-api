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
import com.finances.accounting.domain.AccountRepository;
import com.finances.accounting.domain.AccountingException;
import com.finances.accounting.domain.JournalEntry;
import com.finances.accounting.domain.JournalEntryRepository;
import com.finances.accounting.domain.JournalLine;
import com.finances.accounting.domain.Side;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LedgerTest {

    private final AccountRepository accounts = mock(AccountRepository.class);
    private final JournalEntryRepository entries = mock(JournalEntryRepository.class);
    private final Ledger ledger = new Ledger(accounts, entries);
    private final FinancialEntityId entity = new FinancialEntityId(UUID.randomUUID());
    private final LocalDate date = LocalDate.of(2026, 12, 29);
    private final List<JournalLine> lines = List.of(
            new JournalLine(UUID.randomUUID(), Side.DEBIT, Money.brl("100.00")),
            new JournalLine(UUID.randomUUID(), Side.CREDIT, Money.brl("100.00")));

    @Test
    void rejectsUnknownAccount() {
        var command = new Ledger.NewEntry(date, "Compra", "k1", lines);

        assertThatThrownBy(() -> ledger.post(entity, command)).isInstanceOf(AccountingException.class);
        verify(entries, never()).add(any());
    }

    @Test
    void sameRequestReturnsExistingEntry() {
        JournalEntry posted = JournalEntry.post(entity, date, Instant.EPOCH, "Compra", "k1", lines);
        when(entries.findByIdempotencyKey(entity, "k1")).thenReturn(Optional.of(posted));

        assertThat(ledger.post(entity, new Ledger.NewEntry(date, "Compra", "k1", lines))).isSameAs(posted);
        verify(entries, never()).add(any());
    }
}