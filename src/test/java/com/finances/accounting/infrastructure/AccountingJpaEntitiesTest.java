package com.finances.accounting.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.accounting.domain.Account;
import com.finances.accounting.domain.AccountType;
import com.finances.accounting.domain.AccountingPeriod;
import com.finances.accounting.domain.JournalEntry;
import com.finances.accounting.domain.JournalLine;
import com.finances.accounting.domain.Nature;
import com.finances.accounting.domain.Side;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AccountingJpaEntitiesTest {

  private final FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());

  @Test
  void mapsAccountEntityRoundTrip() {
    Account account =
        new Account(
            UUID.randomUUID(),
            entityId,
            UUID.randomUUID(),
            "1.1",
            "Caixa",
            AccountType.ASSET,
            Nature.DEBIT,
            true,
            true);

    Account restored = AccountJpaEntity.from(account).toDomain();
    assertThat(restored).isEqualTo(account);
  }

  @Test
  void mapsJournalEntryAndLineEntitiesRoundTrip() {
    JournalLine debit = new JournalLine(UUID.randomUUID(), Side.DEBIT, Money.brl("75.00"));
    JournalLine credit = new JournalLine(UUID.randomUUID(), Side.CREDIT, Money.brl("75.00"));
    JournalEntry entry =
        JournalEntry.post(
            entityId,
            LocalDate.of(2026, 12, 29),
            Instant.parse("2026-12-29T10:00:00Z"),
            "Compra",
            "k1",
            List.of(debit, credit));

    JournalEntry restored = JournalEntryJpaEntity.from(entry).toDomain();
    assertThat(restored.id()).isEqualTo(entry.id());
    assertThat(restored.financialEntityId()).isEqualTo(entityId);
    assertThat(restored.lines()).isEqualTo(entry.lines());
  }

  @Test
  void mapsAccountingPeriodEntityRoundTrip() {
    AccountingPeriod period =
        AccountingPeriod.closed(
            entityId,
            YearMonth.of(2026, 12),
            Instant.parse("2026-12-31T23:59:59Z"),
            "Encerramento mensal");

    AccountingPeriod restored = AccountingPeriodJpaEntity.from(period).toDomain();
    assertThat(restored).isEqualTo(period);
  }
}
