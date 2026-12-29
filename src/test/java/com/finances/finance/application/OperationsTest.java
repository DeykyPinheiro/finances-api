package com.finances.finance.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.accounting.application.ChartOfAccounts;
import com.finances.accounting.application.Ledger;
import com.finances.finance.domain.OperationRepository;
import com.finances.finance.domain.OperationType;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OperationsTest {

    private final Ledger ledger = mock(Ledger.class);
    private final Operations operations =
            new Operations(mock(ChartOfAccounts.class), ledger, mock(OperationRepository.class));

    @Test
    void unknownAccountsProduceNoEntry() {
        var command = new Operations.NewOperation(OperationType.TRANSFER, LocalDate.of(2026, 12, 29),
                "Transferência", Money.brl("10.00"), UUID.randomUUID(), UUID.randomUUID(), "k1");

        assertThatThrownBy(() -> operations.register(new FinancialEntityId(UUID.randomUUID()), command))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(ledger);
    }

    @Test
    void incomeMustComeFromRevenue() {
        assertThat(OperationType.INCOME.accepts(
                com.finances.accounting.domain.AccountType.ASSET,
                com.finances.accounting.domain.AccountType.ASSET)).isFalse();
    }
}