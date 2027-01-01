package com.finances.accounting.application;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.accounting.domain.Account;
import com.finances.accounting.domain.AccountRepository;
import com.finances.accounting.domain.AccountingException;
import com.finances.accounting.domain.JournalEntry;
import com.finances.accounting.domain.JournalEntryRepository;
import com.finances.accounting.domain.JournalLine;
import com.finances.accounting.domain.Nature;
import com.finances.accounting.domain.Side;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consultas de Diário, Razão e saldo reconstruídos exclusivamente a partir do livro-razão. */
@Service
@Transactional(readOnly = true)
public class LedgerQueries {

  private static final Currency DEFAULT_CURRENCY = Currency.getInstance("BRL");

  public record Movement(
      UUID entryId,
      LocalDate date,
      String description,
      UUID reversalOf,
      Side side,
      Money value,
      Money runningBalance) {}

  public record AccountStatement(
      UUID accountId,
      String accountCode,
      String accountName,
      Nature nature,
      LocalDate from,
      LocalDate to,
      Money openingBalance,
      List<Movement> movements,
      Money closingBalance) {
    public AccountStatement {
      movements = List.copyOf(movements);
    }
  }

  private final AccountRepository accounts;
  private final JournalEntryRepository entries;

  public LedgerQueries(AccountRepository accounts, JournalEntryRepository entries) {
    this.accounts = accounts;
    this.entries = entries;
  }

  public List<JournalEntry> journal(FinancialEntityId entityId, LocalDate from, LocalDate to) {
    requireValidRange(from, to);
    return entries.findByPeriod(entityId, from, to);
  }

  public Money balance(FinancialEntityId entityId, UUID accountId, LocalDate asOf) {
    Account account = requireAccount(entityId, accountId);
    Money current = null;
    for (JournalEntry entry : entries.findUpTo(entityId, asOf)) {
      for (JournalLine line : entry.lines()) {
        if (line.accountId().equals(accountId)) {
          current = applyLine(current, account.nature(), line);
        }
      }
    }
    return current != null ? current : Money.zero(DEFAULT_CURRENCY);
  }

  public List<AccountingMovement> movements(
      FinancialEntityId entityId, UUID accountId, LocalDate from, LocalDate to) {
    requireValidRange(from, to);
    Account account = requireAccount(entityId, accountId);
    List<AccountingMovement> result = new ArrayList<>();
    for (JournalEntry entry : entries.findByPeriod(entityId, from, to)) {
      for (JournalLine line : entry.lines()) {
        if (line.accountId().equals(accountId)) {
          result.add(
              new AccountingMovement(
                  entry.id(),
                  entry.entryDate(),
                  entry.description(),
                  entry.reversalOf().orElse(null),
                  increases(account.nature(), line.side()),
                  line.value()));
        }
      }
    }
    return List.copyOf(result);
  }

  public record AccountingMovement(
      UUID journalEntryId,
      LocalDate date,
      String description,
      UUID reversalOf,
      boolean increasesBalance,
      Money amount) {}

  public AccountStatement statement(
      FinancialEntityId entityId, UUID accountId, LocalDate from, LocalDate to) {
    requireValidRange(from, to);
    Account account = requireAccount(entityId, accountId);
    Money opening = balance(entityId, accountId, from.minusDays(1));
    Money running = null;
    boolean hasOpening = !opening.equals(Money.zero(opening.currency()));
    if (hasOpening) {
      running = opening;
    }

    List<Movement> movements = new ArrayList<>();
    for (JournalEntry entry : entries.findByPeriod(entityId, from, to)) {
      for (JournalLine line : entry.lines()) {
        if (line.accountId().equals(accountId)) {
          running = applyLine(running, account.nature(), line);
          movements.add(
              new Movement(
                  entry.id(),
                  entry.entryDate(),
                  entry.description(),
                  entry.reversalOf().orElse(null),
                  line.side(),
                  line.value(),
                  running));
        }
      }
    }
    Money closing = running != null ? running : Money.zero(opening.currency());
    return new AccountStatement(
        account.id(),
        account.code(),
        account.name(),
        account.nature(),
        from,
        to,
        opening,
        movements,
        closing);
  }

  private Account requireAccount(FinancialEntityId entityId, UUID accountId) {
    return accounts.findAll(entityId).stream()
        .filter(a -> a.id().equals(accountId))
        .findFirst()
        .orElseThrow(() -> new AccountingException("Failed to find account"));
  }

  private static void requireValidRange(LocalDate from, LocalDate to) {
    if (from == null || to == null || from.isAfter(to)) {
      throw new AccountingException("Failed to validate accounting query date range");
    }
  }

  private static Money applyLine(Money current, Nature nature, JournalLine line) {
    Money base = current != null ? current : Money.zero(line.value().currency());
    if (!base.currency().equals(line.value().currency())) {
      throw new AccountingException("Failed to compute balance across multiple currencies");
    }
    return increases(nature, line.side()) ? base.add(line.value()) : base.subtract(line.value());
  }

  private static boolean increases(Nature nature, Side side) {
    return (nature == Nature.DEBIT && side == Side.DEBIT)
        || (nature == Nature.CREDIT && side == Side.CREDIT);
  }
}
