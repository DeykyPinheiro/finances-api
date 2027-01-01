package com.finances.treasury.application;

import com.finances.FinancialEntityId;
import com.finances.accounting.api.AccountCategory;
import com.finances.accounting.api.AccountingPort;
import com.finances.treasury.domain.TreasuryAccount;
import com.finances.treasury.domain.TreasuryAccountKind;
import com.finances.treasury.domain.TreasuryAccountRepository;
import com.finances.treasury.domain.TreasuryException;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TreasuryAccounts {

  private final TreasuryAccountRepository repository;
  private final AccountingPort accounting;

  public TreasuryAccounts(TreasuryAccountRepository repository, AccountingPort accounting) {
    this.repository = repository;
    this.accounting = accounting;
  }

  public TreasuryAccount register(
      FinancialEntityId entityId, UUID accountId, TreasuryAccountKind kind) {
    Objects.requireNonNull(entityId, "entityId");
    Objects.requireNonNull(accountId, "accountId");
    Objects.requireNonNull(kind, "kind");
    AccountCategory expected =
        kind == TreasuryAccountKind.CREDIT_CARD ? AccountCategory.LIABILITY : AccountCategory.ASSET;
    if (accounting.accountCategories(entityId).get(accountId) != expected) {
      throw new TreasuryException("Failed to classify an account with the required category");
    }
    if (repository.findByAccountId(entityId, accountId).isPresent()) {
      throw new TreasuryException("Failed to classify a treasury account more than once");
    }
    return repository.add(TreasuryAccount.create(entityId, accountId, kind));
  }

  @Transactional(readOnly = true)
  public List<TreasuryAccount> list(FinancialEntityId entityId) {
    return repository.findActive(entityId);
  }
}
