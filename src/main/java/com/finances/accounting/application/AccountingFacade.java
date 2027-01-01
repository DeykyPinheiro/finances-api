package com.finances.accounting.application;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.accounting.api.AccountCategory;
import com.finances.accounting.api.AccountingPort;
import com.finances.accounting.api.EntryRequest;
import com.finances.accounting.api.EntrySide;
import com.finances.accounting.domain.Account;
import com.finances.accounting.domain.AccountRepository;
import com.finances.accounting.domain.JournalEntry;
import com.finances.accounting.domain.JournalLine;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AccountingFacade implements AccountingPort {

  private final AccountRepository accounts;
  private final Ledger ledger;
  private final LedgerQueries queries;

  public AccountingFacade(AccountRepository accounts, Ledger ledger, LedgerQueries queries) {
    this.accounts = accounts;
    this.ledger = ledger;
    this.queries = queries;
  }

  @Override
  @Transactional(readOnly = true)
  public Map<UUID, AccountCategory> accountCategories(FinancialEntityId entityId) {
    return accounts.findAll(entityId).stream()
        .filter(Account::canReceiveEntries)
        .collect(
            Collectors.toMap(
                Account::id, account -> AccountCategory.valueOf(account.type().name())));
  }

  @Override
  public UUID postEntry(FinancialEntityId entityId, EntryRequest request) {
    JournalEntry entry =
        ledger.post(
            entityId,
            new Ledger.NewEntry(
                request.date(),
                request.description(),
                request.idempotencyKey(),
                request.lines().stream()
                    .map(
                        line ->
                            new JournalLine(
                                line.accountId(),
                                line.side() == EntrySide.DEBIT
                                    ? com.finances.accounting.domain.Side.DEBIT
                                    : com.finances.accounting.domain.Side.CREDIT,
                                line.amount()))
                    .toList()));
    return entry.id();
  }

  @Override
  public UUID reverseEntry(
      FinancialEntityId entityId,
      UUID entryId,
      java.time.LocalDate date,
      String reason,
      String idempotencyKey) {
    return ledger.reverse(entityId, entryId, date, reason, idempotencyKey).id();
  }

  @Override
  @Transactional(readOnly = true)
  public boolean isEntryReversed(FinancialEntityId entityId, UUID entryId) {
    return ledger.isReversed(entityId, entryId);
  }

  @Override
  public Money balance(FinancialEntityId entityId, UUID accountId, java.time.LocalDate asOf) {
    return queries.balance(entityId, accountId, asOf);
  }

  @Override
  public List<AccountMovement> accountMovements(
      FinancialEntityId entityId,
      UUID accountId,
      java.time.LocalDate from,
      java.time.LocalDate to) {
    return queries.movements(entityId, accountId, from, to).stream()
        .map(
            movement ->
                new AccountMovement(
                    movement.journalEntryId(),
                    movement.date(),
                    movement.description(),
                    movement.reversalOf(),
                    movement.increasesBalance(),
                    movement.amount()))
        .toList();
  }
}
