package com.finances.accounting.infrastructure;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.accounting.domain.JournalLine;
import com.finances.accounting.domain.Side;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.math.BigDecimal;
import java.util.Currency;
import java.util.UUID;

@Embeddable
class JournalLineEmbeddable {

    private UUID financialEntityId;
    private UUID accountId;
    @Enumerated(EnumType.STRING)
    private Side side;
    private BigDecimal amount;
    private String currency;

    protected JournalLineEmbeddable() {}

    static JournalLineEmbeddable from(FinancialEntityId entityId, JournalLine line) {
        JournalLineEmbeddable e = new JournalLineEmbeddable();
        e.financialEntityId = entityId.value();
        e.accountId = line.accountId();
        e.side = line.side();
        e.amount = line.value().amount();
        e.currency = line.value().currency().getCurrencyCode();
        return e;
    }

    JournalLine toDomain() {
        return new JournalLine(accountId, side, new Money(amount, Currency.getInstance(currency)));
    }
}