package com.finances.finance.domain;

import static com.finances.accounting.domain.AccountType.ASSET;
import static com.finances.accounting.domain.AccountType.EXPENSE;
import static com.finances.accounting.domain.AccountType.LIABILITY;
import static com.finances.accounting.domain.AccountType.REVENUE;

import com.finances.accounting.domain.AccountType;
import java.util.Set;

/** Origem é a conta creditada; destino é a conta debitada. */
public enum OperationType {
    PURCHASE(Set.of(ASSET, LIABILITY), Set.of(ASSET, EXPENSE)),
    EXPENSE_PAYMENT(Set.of(ASSET, LIABILITY), Set.of(EXPENSE)),
    INCOME(Set.of(REVENUE), Set.of(ASSET)),
    RECEIPT(Set.of(ASSET), Set.of(ASSET)),
    TRANSFER(Set.of(ASSET), Set.of(ASSET));

    private final Set<AccountType> sources;
    private final Set<AccountType> destinations;

    OperationType(Set<AccountType> sources, Set<AccountType> destinations) {
        this.sources = sources;
        this.destinations = destinations;
    }

    public boolean accepts(AccountType source, AccountType destination) {
        return sources.contains(source) && destinations.contains(destination);
    }
}