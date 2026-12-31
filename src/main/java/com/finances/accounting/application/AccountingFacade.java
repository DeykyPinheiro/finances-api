package com.finances.accounting.application;

import com.finances.FinancialEntityId;
import com.finances.accounting.api.AccountCategory;
import com.finances.accounting.api.AccountingPort;
import com.finances.accounting.api.EntryRequest;
import com.finances.accounting.domain.Account;
import com.finances.accounting.domain.AccountRepository;
import com.finances.accounting.domain.JournalEntry;
import com.finances.accounting.domain.JournalLine;
import com.finances.accounting.domain.Side;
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

  public AccountingFacade(AccountRepository accounts, Ledger ledger) {
    this.accounts = accounts;
    this.ledger = ledger;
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
                List.of(
                    new JournalLine(request.debitAccountId(), Side.DEBIT, request.amount()),
                    new JournalLine(request.creditAccountId(), Side.CREDIT, request.amount()))));
    return entry.id();
  }
}
