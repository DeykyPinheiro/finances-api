package com.finances.accounting.domain;

import com.finances.Money;

import java.util.Objects;
import java.util.UUID;

public record JournalLine(UUID accountId, Side side, Money value) {

    public JournalLine {
        Objects.requireNonNull(accountId, "accountId");
        Objects.requireNonNull(side, "side");
        Objects.requireNonNull(value, "value");
        if (!value.isPositive()) {
            throw new AccountingException("O valor da linha deve ser positivo");
        }
    }

    JournalLine reversed() {
        return new JournalLine(accountId, side.opposite(), value);
    }
}