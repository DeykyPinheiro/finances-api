package com.finances.finance.domain;

import static com.finances.accounting.api.AccountCategory.ASSET;
import static com.finances.accounting.api.AccountCategory.EXPENSE;
import static com.finances.accounting.api.AccountCategory.LIABILITY;
import static com.finances.accounting.api.AccountCategory.REVENUE;

import com.finances.accounting.api.AccountCategory;
import java.util.Set;

/** Origem é a conta creditada; destino é a conta debitada. */
public enum OperationType {
  PURCHASE(Set.of(ASSET, LIABILITY), Set.of(ASSET, EXPENSE)),
  EXPENSE_PAYMENT(Set.of(ASSET, LIABILITY), Set.of(EXPENSE)),
  INCOME(Set.of(REVENUE), Set.of(ASSET)),
  RECEIPT(Set.of(ASSET), Set.of(ASSET)),
  TRANSFER(Set.of(ASSET), Set.of(ASSET));

  private final Set<AccountCategory> sources;
  private final Set<AccountCategory> destinations;

  OperationType(Set<AccountCategory> sources, Set<AccountCategory> destinations) {
    this.sources = sources;
    this.destinations = destinations;
  }

  public boolean accepts(AccountCategory source, AccountCategory destination) {
    return sources.contains(source) && destinations.contains(destination);
  }
}
