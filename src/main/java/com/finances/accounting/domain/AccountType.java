package com.finances.accounting.domain;

public enum AccountType {
    ASSET(Nature.DEBIT), LIABILITY(Nature.CREDIT), EQUITY(Nature.CREDIT),
    REVENUE(Nature.CREDIT), EXPENSE(Nature.DEBIT);

    private final Nature defaultNature;

    AccountType(Nature defaultNature) {
        this.defaultNature = defaultNature;
    }

    public Nature defaultNature() {
        return defaultNature;
    }
}
