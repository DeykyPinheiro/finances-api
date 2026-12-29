package com.finances;


import java.util.Objects;
import java.util.UUID;

public record FinancialEntityId(UUID value) {
    public FinancialEntityId {
        Objects.requireNonNull(value);
    }
}
